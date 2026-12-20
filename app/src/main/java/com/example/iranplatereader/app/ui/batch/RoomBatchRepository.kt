package com.example.iranplatereader.app.ui.batch

import androidx.room.withTransaction
import com.example.iranplatereader.core.database.AddressPresetEntity
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.ViolationTypeEntity
import java.time.Instant
import java.util.UUID

internal data class ReviewRecord(
    val entry: PlateEntryEntity,
    val result: VehicleResultEntity?,
    val violation: String?,
    val address: String?,
) {
    val plate: String? get() = entry.manualPlateText ?: result?.plateText
}

internal data class BatchSnapshot(
    val batches: List<BatchEntity>,
    val batch: BatchEntity?,
    val records: List<ReviewRecord>,
    val violations: List<ViolationTypeEntity>,
    val addresses: List<AddressPresetEntity>,
)

internal fun filterRecords(
    records: List<ReviewRecord>,
    search: String,
    status: String?,
    violation: String = "",
    address: String = "",
): List<ReviewRecord> =
    records.filter {
        (status == null || it.result?.status == status) &&
            normalizePersianSearch(it.plate.orEmpty()).contains(normalizePersianSearch(search), ignoreCase = true) &&
            normalizePersianSearch(it.violation.orEmpty()).contains(normalizePersianSearch(violation), ignoreCase = true) &&
            normalizePersianSearch(it.address.orEmpty()).contains(normalizePersianSearch(address), ignoreCase = true)
    }

internal class RoomBatchRepository(private val db: PlateReaderDatabase) {
    suspend fun load(batchId: String?): BatchSnapshot = db.withTransaction {
        val batches = db.batchDao().getAll()
        val batch = batches.firstOrNull { it.id == batchId }
        val violations = db.violationTypeDao().getAll()
        val addresses = db.addressPresetDao().getAll()
        val records = batch?.let { selected ->
            db.plateEntryDao().getByBatch(selected.id).sortedBy { it.id }.map { entry ->
                val result = entry.vehicleResultId?.let { db.vehicleResultDao().findById(it) }
                val violationId = entry.violationTypeId ?: selected.defaultViolationTypeId
                val addressId = entry.addressPresetId ?: selected.defaultAddressPresetId
                ReviewRecord(
                    entry,
                    result,
                    violations.firstOrNull { it.id == violationId }?.label ?: result?.violation,
                    entry.addressOverride ?: addresses.firstOrNull { it.id == addressId }?.address ?: result?.address,
                )
            }
        }.orEmpty()
        BatchSnapshot(batches, batch, records, violations, addresses)
    }

    suspend fun savePlate(entryId: String, text: String) = db.withTransaction {
        val plate = text.trim()
        require(plate.isNotEmpty())
        val entry = requireNotNull(db.plateEntryDao().findById(entryId))
        db.plateEntryDao().upsert(entry.copy(manualPlateText = plate))
        entry.vehicleResultId?.let { id ->
            val result = requireNotNull(db.vehicleResultDao().findById(id))
            db.vehicleResultDao().upsert(result.copy(
                plateText = plate, status = "needs_review", reviewedAtSeconds = null, reviewedAtNanos = null,
            ))
        }
    }

    suspend fun decide(entryId: String, approved: Boolean) = db.withTransaction {
        val entry = requireNotNull(db.plateEntryDao().findById(entryId))
        val result = requireNotNull(entry.vehicleResultId?.let { db.vehicleResultDao().findById(it) })
        val plate = entry.manualPlateText ?: result.plateText
        require(!approved || !plate.isNullOrBlank())
        val now = Instant.now()
        db.vehicleResultDao().upsert(result.copy(
            plateText = plate, status = if (approved) "human_confirmed" else "rejected",
            reviewedAtSeconds = now.epochSecond, reviewedAtNanos = now.nano,
        ))
    }

    suspend fun setDefaults(batchId: String, violationId: String?, addressId: String?) = db.withTransaction {
        val batch = requireNotNull(db.batchDao().findById(batchId))
        if (violationId != null) requireNotNull(db.violationTypeDao().findById(violationId))
        if (addressId != null) requireNotNull(db.addressPresetDao().findById(addressId))
        db.batchDao().upsert(batch.copy(defaultViolationTypeId = violationId, defaultAddressPresetId = addressId))
    }

    suspend fun setOverrides(batchId: String, ids: Set<String>, violationId: String?, addressId: String?, address: String?) =
        db.withTransaction {
            if (violationId != null) requireNotNull(db.violationTypeDao().findById(violationId))
            if (addressId != null) requireNotNull(db.addressPresetDao().findById(addressId))
            require(addressId == null || address.isNullOrBlank())
            ids.forEach { id ->
                val entry = requireNotNull(db.plateEntryDao().findById(id))
                require(entry.batchId == batchId)
                val newAddress = address?.trim()?.ifEmpty { null }
                val addressChanged = entry.addressPresetId != addressId || entry.addressOverride != newAddress
                db.plateEntryDao().upsert(entry.copy(
                    violationTypeId = violationId, addressPresetId = addressId,
                    addressOverride = newAddress,
                    gpsLat = if (addressChanged) null else entry.gpsLat,
                    gpsLon = if (addressChanged) null else entry.gpsLon,
                ))
            }
        }

    suspend fun addViolation(label: String) {
        val text = label.trim()
        require(text.isNotEmpty())
        val id = UUID.randomUUID().toString()
        db.violationTypeDao().upsert(ViolationTypeEntity(id = id, code = id, label = text))
    }

    suspend fun addAddress(address: String) {
        val text = address.trim()
        require(text.isNotEmpty())
        db.addressPresetDao().upsert(AddressPresetEntity(id = UUID.randomUUID().toString(), label = text, address = text))
    }
}
