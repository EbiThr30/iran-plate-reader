package com.example.iranplatereader.core.database

import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ObservationOwnershipTest {
    private suspend fun rejects(write: suspend () -> Unit) {
        try {
            write()
            throw AssertionError("Cross-track association accepted")
        } catch (_: IllegalArgumentException) {
            // Ownership precondition.
        }
    }

    @Test fun checksInsertUpdateAndReverseMoves() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "ownership-${UUID.randomUUID()}.db"
        val db = PlateReaderDatabase.create(context, name)
        try {
            db.projectDao().insert(ProjectEntity("p", "fixture", 1, 0, "LIVE_CAMERA", null, 1, 1000))
            for (id in listOf("a", "b")) {
                db.vehicleTrackDao().upsert(VehicleTrackEntity(id, "p", 1, 2, 1, 1000, 1))
            }
            val observations = db.plateObservationDao()
            val results = db.vehicleResultDao()
            val observation = PlateObservationEntity("o", "a", 1, 1, 1000, "fixture", null, .9, "needs_review")
            observations.upsert(observation)
            val result = VehicleResultEntity("r", "a", "o", null, null, null, null, "needs_review", null, null)
            rejects { results.upsert(result.copy(trackId = "b")) }
            results.upsert(result)
            rejects { results.upsert(result.copy(trackId = "b")) }
            rejects { observations.upsert(observation.copy(trackId = "b")) }
            rejects { observations.insertAll(listOf(observation.copy(timestampTicks = 2), observation.copy(trackId = "b"))) }
            assertEquals(observation, observations.findById("o"))
            observations.insertAll(listOf(observation.copy(timestampTicks = 2)))
            assertEquals(result, results.findById("r"))
            results.upsert(result.copy(selectedObservationId = null))
            observations.upsert(observation.copy(trackId = "b"))
            assertEquals(null, results.findById("r")?.selectedObservationId)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
