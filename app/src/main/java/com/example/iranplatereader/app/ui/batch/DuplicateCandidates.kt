package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation

/** Candidate keys use immutable record IDs, never plate text as conveyance of identity. */
internal data class DuplicateKey(val first: String, val second: String) {
    init { require(first < second) }
    companion object {
        fun of(a: String, b: String) = if (a < b) DuplicateKey(a, b) else DuplicateKey(b, a)
    }
}

internal data class DuplicateRecord(val batch: BatchEntity, val record: ReviewRecord) {
    val id get() = record.entry.id
    val project get() = batch.projectId
}

internal enum class DuplicateDecision { MERGE, KEEP_SEPARATE, UNDO }

internal data class DuplicateAudit(
    val sequence: Long,
    val action: DuplicateDecision,
    val timestampMillis: Long,
)

internal data class DuplicatePair(
    val key: DuplicateKey,
    val first: DuplicateRecord,
    val second: DuplicateRecord,
    val currentMatch: Boolean,
    val audit: List<DuplicateAudit>,
) {
    val latest get() = audit.lastOrNull()
    val decision get() = latest?.action?.takeUnless { it == DuplicateDecision.UNDO }
    val sameProject get() = first.project == second.project
    val sameBatch get() = first.batch.id == second.batch.id
    val overlap: Boolean? get() {
        val a = first.record.track ?: return null
        val b = second.record.track ?: return null
        if (!sameProject || a.timebaseNumerator != b.timebaseNumerator ||
            a.timebaseDenominator != b.timebaseDenominator ||
            a.timebaseNumerator <= 0 || a.timebaseDenominator <= 0 ||
            a.projectId != first.project || b.projectId != second.project) return null
        return a.firstSeenTicks <= b.lastSeenTicks && b.firstSeenTicks <= a.lastSeenTicks
    }
}

internal data class DuplicateCounts(
    val recordsCount: Int,
    val linkedRecordCount: Int,
    val logicalRecordCount: Int,
    val pendingCount: Long,
)

internal fun duplicateCounts(
    plates: Map<String, String?>,
    decisions: Map<DuplicateKey, DuplicateDecision>,
): DuplicateCounts {
    var pending = 0L
    val sizes = hashMapOf<String, Int>()
    plates.values.forEach { plate ->
        if (plate != null) {
            val existing = sizes[plate] ?: 0
            pending += existing
            sizes[plate] = existing + 1
        }
    }
    decisions.forEach { (key, action) ->
        if (action != DuplicateDecision.UNDO && plates[key.first] != null && plates[key.first] == plates[key.second]) {
            pending--
        }
    }
    val components = DuplicateComponents(plates.keys, decisions.filterValues { it == DuplicateDecision.MERGE }.keys)
    return DuplicateCounts(plates.size, components.linkedCount, components.logicalCount, pending)
}

internal data class DuplicatePage(val index: Long, val count: Long, val records: List<DuplicatePair>)

/**
 * Store one offset per record, never one object per possible pair. A group of N
 * records contributes N-1 rows of lengths 1..N-1. Page seeks are logarithmic.
 */
internal class DuplicateIndex(
    private val plates: Map<String, String?>,
    decisions: Map<DuplicateKey, DuplicateDecision>,
) {
    private data class Row(val start: Long, val ids: List<String>, val index: Int)
    private val rows = mutableListOf<Row>()
    private val historical = mutableListOf<DuplicateKey>()
    private var currentCount = 0L
    val size get() = currentCount + historical.size
    val counts: DuplicateCounts

    init {
        val groups = sortedMapOf<String, MutableList<String>>()
        plates.forEach { (id, plate) -> if (plate != null) groups.getOrPut(plate) { mutableListOf() }.add(id) }
        groups.values.forEach { group ->
            group.sort()
            for (i in 1 until group.size) {
                rows.add(Row(currentCount, group, i))
                currentCount += i
            }
        }
        decisions.keys.filterTo(historical) { it.first in plates && it.second in plates && !matches(it) }
        counts = duplicateCounts(plates, decisions)
    }

    fun matches(key: DuplicateKey): Boolean =
        plates[key.first] != null && plates[key.first] == plates[key.second]

    fun keyAt(offset: Long): DuplicateKey {
        require(offset in 0L until size)
        if (offset >= currentCount) return historical[(offset - currentCount).toInt()]
        val found = rows.binarySearchBy(offset) { it.start }
        val row = rows[if (found >= 0) found else -found - 2]
        return DuplicateKey(row.ids[(offset - row.start).toInt()], row.ids[row.index])
    }
}

internal class DuplicateSnapshot(
    private val records: Map<String, DuplicateRecord>,
    private val history: Map<DuplicateKey, List<DuplicateAudit>>,
) {
    private val index = DuplicateIndex(records.mapValues { candidatePlate(it.value.record.plate) },
        history.mapValues { it.value.last().action })
    val recordsCount get() = index.counts.recordsCount
    val logicalRecordCount get() = index.counts.logicalRecordCount
    val pendingCount get() = index.counts.pendingCount

    fun pair(key: DuplicateKey): DuplicatePair? {
        val first = records[key.first] ?: return null
        val second = records[key.second] ?: return null
        if (!index.matches(key) && key !in history) return null
        return DuplicatePair(key, first, second, index.matches(key), history[key].orEmpty())
    }

    fun page(requested: Long, pageSize: Int = 8): DuplicatePage {
        require(pageSize > 0)
        val count = 1L + (index.size - 1).coerceAtLeast(0L) / pageSize
        val page = requested.coerceIn(0L, count - 1)
        val start = page * pageSize
        return DuplicatePage(page, count, List(minOf(pageSize.toLong(), index.size - start).toInt()) {
            requireNotNull(pair(index.keyAt(start + it)))
        })
    }
}

private val candidatePlateParser = ConfigurablePlateParser()

/** A conservative full-text plate match only, not recognition or proven vehicle identity. */
internal fun candidatePlate(plate: String?): String? {
    val text = normalizePlateSearch(plate.orEmpty())
    // Incomplete or unsupported layouts could differ in unread characters, so never match them.
    return text.takeIf {
        candidatePlateParser.parse(OcrResult(it, null, confidence = 0f)).validation == PlateValidation.VALID
    }
}

/** Logical links only. Original Room rows and evidence remain, no automatic link or delete. */
internal class DuplicateComponents(ids: Set<String>, edges: Collection<DuplicateKey>) {
    private val parents = ids.associateWith { it }.toMutableMap()
    private var components = ids.size
    private val linked = mutableSetOf<String>()

    init {
        edges.forEach { edge ->
            if (edge.first in ids && edge.second in ids) {
                linked += edge.first
                linked += edge.second
                val a = root(edge.first); val b = root(edge.second)
                if (a != b) { parents[b] = a; components-- }
            }
        }
    }

    private fun root(id: String): String {
        var current = id
        while (parents.getValue(current) != current) current = parents.getValue(current)
        var child = id
        while (parents.getValue(child) != current) {
            val next = parents.getValue(child)
            parents[child] = current
            child = next
        }
        return current
    }

    fun connected(edge: DuplicateKey): Boolean =
        edge.first in parents && edge.second in parents && root(edge.first) == root(edge.second)

    val logicalCount get() = components
    val linkedCount get() = linked.size
}
