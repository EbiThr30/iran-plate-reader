package com.example.iranplatereader.app.ui.batch

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuplicateWorkflowTest {
    @Test fun explicitMergeKeepAndUndoPreserveOriginalRoomRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            db.projectDao().insert(ProjectEntity("p", "synthetic", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.batchDao().upsert(BatchEntity("b", "synthetic", "p", 1, 0))
            listOf("a", "b", "c").forEach { id ->
                db.vehicleTrackDao().upsert(VehicleTrackEntity("t$id", "p", 0, 1, 1, 1, 1))
                db.plateEntryDao().upsert(PlateEntryEntity(id, "b", "t$id", null, manualPlateText = "12ب34567"))
            }
            val before = db.plateEntryDao().getByBatch("b").associateBy { it.id }
            val store = DuplicateAuditStore(context, true)
            DuplicateWorkflow(context, db, store).use { workflow ->
                var state = workflow.refresh()
                assertEquals(3L, state.pendingCount)
                assertEquals(3, state.logicalRecordCount)
                fun pair(a: String, b: String) = requireNotNull(state.pair(DuplicateKey.of(a,b)))
                val stale = pair("a","b")
                state = workflow.decide(stale, DuplicateDecision.MERGE)
                assertEquals(2, state.logicalRecordCount)
                assertEquals(2L, state.pendingCount)
                assertTrue(runCatching { workflow.decide(stale, DuplicateDecision.KEEP_SEPARATE) }.isFailure)
                state = workflow.decide(pair("a","c"), DuplicateDecision.KEEP_SEPARATE)
                assertTrue(runCatching { workflow.decide(pair("b","c"), DuplicateDecision.MERGE) }.isFailure)
                state = workflow.decide(pair("a","b"), DuplicateDecision.UNDO)
                assertEquals(3, state.logicalRecordCount)
                assertEquals(2L, state.pendingCount)
                assertEquals(listOf(DuplicateDecision.MERGE, DuplicateDecision.UNDO),
                    pair("a","b").audit.map { it.action })
                assertEquals(state.pendingCount, workflow.dashboard().pendingCount)
                assertEquals(state.logicalRecordCount, workflow.dashboard().logicalRecordCount)
                val exported = store.selectedHistory(setOf("b"))
                assertEquals(setOf("b"), exported.keys)
                val events = exported.getValue("b")
                assertTrue(events.startsWith("pair-1:MERGE@"))
                assertTrue(events.contains(" | pair-1:UNDO@"))
                assertFalse(events.contains("KEEP_SEPARATE"))
                assertEquals(before, db.plateEntryDao().getByBatch("b").associateBy { it.id })
            }
        } finally { db.close() }
    }
}
