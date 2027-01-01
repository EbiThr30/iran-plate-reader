package com.example.iranplatereader.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.Transaction

@Dao
interface ProjectDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(project: ProjectEntity)

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun findById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects ORDER BY created_at_seconds DESC, created_at_nanos DESC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

@Dao
interface VehicleTrackDao {
    @Upsert
    suspend fun upsert(track: VehicleTrackEntity)

    @Query("SELECT * FROM vehicle_tracks WHERE id = :id")
    suspend fun findById(id: String): VehicleTrackEntity?

    @Query(
        """
        SELECT * FROM vehicle_tracks
        WHERE project_id = :projectId
        ORDER BY first_seen_ticks ASC, id ASC
        """,
    )
    suspend fun getByProject(projectId: String): List<VehicleTrackEntity>

    // Review needs only tracks in the selected batch and its owning project, not every
    // capture track in that project. The unique (batch_id, track_id) index prevents duplicates.
    // CROSS JOIN fixes the SQLite driving table to the batch's indexed entries, rather
    // than allowing the planner to walk every track in the project for a small batch.
    @Query("""
        SELECT t.* FROM plate_entries e
        CROSS JOIN batches b
        CROSS JOIN vehicle_tracks t
        WHERE e.batch_id = :batchId AND b.id = e.batch_id
          AND t.id = e.track_id AND t.project_id = b.project_id
    """)
    suspend fun listForReviewBatch(batchId: String): List<VehicleTrackEntity>

    @Query("SELECT COUNT(*) FROM vehicle_tracks WHERE project_id = :projectId")
    suspend fun countByProject(projectId: String): Int

