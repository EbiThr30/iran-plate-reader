package com.example.iranplatereader.app.ui.batch

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.withTransaction
import com.example.iranplatereader.core.database.PlateReaderDatabase
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sidecar schema deliberately contains immutable record IDs, dates and human decisions only.
 * Private no-backup storage; leaves the existing Room schema, records and all evidence unchanged.
 * Candidate refresh may discover matches but NEVER writes decisions.
 */
internal class DuplicateAuditStore(context: Context, inMemory: Boolean = false) :
    SQLiteOpenHelper(context.applicationContext, if (inMemory) null
        else File(context.noBackupFilesDir, "duplicate-review-v1.db").absolutePath, null, 1,
        // Android's default corruption handler deletes the database and associated
        // journals before retrying the open. An empty replacement would silently
        // lose human decisions. Leave the damaged audit intact and fail closed.
        DatabaseErrorHandler { throw SQLiteDatabaseCorruptException("Duplicate audit damaged; original preserved") }) {

    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE candidates (
            first_id TEXT NOT NULL, second_id TEXT NOT NULL, discovered_ms INTEGER NOT NULL,
            PRIMARY KEY(first_id, second_id), CHECK(first_id < second_id))""")
        db.execSQL("""CREATE TABLE decisions (
            sequence INTEGER PRIMARY KEY AUTOINCREMENT, first_id TEXT NOT NULL,
            second_id TEXT NOT NULL, action TEXT NOT NULL CHECK(action IN ('MERGE','KEEP_SEPARATE','UNDO')),
            decided_ms INTEGER NOT NULL,
            FOREIGN KEY(first_id, second_id) REFERENCES candidates(first_id, second_id))""")
        db.execSQL("CREATE INDEX decisions_by_candidate ON decisions(first_id, second_id, sequence)")
    }

    // Never drop user records to upgrade an audit store; add an explicit migration when version changes.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported duplicate audit migration")

    fun latestDecisions(): Map<DuplicateKey, DuplicateDecision> {
        val result = mutableMapOf<DuplicateKey, DuplicateDecision>()
        readableDatabase.rawQuery("""
            SELECT d.first_id, d.second_id, d.action FROM decisions d
            JOIN (SELECT MAX(sequence) AS seq FROM decisions GROUP BY first_id, second_id) latest
            ON d.sequence = latest.seq
        """, null).use { cursor ->
            while (cursor.moveToNext()) {
                result[DuplicateKey(cursor.getString(0), cursor.getString(1))] =
                    DuplicateDecision.valueOf(cursor.getString(2))
            }
        }
        return result
    }

    fun history(db: SQLiteDatabase = readableDatabase): Map<DuplicateKey, List<DuplicateAudit>> {
        val history = linkedMapOf<DuplicateKey, MutableList<DuplicateAudit>>()
        db.rawQuery("SELECT first_id,second_id,sequence,action,decided_ms FROM decisions ORDER BY sequence", null)
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val key = DuplicateKey(cursor.getString(0), cursor.getString(1))
                    history.getOrPut(key) { mutableListOf() }.add(
                        DuplicateAudit(cursor.getLong(2), DuplicateDecision.valueOf(cursor.getString(3)), cursor.getLong(4)))
                }
            }
        return history
    }

    /** Local pair numbers group successive actions without revealing an unselected partner. */
    fun selectedHistory(selected: Set<String>): Map<String, String> {
        val output = mutableMapOf<String, StringBuilder>()
        val numbers = mutableMapOf<DuplicateKey, Int>()
        readableDatabase.rawQuery("SELECT first_id,second_id,action,decided_ms FROM decisions ORDER BY sequence", null)
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val key = DuplicateKey(cursor.getString(0), cursor.getString(1))
                    if (key.first !in selected && key.second !in selected) continue
                    val number = numbers.getOrPut(key) { numbers.size + 1 }
                    for (id in listOf(key.first, key.second)) {
                        if (id !in selected) continue
                        val events = output.getOrPut(id) { StringBuilder() }
                        if (events.isNotEmpty()) events.append(" | ")
                        events.append("pair-").append(number).append(':').append(cursor.getString(2))
                            .append('@').append(cursor.getLong(3))
                    }
                }
            }
        return output.mapValues { it.value.toString() }
    }

    fun decide(key: DuplicateKey, expectedSequence: Long?, action: DuplicateDecision, ids: Set<String>) {
        val sql = writableDatabase
        sql.beginTransaction()
        try {
            require(key.first in ids && key.second in ids)
            val events = history(sql)
            val latest = events[key]?.lastOrNull()
            require(latest?.sequence == expectedSequence) { "Decision changed; reload comparison" }
            val previous = latest?.action?.takeUnless { it == DuplicateDecision.UNDO }
            require(if (action == DuplicateDecision.UNDO) previous != null else previous == null)
            val decisions = events.mapValues { it.value.last().action }.toMutableMap()
            decisions[key] = action
            val links = decisions.filterValues { it == DuplicateDecision.MERGE }.keys
            val separate = decisions.filterValues { it == DuplicateDecision.KEEP_SEPARATE }.keys
            val components = DuplicateComponents(ids, links)
            require(separate.none(components::connected)) { "Conflicting explicit keep-separate decision" }
            val values = ContentValues().apply {
                put("first_id", key.first); put("second_id", key.second)
                put("action", action.name); put("decided_ms", System.currentTimeMillis())
            }
            // Persist only comparisons with a decision, atomically with the audit event.
            sql.insertWithOnConflict("candidates", null, ContentValues().apply {
                put("first_id", key.first)
                put("second_id", key.second)
                put("discovered_ms", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_IGNORE)
            sql.insertOrThrow("decisions", null, values)
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
    }
}

internal class DuplicateWorkflow(
    context: Context,
    private val database: PlateReaderDatabase,
    private val store: DuplicateAuditStore = DuplicateAuditStore(context),
) : Closeable {
    private val evidence = com.example.iranplatereader.app.media.EvidenceStore(context)

    // A manually entered pair without image references can still be reviewed.
    // For captured pairs, require each archive to bind its own frame AND crop.
    private suspend fun bound(record: ReviewRecord): Boolean {
        val result = record.result ?: return record.entry.vehicleResultId == null
        if (result.trackId != record.entry.trackId || result.id != record.entry.vehicleResultId) return false
        val observation = result.selectedObservationId?.let { database.plateObservationDao().findById(it) }
            ?: return false
        if (observation.trackId != result.trackId) return false
        val pair = evidence.archivedPair(observation.id, observation.trackId, observation.timestampTicks)
            ?: return false
        return result.frameImageId == pair.first.toString() && result.cropImageId == pair.second.toString() &&
            verifyReviewEvidence(evidence, result, observation).approvable
    }

    private suspend fun consistent(pair: DuplicatePair): Boolean {
        val records = listOf(pair.first.record, pair.second.record)
        val ids = records.flatMap { listOfNotNull(it.result?.frameImageId, it.result?.cropImageId) }
        return ids.distinct().size == ids.size && records.all { bound(it) }
    }

    suspend fun comparisonReady(pair: DuplicatePair): Boolean = withContext(Dispatchers.IO) {
        evidence.keepImagesDuringExport { consistent(pair) }
    }

    override fun close() = store.close()

    // Use one consistent Room transaction, pre-load all result/track maps per project.
    private suspend fun records() = database.withTransaction {
        val batches = database.batchDao().getAll()
        val projects = database.projectDao().getAll().associateBy { it.id }
        val violations = database.violationTypeDao().getAll().associateBy { it.id }
        val addresses = database.addressPresetDao().getAll().associateBy { it.id }
        batches.groupBy { it.projectId }.flatMap { (project, groups) ->
            val source = projects[project]?.sourceKind
            val tracks = database.vehicleTrackDao().getByProject(project).associateBy { it.id }
            val results = database.vehicleResultDao().listByProject(project).associateBy { it.id }
            groups.flatMap { batch ->
                database.plateEntryDao().getByBatch(batch.id).map { entry ->
                    val track = tracks[entry.trackId]
                    val result = results[entry.vehicleResultId]?.takeIf { it.trackId == track?.id }
                    DuplicateRecord(batch, ReviewRecord(entry, result,
                        violations[entry.violationTypeId]?.label,
                        entry.addressOverride?.takeIf { it.isNotBlank() } ?: if (source == "VIDEO_FILE") null
                            else addresses[entry.addressPresetId]?.address, source, track))
                }
            }
        }
    }

    private fun snapshot(records: List<DuplicateRecord>) =
        DuplicateSnapshot(records.associateBy { it.id }, store.history())

    suspend fun dashboard(): DuplicateCounts = withContext(Dispatchers.IO) {
        val plates = database.plateEntryDao().duplicatePlates().associate { it.id to candidatePlate(it.plate) }
        duplicateCounts(plates, store.latestDecisions())
    }

    suspend fun refresh(): DuplicateSnapshot = withContext(Dispatchers.IO) { snapshot(records()) }

    suspend fun decide(expected: DuplicatePair, action: DuplicateDecision): DuplicateSnapshot =
        withContext(Dispatchers.IO) {
            // Validate the exact displayed data and last audit decision within a Room read transaction.
            // A decision never edits Room itself; later edits don't silently rewrite existing audit history.
            evidence.keepImagesDuringExport {
                if (action != DuplicateDecision.UNDO) require(consistent(expected)) { "Invalid comparison evidence" }
                database.withTransaction {
                    val records = records()
                    val current = snapshot(records)
                    val pair = current.pair(expected.key)
                    require(pair == expected) { "Review data changed; reload comparison" }
                    require(action == DuplicateDecision.UNDO || expected.currentMatch)
                    store.decide(expected.key, expected.latest?.sequence, action, records.map { it.id }.toSet())
                    snapshot(records)
                }
            }
        }
}
