package com.example.iranplatereader.app.ui.batch

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
        else File(context.noBackupFilesDir, "duplicate-review-v1.db").absolutePath, null, 1) {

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

    fun sync(keys: Set<DuplicateKey>) {
        val sql = writableDatabase
        sql.beginTransaction()
        try {
            keys.forEach { key ->
                val values = ContentValues().apply {
                    put("first_id", key.first); put("second_id", key.second)
                    put("discovered_ms", System.currentTimeMillis())
                }
                sql.insertWithOnConflict("candidates", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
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

    private fun snapshot(records: List<DuplicateRecord>): DuplicateSnapshot {
        val ids = records.associateBy { it.id }
        val current = suggestDuplicateKeys(records)
        store.sync(current)
        val history = store.history()
        // Old resolved comparisons remain inspectable even if OCR was edited later.
        val pairs = (current + history.keys).mapNotNull { key ->
            val first = ids[key.first] ?: return@mapNotNull null
            val second = ids[key.second] ?: return@mapNotNull null
            DuplicatePair(key, first, second, key in current, history[key].orEmpty())
        }.sortedWith(compareBy<DuplicatePair> { it.decision != null }.thenByDescending { it.currentMatch }
            .thenBy { it.key.first }.thenBy { it.key.second })
        val components = DuplicateComponents(ids.keys, pairs.filter { it.decision == DuplicateDecision.MERGE }.map { it.key })
        return DuplicateSnapshot(pairs, ids.size, components.linkedCount, components.logicalCount,
            pairs.count { it.decision == null && it.currentMatch })
    }

    suspend fun refresh(): DuplicateSnapshot = withContext(Dispatchers.IO) { snapshot(records()) }

    suspend fun decide(expected: DuplicatePair, action: DuplicateDecision): DuplicateSnapshot =
        withContext(Dispatchers.IO) {
            // Validate the exact displayed data and last audit decision within a Room read transaction.
            // A decision never edits Room itself; later edits don't silently rewrite existing audit history.
            database.withTransaction {
                val records = records()
                val current = snapshot(records)
                val pair = current.pairs.singleOrNull { it.key == expected.key }
                require(pair == expected) { "Review data changed; reload comparison" }
                require(action == DuplicateDecision.UNDO || expected.currentMatch)
                store.decide(expected.key, expected.latest?.sequence, action, records.map { it.id }.toSet())
                snapshot(records)
            }
        }
}