    @Query("DELETE FROM vehicle_tracks WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

data class ObservationExportFootprint(val rowCount: Long, val textBytes: Long)

@Dao
abstract class PlateObservationDao {
    @Upsert
    protected abstract suspend fun writeObservation(observation: PlateObservationEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM vehicle_results WHERE selected_observation_id = :id AND track_id != :track)")
    protected abstract suspend fun conflicts(id: String, track: String): Boolean

    @Transaction
    open suspend fun upsert(observation: PlateObservationEntity) {
        require(!conflicts(observation.id, observation.trackId)) { "Observation belongs to another result track" }
        writeObservation(observation)
    }

    @Query("SELECT * FROM plate_observations WHERE id = :id")
    abstract suspend fun findById(id: String): PlateObservationEntity?

    @Query(
        """
        SELECT * FROM plate_observations
        WHERE track_id = :trackId
        ORDER BY timestamp_ticks ASC, id ASC
        """,
    )
    abstract suspend fun getByTrackInTimestampOrder(trackId: String): List<PlateObservationEntity>

    @Query("SELECT * FROM plate_observations WHERE track_id = :trackId")
    abstract suspend fun getByTrack(trackId: String): List<PlateObservationEntity>

    // REPLACE deletes the old row and would clear a valid selected_observation_id.
    @Transaction
    open suspend fun insertAll(observations: List<PlateObservationEntity>) {
        observations.forEach { upsert(it) }
    }

    @Query("SELECT COUNT(*) FROM plate_observations WHERE track_id = :trackId")
    abstract suspend fun countByTrack(trackId: String): Int

    // Small aggregate result; the caller checks this in the same transaction before
    // fetching the actual history. Count bytes rather than SQL character length
    // (length(TEXT) would stop at an embedded NUL).
    @Query("""
        SELECT COUNT(*) AS rowCount,
               COALESCE(SUM(length(CAST(id AS BLOB)) +
                            length(CAST(raw_ocr_text AS BLOB)) +
                            COALESCE(length(CAST(normalized_ocr_text AS BLOB)), 0) +
                            length(CAST(status AS BLOB))), 0) AS textBytes
        FROM plate_observations WHERE track_id = :trackId
    """)
    abstract suspend fun exportFootprint(trackId: String): ObservationExportFootprint

    @Query("DELETE FROM plate_observations WHERE id = :id")
    abstract suspend fun deleteById(id: String): Int
}

@Dao
abstract class VehicleResultDao {
    @Upsert
    protected abstract suspend fun writeResult(result: VehicleResultEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM plate_observations WHERE id = :id AND track_id = :track)")
    protected abstract suspend fun owns(id: String, track: String): Boolean

    @Transaction
    open suspend fun upsert(result: VehicleResultEntity) {
        result.selectedObservationId?.let {
            require(owns(it, result.trackId)) { "Selected observation must belong to the result track" }
        }
        writeResult(result)
    }

    @Query("SELECT EXISTS(SELECT 1 FROM vehicle_results WHERE frameImageId = :id COLLATE NOCASE OR cropImageId = :id COLLATE NOCASE)")
    abstract suspend fun referencesEvidence(id: String): Boolean

    @Query("SELECT * FROM vehicle_results WHERE id = :id")
    abstract suspend fun findById(id: String): VehicleResultEntity?

    // The record may be missing or be inconsistent in an older database. Only return a
    // result whose ID belongs to this entry's track and the selected batch's project.
    @Query("""
        SELECT r.* FROM plate_entries e
        CROSS JOIN batches b
        CROSS JOIN vehicle_tracks t
        CROSS JOIN vehicle_results r
        WHERE e.batch_id = :batchId AND b.id = e.batch_id
          AND t.id = e.track_id AND t.project_id = b.project_id
          AND r.id = e.vehicle_result_id AND r.track_id = t.id
    """)
    abstract suspend fun listForReviewBatch(batchId: String): List<VehicleResultEntity>

    @Query("SELECT * FROM vehicle_results WHERE track_id = :trackId")
    abstract suspend fun getByTrack(trackId: String): List<VehicleResultEntity>

    @Query(
        """
        SELECT vr.* FROM vehicle_results vr
        JOIN vehicle_tracks vt ON vt.id = vr.track_id
        WHERE vt.project_id = :projectId
        """,
    )
    abstract suspend fun listByProject(projectId: String): List<VehicleResultEntity>

    @Query("SELECT * FROM vehicle_results WHERE status = :status")
    abstract suspend fun listByStatus(status: String): List<VehicleResultEntity>

    @Query("SELECT * FROM vehicle_results WHERE status = 'needs_review'")
    abstract suspend fun listNeedsReview(): List<VehicleResultEntity>

    @Query("DELETE FROM vehicle_results WHERE id = :id")
    abstract suspend fun deleteById(id: String): Int
}

@Dao
interface ExportJobDao {
    @Upsert
    suspend fun upsert(job: ExportJobEntity)

    @Query("SELECT * FROM export_jobs WHERE id = :id")
    suspend fun findById(id: String): ExportJobEntity?

    @Query(
        """
        SELECT * FROM export_jobs
        WHERE project_id = :projectId
        ORDER BY created_at_seconds DESC, created_at_nanos DESC
        """,
    )
    suspend fun getByProject(projectId: String): List<ExportJobEntity>

    @Query("DELETE FROM export_jobs WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

@Dao
interface ViolationTypeDao {
    @Upsert
    suspend fun upsert(type: ViolationTypeEntity)

    @Query("SELECT * FROM violation_types ORDER BY sort_order ASC, label ASC")
    suspend fun getAll(): List<ViolationTypeEntity>

    @Query("SELECT * FROM violation_types WHERE is_active = 1 ORDER BY sort_order ASC, label ASC")
    suspend fun getActive(): List<ViolationTypeEntity>

    @Query("SELECT * FROM violation_types WHERE id = :id")
    suspend fun findById(id: String): ViolationTypeEntity?

    @Query("DELETE FROM violation_types WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

@Dao
interface AddressPresetDao {
    @Upsert
    suspend fun upsert(preset: AddressPresetEntity)

    @Query("SELECT * FROM address_presets ORDER BY sort_order ASC, label ASC")
    suspend fun getAll(): List<AddressPresetEntity>

    @Query("SELECT * FROM address_presets WHERE is_active = 1 ORDER BY sort_order ASC, label ASC")
    suspend fun getActive(): List<AddressPresetEntity>

    @Query("SELECT * FROM address_presets WHERE id = :id")
    suspend fun findById(id: String): AddressPresetEntity?

    @Query("DELETE FROM address_presets WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

@Dao
interface BatchDao {
    @Upsert
    suspend fun upsert(batch: BatchEntity)

    @Query("SELECT * FROM batches WHERE id = :id")
    suspend fun findById(id: String): BatchEntity?

    @Query("SELECT * FROM batches ORDER BY created_at_seconds DESC, created_at_nanos DESC")
    suspend fun getAll(): List<BatchEntity>

    @Query(
        """
        SELECT * FROM batches
        WHERE project_id = :projectId
        ORDER BY created_at_seconds DESC, created_at_nanos DESC
        """,
    )
    suspend fun getByProject(projectId: String): List<BatchEntity>

    @Query("DELETE FROM batches WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

data class LocalReviewCounts(
    val total: Int,
    val pending: Int,
    val confirmed: Int,
    val rejected: Int,
)

data class DashboardCounts(
    val total: Int, val pending: Int, val confirmed: Int, val rejected: Int,
    val recognized: Int, val unreadable: Int, val observations: Int, val tracks: Int,
)

data class DuplicatePlateRow(val id: String, val plate: String?)

@Dao
interface PlateEntryDao {
    @Query("""
        SELECT e.id, COALESCE(e.manual_plate_text, r.plate_text) AS plate
        FROM plate_entries e JOIN batches b ON b.id = e.batch_id
        LEFT JOIN vehicle_tracks t ON t.id = e.track_id AND t.project_id = b.project_id
        LEFT JOIN vehicle_results r ON r.id = e.vehicle_result_id AND r.track_id = t.id
    """)
    suspend fun duplicatePlates(): List<DuplicatePlateRow>


    @Query("""
        SELECT COUNT(*) AS total,
            COUNT(CASE WHEN e.review_status = 'needs_review' THEN 1 END) AS pending,
            COUNT(CASE WHEN e.review_status = 'human_confirmed' THEN 1 END) AS confirmed,
            COUNT(CASE WHEN e.review_status = 'rejected' THEN 1 END) AS rejected,
            COUNT(CASE WHEN TRIM(COALESCE(e.manual_plate_text, r.plate_text, '')) <> '' THEN 1 END) AS recognized,
            COUNT(CASE WHEN TRIM(COALESCE(e.manual_plate_text, r.plate_text, '')) = '' THEN 1 END) AS unreadable,
            (SELECT COUNT(*) FROM plate_observations) AS observations,
            (SELECT COUNT(*) FROM (SELECT DISTINCT track_id FROM plate_entries)) AS tracks
        FROM plate_entries e LEFT JOIN batches b ON b.id = e.batch_id
        LEFT JOIN vehicle_tracks t ON t.id = e.track_id AND t.project_id = b.project_id
        LEFT JOIN vehicle_results r ON r.id = e.vehicle_result_id AND r.track_id = t.id
    """)
    suspend fun dashboardCounts(): DashboardCounts

    @Upsert
    suspend fun upsert(entry: PlateEntryEntity)

    @Query("SELECT * FROM plate_entries WHERE id = :id")
    suspend fun findById(id: String): PlateEntryEntity?

    @Query("SELECT COUNT(*) FROM plate_entries")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM plate_entries WHERE review_status = :status")
    suspend fun countStatus(status: String): Int

    /** One read-only SQLite statement provides a consistent snapshot of local counts. */
    @Query("""
        SELECT COUNT(*) AS total,
            COUNT(CASE WHEN review_status = 'needs_review' THEN 1 END) AS pending,
            COUNT(CASE WHEN review_status = 'human_confirmed' THEN 1 END) AS confirmed,
            COUNT(CASE WHEN review_status = 'rejected' THEN 1 END) AS rejected
        FROM plate_entries
    """)
    suspend fun localReviewCounts(): LocalReviewCounts


    @Query("SELECT * FROM plate_entries WHERE batch_id = :batchId")
    suspend fun getByBatch(batchId: String): List<PlateEntryEntity>

    @Query("SELECT * FROM plate_entries WHERE vehicle_result_id = :vehicleResultId")
    suspend fun getByVehicleResult(vehicleResultId: String): List<PlateEntryEntity>

    @Query(
        """
        DELETE FROM plate_entries
        WHERE batch_id = :batchId AND vehicle_result_id = :vehicleResultId
        """,
    )
    suspend fun deleteByBatchAndVehicleResult(batchId: String, vehicleResultId: String): Int

    @Query("DELETE FROM plate_entries WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
