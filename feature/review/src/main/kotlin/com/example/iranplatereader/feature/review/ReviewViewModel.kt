package com.example.iranplatereader.feature.review

import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.VehicleResult

interface FakeReviewRepository {
    fun list(): List<VehicleResult>
    fun save(result: VehicleResult)
}

class ReviewViewModel(private val repository: FakeReviewRepository) {
    private val records = repository.list().associateBy { it.id }.toMutableMap()
    private val dirtyIds = mutableSetOf<String>()

    fun list(status: RecognitionStatus? = null, search: String? = null): List<VehicleResult> =
        records.values.filter { record ->
            (status == null || record.status == status) &&
                (search.isNullOrBlank() ||
                    record.plateText.orEmpty().contains(search, ignoreCase = true))
        }

    fun updatePlate(id: com.example.iranplatereader.core.model.VehicleResultId, plate: String) {
        val record = records[id] ?: return
        records[id] = record.copy(
            plateText = plate,
            status = RecognitionStatus.NEEDS_REVIEW,
        )
        dirtyIds += id.toString()
    }

    fun updateViolation(id: com.example.iranplatereader.core.model.VehicleResultId, violation: String) {
        val record = records[id] ?: return
        records[id] = record.copy(violation = violation)
        dirtyIds += id.toString()
    }

    fun updateAddress(id: com.example.iranplatereader.core.model.VehicleResultId, address: String) {
        val record = records[id] ?: return
        records[id] = record.copy(address = address)
        dirtyIds += id.toString()
    }

    fun approve(id: com.example.iranplatereader.core.model.VehicleResultId): Boolean {
        val record = records[id] ?: return false
        if (record.plateText.isNullOrBlank()) return false
        val updated = record.copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        records[id] = updated
        repository.save(updated)
        dirtyIds -= id.toString()
        return true
    }

    fun reject(id: com.example.iranplatereader.core.model.VehicleResultId): Boolean {
        val record = records[id] ?: return false
        val updated = record.copy(status = RecognitionStatus.REJECTED)
        records[id] = updated
        repository.save(updated)
        dirtyIds -= id.toString()
        return true
    }

    fun isDirty(id: com.example.iranplatereader.core.model.VehicleResultId): Boolean =
        id.toString() in dirtyIds

    val violationCatalog = listOf(
        "توقف دوبله",
        "توقف در محل ممنوع",
        "ورود ممنوع",
        "عبور از چراغ قرمز",
        "سرعت غیرمجاز",
        "استفاده از مسیر غیرمجاز",
        "سایر",
    )
}
