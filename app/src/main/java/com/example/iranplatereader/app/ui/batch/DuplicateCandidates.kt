package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.BatchEntity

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

internal data class DuplicateSnapshot(
    val pairs: List<DuplicatePair>,
    val recordsCount: Int,
    val linkedRecordCount: Int,
    val logicalRecordCount: Int,
    val pendingCount: Int,
)

/** A conservative full-text plate match only, not recognition or proven vehicle identity. */
internal fun candidatePlate(record: DuplicateRecord): String? {
    val text = normalizePlateSearch(record.record.plate.orEmpty())
    return text.takeIf { it.length in 7..10 && it.count { c -> c in '0'..'9' } >= 6 &&
        it.all { c -> c in '0'..'9' || (c in '\u0600'..'\u06ff' && c.isLetter()) } }
}

/** Bound repeated-plate candidate expansion to five nearby records, preserving cross-group suggestions. */
internal fun suggestDuplicateKeys(records: List<DuplicateRecord>): Set<DuplicateKey> =
    records.groupBy(::candidatePlate).filterKeys { it != null }.values.flatMap { samePlate ->
        val ordered = samePlate.sortedWith(compareBy<DuplicateRecord> { it.batch.createdAtSeconds }
            .thenBy { it.batch.createdAtNanos }.thenBy { it.project }
            .thenBy { it.record.track?.firstSeenTicks ?: 0L }.thenBy { it.id })
        ordered.flatMapIndexed { index, record ->
            ordered.subList((index - 5).coerceAtLeast(0), index).map { other ->
                DuplicateKey.of(record.id, other.id)
            }
        }
    }.toSet()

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
