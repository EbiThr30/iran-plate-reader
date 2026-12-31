package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.model.SourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VideoMotionSessionTest {
    private val first = Hit(0, .9f, 200f, 205f, 28f, 10f)
    private fun bitmap(box: Hit, seed: Int = 1): Bitmap {
        val small = IntArray(320 * 180) { 40 }
        val cx = (box.x / 2).toInt(); val cy = (box.y / 2).toInt() - 10
        val rng = Random(seed)
        for (dy in -28..28) for (dx in -30..30) {
            val value = rng.nextInt(32, 224)
            if (cx + dx in 0..319 && cy + dy in 0..179)
                small[(cy + dy) * 320 + cx + dx] = value
        }
        val argb = IntArray(640 * 360) { i ->
            val v = small[(i / 640 / 2) * 320 + (i % 640 / 2)]
            0xff000000.toInt() or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(argb, 640, 360, Bitmap.Config.ARGB_8888)
    }

    @Test fun motionOnlyLinksUnreadVideoButNeverInventsOrMergesConflictingReadings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val store = EvidenceStore(context)
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/motion")
                suspend fun sample(t: Long, x: Float, reading: String?, valid: Boolean = false) {
                    val box = first.copy(x = x)
                    val frame = bitmap(box)
                    try {
                        val readings = reading?.let { listOf(Reading(box, it, .9f, valid)) }.orEmpty()
                        session.recordFrame(db, store, frame, t, readings)
                    } finally { frame.recycle() }
                }
                sample(0, 200f, "")
                sample(200_000, 220f, null) // No detector observation.
                sample(400_000, 240f, "")
                sample(600_000, 260f, "12ب34567", true)
                assertEquals(1, session.count)
                val track = db.vehicleTrackDao().getByProject(session.groupId).single()
                assertEquals(3, track.observationCount)
                assertEquals(3, db.plateObservationDao().countByTrack(track.id))
                sample(800_000, 280f, "12ب34568", true)
                assertEquals(2, session.count) // Conflicting complete results are still separate.
            }
        } finally { db.close() }
    }

    @Test fun restoredLegacyPolicyStaysOffAndNewPolicyPersistsWithoutMotionPixels() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val uri = "content://synthetic/motion-policy"
                val options = VideoProcessingOptions()
                val fresh = PlateSession(SourceKind.VIDEO_FILE, uri)
                val snapshot = fresh.snapshot(options)
                assertTrue(PlateSession.restoreVideo(db, uri, snapshot).first.visualMotionEnabled)
                val legacy = JSONObject(snapshot).apply { remove("visualMotion") }.toString()
                val restored = PlateSession.restoreVideo(db, uri, legacy).first
                assertFalse(restored.visualMotionEnabled)
                assertFalse(PlateSession.restoreVideo(db, uri, restored.snapshot(options)).first.visualMotionEnabled)
            }
        } finally { db.close() }
    }
}
