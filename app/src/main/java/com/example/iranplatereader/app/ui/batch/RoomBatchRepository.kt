package com.example.iranplatereader.app.ui.batch

import androidx.room.withTransaction
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.core.database.AddressPresetEntity
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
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
    val sourceKind: String? = null,
    val track: VehicleTrackEntity? = null,
) {
    val plate: String? get() = entry.manualPlateText ?: result?.plateText
}

internal data class BatchSnapshot(
    val batches: List<BatchEntity>,
    val batch: BatchEntity?,
    val records: List<ReviewRecord>,
    val violations: List<ViolationTypeEntity>,
    val addresses: List<AddressPresetEntity>,
    val sourceKindsByProject: Map<String, String> = emptyMap(),
)

internal fun filterRecords(
    records: List<ReviewRecord>,
    search: String,
    status: String?,
    violation: String = "",
    address: String = "",
): List<ReviewRecord> =
    records.filter {
        (status == null || it.entry.reviewStatus == status) &&
            normalizePlateSearch(it.plate.orEmpty()).contains(normalizePlateSearch(search), ignoreCase = true) &&
            normalizePersianSearch(it.violation.orEmpty()).contains(normalizePersianSearch(violation), ignoreCase = true) &&
            normalizePersianSearch(it.address.orEmpty()).contains(normalizePersianSearch(address), ignoreCase = true)
    }

internal class StaleReviewException : IllegalArgumentException("Review snapshot changed; reload before deciding")

