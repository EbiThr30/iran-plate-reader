package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.VehicleResult

data class FilterState(
    val dateRange: ClosedRange<Long>? = null,
    val violation: String? = null,
    val address: String? = null,
    val reviewStatus: RecognitionStatus? = null,
    val plateSearch: String? = null,
)

class BatchSelectionController {
    private val selected = linkedSetOf<String>()

    fun selectOne(recordId: String) { selected += recordId }
    fun selectMultiple(recordIds: Iterable<String>) { selected.addAll(recordIds) }
    fun selectAll(recordIds: Iterable<String>) { selected.clear(); selected.addAll(recordIds) }
    fun exclude(recordId: String) { selected -= recordId }
    fun include(recordId: String) { selected += recordId }
    fun clearSelection() { selected.clear() }
    fun isSelected(recordId: String): Boolean = recordId in selected
    fun countSelected(): Int = selected.size
    fun selectedIds(): Set<String> = selected.toSet()

    fun assignViolationToSelected(
        records: List<VehicleResult>,
        catalogEntry: String,
    ): List<VehicleResult> = records.map { record ->
        if (record.id.toString() in selected) record.copy(violation = catalogEntry) else record
    }

    fun assignAddressToSelected(
        records: List<VehicleResult>,
        address: String,
    ): List<VehicleResult> = records.map { record ->
        if (record.id.toString() in selected) record.copy(address = address) else record
    }
}

fun normalizePersianSearch(value: String): String =
    value.map { ch ->
        when (ch) {
            'ي', 'ى' -> 'ی'
            'ك' -> 'ک'
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("").trim()

/** Plate lookup only: tolerate presentation whitespace, hyphens and directional controls. */
internal fun normalizePlateSearch(value: String): String = normalizePersianSearch(value)
    .filterNot { it.isWhitespace() || it == '-' || it == '–' ||
        it in '\u200C'..'\u200F' || it in '\u2066'..'\u2069' }

object FilterEngine {
    fun apply(records: List<VehicleResult>, state: FilterState): List<VehicleResult> =
        records.filter { record ->
            val inDateRange = state.dateRange?.let { range ->
                record.reviewedAt?.toEpochMilli()?.let { it in range } ?: true
            } ?: true
            val violation = state.violation == null ||
                record.violation?.contains(state.violation, ignoreCase = true) == true
            val address = state.address == null ||
                record.address?.contains(state.address, ignoreCase = true) == true
            val status = state.reviewStatus == null || record.status == state.reviewStatus
            val plate = state.plateSearch?.let { search ->
                val normalizedSearch = normalizePlateSearch(search)
                normalizePlateSearch(record.plateText.orEmpty()).contains(
                    normalizedSearch,
                    ignoreCase = true,
                )
            } ?: true
            inDateRange && violation && address && status && plate
        }
}

data class ResultCounts(
    val total: Int,
    val uniquePlate: Int,
    val confirmed: Int,
    val needsReview: Int,
    val rejected: Int,
    val missingViolation: Int,
    val missingAddress: Int,
    val readyForExport: Int,
)

object CountsProvider {
    fun counts(records: List<VehicleResult>): ResultCounts {
        val confirmed = records.count { it.status == RecognitionStatus.HUMAN_CONFIRMED ||
            it.status == RecognitionStatus.AUTO_CONFIRMED }
        val needsReview = records.count { it.status == RecognitionStatus.NEEDS_REVIEW }
        val rejected = records.count { it.status == RecognitionStatus.REJECTED }
        val missingViolation = records.count { it.violation.isNullOrBlank() }
        val missingAddress = records.count { it.address.isNullOrBlank() }
        val ready = records.count {
            it.status != RecognitionStatus.REJECTED &&
                !it.violation.isNullOrBlank() &&
                !it.address.isNullOrBlank()
        }
        return ResultCounts(
            total = records.size,
            uniquePlate = records.mapNotNull { it.plateText }.toSet().size,
            confirmed = confirmed,
            needsReview = needsReview,
            rejected = rejected,
            missingViolation = missingViolation,
            missingAddress = missingAddress,
            readyForExport = ready,
        )
    }
}