internal class RoomBatchRepository(
    private val db: PlateReaderDatabase,
    private val evidence: EvidenceStore? = null,
) {
    // All screen-initiated writes bind to the exact snapshot the operator saw.
    // These wrappers and their writes run in one Room transaction.
    private suspend fun requireCurrent(expected: List<ReviewRecord>, batchId: String, ids: Set<String>) {
        if (expected.isEmpty() || expected.size != ids.size ||
            expected.map { it.entry.id }.toSet() != ids ||
            expected.any { it.entry.batchId != batchId }) throw StaleReviewException()
        val byId = load(batchId).records.associateBy { it.entry.id }
        if (expected.any { byId[it.entry.id] != it }) throw StaleReviewException()
    }

    suspend fun decideReviewed(expected: ReviewRecord, approved: Boolean) =
        decideInternal(expected.entry.id, approved, expected)

    /** Inform the UI before the operator decides; the decision always checks again. */
    suspend fun reviewEvidenceStatus(record: ReviewRecord): ReviewEvidenceStatus {
        val store = evidence ?: return ReviewEvidenceStatus.INVALID
        if (record.result?.trackId != record.entry.trackId) return ReviewEvidenceStatus.INVALID
        return store.keepImagesDuringExport {
            val observation = record.result?.selectedObservationId?.let { db.plateObservationDao().findById(it) }
            verifyReviewEvidence(store, record.result, observation)
        }
    }

    suspend fun savePlateReviewed(expected: ReviewRecord, text: String) = db.withTransaction {
        requireCurrent(listOf(expected), expected.entry.batchId, setOf(expected.entry.id))
        savePlate(expected.entry.id, text)
    }

    suspend fun reopenReviewed(expected: ReviewRecord) = db.withTransaction {
        requireCurrent(listOf(expected), expected.entry.batchId, setOf(expected.entry.id))
        reopen(expected.entry.id)
    }

    suspend fun setReviewedOverrides(
        batchId: String, ids: Set<String>, expected: List<ReviewRecord>,
        violationId: String?, addressId: String?, address: String?,
        changeViolation: Boolean = true, changeAddress: Boolean = true,
    ) = db.withTransaction {
        requireCurrent(expected, batchId, ids)
        setOverrides(batchId, ids, violationId, addressId, address, changeViolation, changeAddress)
    }

    suspend fun load(batchId: String?): BatchSnapshot = db.withTransaction {
        val batches = db.batchDao().getAll()
        val batch = batches.firstOrNull { it.id == batchId }
        val sourceKindsByProject = db.projectDao().getAll().associate { it.id to it.sourceKind }
        val violations = db.violationTypeDao().getAll()
        val addresses = db.addressPresetDao().getAll()
        val records = batch?.let { selected ->
            val source = sourceKindsByProject[selected.projectId]
            // Three batch-scoped SELECTs instead of one result query per entry. Joins
            // deliberately enforce track/project ownership and avoid SQLite bind-list limits.
            val tracks = db.vehicleTrackDao().listForReviewBatch(selected.id).associateBy { it.id }
            val results = db.vehicleResultDao().listForReviewBatch(selected.id).associateBy { it.id }
            val violationById = violations.associateBy { it.id }
            val addressById = addresses.associateBy { it.id }
            db.plateEntryDao().getByBatch(selected.id).sortedBy { it.id }.map { entry ->
                val track = tracks[entry.trackId]
                // Keep missing or inconsistent links in the review list, but never display
                // another track's OCR or evidence or allow it through approval/export.
                val result = results[entry.vehicleResultId]?.takeIf { it.trackId == track?.id }
                ReviewRecord(
                    entry,
                    result,
                    violationById[entry.violationTypeId]?.label,
                    entry.addressOverride?.takeIf { it.isNotBlank() } ?: if (source == "VIDEO_FILE") null
                        else addressById[entry.addressPresetId]?.address,
                    source,
                    track,
                )
            }
        }.orEmpty()
        BatchSnapshot(batches, batch, records, violations, addresses, sourceKindsByProject)
    }

    suspend fun observations(batchId: String, entryId: String): List<PlateObservationEntity> = db.withTransaction {
        val batch = requireNotNull(db.batchDao().findById(batchId))
        val entry = requireNotNull(db.plateEntryDao().findById(entryId))
        require(entry.batchId == batchId)
        val track = requireNotNull(db.vehicleTrackDao().findById(entry.trackId))
        require(track.projectId == batch.projectId)
        db.plateObservationDao().getByTrackInTimestampOrder(track.id)
    }

    suspend fun savePlate(entryId: String, text: String) = db.withTransaction {
        val plate = text.trim()
        require(plate.isNotEmpty())
        val entry = requireNotNull(db.plateEntryDao().findById(entryId))
        require(entry.reviewStatus != "rejected") { "Reopen rejected records before editing" }
        db.plateEntryDao().upsert(entry.copy(
            manualPlateText = plate, reviewStatus = "needs_review", reviewedAtSeconds = null, reviewedAtNanos = null,
        ))
    }

    suspend fun decide(entryId: String, approved: Boolean) =
        decideInternal(entryId, approved, null)

    private suspend fun decideInternal(entryId: String, approved: Boolean, expected: ReviewRecord?) {
        if (!approved) {
            db.withTransaction { persistDecision(currentDecision(entryId, false, expected).record, false) }
            return
        }
        val store = evidence ?: throw ReviewEvidenceException()
        // The image deletion lock is acquired before any DB transaction, just like local export.
        // Do not hold a database transaction during image decoding, or reacquire this mutex inside it.
        store.keepImagesDuringExport {
            val candidate = db.withTransaction { currentDecision(entryId, true, expected) }
            if (!verifyReviewEvidence(store, candidate.record.result, candidate.observation).approvable) throw ReviewEvidenceException()
            db.withTransaction {
                // Recheck the exact selected record AND selected observation/timestamp after
                // decoding. A stale evidence manifest must not approve changed source metadata.
                val current = currentDecision(entryId, true, candidate.record)
                if (current.observation != candidate.observation) throw StaleReviewException()
                persistDecision(current.record, true)
            }
        }
    }

    private data class DecisionCandidate(val record: ReviewRecord, val observation: PlateObservationEntity?)

    private suspend fun currentDecision(
        entryId: String, approved: Boolean, expected: ReviewRecord?,
    ): DecisionCandidate {
        val entry = db.plateEntryDao().findById(entryId)
            ?: if (expected != null) throw StaleReviewException() else throw IllegalArgumentException("Record unavailable")
        val record = load(entry.batchId).records.singleOrNull { it.entry.id == entryId }
            ?: if (expected != null) throw StaleReviewException() else throw IllegalArgumentException("Record unavailable")
        if (expected != null && record != expected) throw StaleReviewException()
        require(entry.reviewStatus != "rejected" || !approved)
        require(!approved || !record.plate.isNullOrBlank())
        val selected = if (approved) {
            val linked = requireNotNull(record.result)
            require(linked.trackId == entry.trackId)
            require(!linked.frameImageId.isNullOrBlank() && !linked.cropImageId.isNullOrBlank() && linked.frameImageId != linked.cropImageId)
            val observation = requireNotNull(linked.selectedObservationId?.let { db.plateObservationDao().findById(it) })
            require(observation.trackId == entry.trackId)
            require(!record.violation.isNullOrBlank() && !record.address.isNullOrBlank())
            observation
        } else null
        return DecisionCandidate(record, selected)
    }

    private suspend fun persistDecision(record: ReviewRecord, approved: Boolean) {
        val now = Instant.now()
        db.plateEntryDao().upsert(record.entry.copy(
            manualPlateText = record.plate?.takeUnless { it.isBlank() },
            reviewStatus = if (approved) "human_confirmed" else "rejected",
            reviewedAtSeconds = now.epochSecond, reviewedAtNanos = now.nano,
        ))
    }

    suspend fun reopen(entryId: String) = db.withTransaction {
        val entry = requireNotNull(db.plateEntryDao().findById(entryId))
        require(entry.reviewStatus == "rejected")
        db.plateEntryDao().upsert(entry.copy(reviewStatus = "needs_review", reviewedAtSeconds = null, reviewedAtNanos = null))
    }

    suspend fun setDefaults(batchId: String, violationId: String?, addressId: String?) = db.withTransaction {
        val batch = requireNotNull(db.batchDao().findById(batchId))
        if (violationId != null) requireNotNull(db.violationTypeDao().findById(violationId))
        if (addressId != null) requireNotNull(db.addressPresetDao().findById(addressId))
        db.batchDao().upsert(batch.copy(defaultViolationTypeId = violationId, defaultAddressPresetId = addressId))
    }

    suspend fun setOverrides(
        batchId: String, ids: Set<String>, violationId: String?, addressId: String?, address: String?,
        changeViolation: Boolean = true, changeAddress: Boolean = true,
    ) = db.withTransaction {
        require(ids.isNotEmpty() && (changeViolation || changeAddress))
        val batch = requireNotNull(db.batchDao().findById(batchId))
        val video = db.projectDao().findById(batch.projectId)?.sourceKind == "VIDEO_FILE"
        require(!changeAddress || !video || addressId == null) { "Video address must be entered manually" }
        if (changeViolation && violationId != null) require(db.violationTypeDao().findById(violationId)?.isActive == true)
        if (changeAddress && addressId != null) requireNotNull(db.addressPresetDao().findById(addressId))
        require(!changeAddress || addressId == null || address.isNullOrBlank())
        val entries = ids.map { id -> requireNotNull(db.plateEntryDao().findById(id)).also {
            require(it.batchId == batchId && it.reviewStatus != "rejected")
        } }
        for (entry in entries) {
            val newViolation = if (changeViolation) violationId else entry.violationTypeId
            val newPreset = if (changeAddress) addressId else entry.addressPresetId
            val newAddress = if (changeAddress) address?.trim()?.ifEmpty { null } else entry.addressOverride
            val addressChanged = entry.addressPresetId != newPreset || entry.addressOverride != newAddress
            if (entry.violationTypeId == newViolation && !addressChanged) continue
            db.plateEntryDao().upsert(entry.copy(
                violationTypeId = newViolation, addressPresetId = newPreset, addressOverride = newAddress,
                gpsLat = if (addressChanged) null else entry.gpsLat,
                gpsLon = if (addressChanged) null else entry.gpsLon,
                reviewStatus = "needs_review", reviewedAtSeconds = null, reviewedAtNanos = null,
            ))
        }
    }

    suspend fun addViolation(label: String) {
        val text = label.trim()
        require(text.isNotEmpty())
        val id = UUID.randomUUID().toString()
        db.violationTypeDao().upsert(ViolationTypeEntity(id = id, code = id, label = text))
    }

    // Keep existing referenced labels intact. A replacement gets a distinct ID.
    suspend fun deactivateViolation(id: String) = db.withTransaction {
        val current = requireNotNull(db.violationTypeDao().findById(id))
        db.violationTypeDao().upsert(current.copy(isActive = false))
    }

    suspend fun replaceViolation(id: String, replacement: String) = db.withTransaction {
        val label = replacement.trim()
        require(label.isNotBlank())
        val current = requireNotNull(db.violationTypeDao().findById(id))
        require(current.isActive && current.label != label)
        val newId = UUID.randomUUID().toString()
        db.violationTypeDao().upsert(current.copy(isActive = false))
        db.violationTypeDao().upsert(ViolationTypeEntity(id = newId, code = newId, label = label))
    }

    suspend fun addAddress(address: String) {
        val text = address.trim()
        require(text.isNotEmpty())
        db.addressPresetDao().upsert(AddressPresetEntity(id = UUID.randomUUID().toString(), label = text, address = text))
    }
}
