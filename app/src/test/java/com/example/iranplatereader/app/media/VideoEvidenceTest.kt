package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.model.SourceKind
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VideoEvidenceTest {
    @Test
    fun scaledBoundsAreClippedWithoutLosingFractionalEdges() {
        val box = Hit(0, .9f, 4f, 28f, 12f, 12f)
        assertEquals(EvidenceBounds(0, 44, 20, 60), scaledEvidenceBounds(box, 80, 30, 160, 60))
        assertEquals(
            EvidenceBounds(4, 4, 8, 8),
            scaledEvidenceBounds(Hit(0, .9f, 4f, 4f, 2f, 2f), 8, 8, 12, 12),
        )
    }

    @Test
    fun aStrongBoxAloneCannotReplaceActualPartialText() {
        val box = Hit(0, .95f, 50f, 30f, 50f, 20f)
        val unreadable = Reading(box, "", .95f, valid = false)
        val partial = Reading(box, "12", .51f, valid = false)
        val complete = Reading(box, "12ب34567", .49f, valid = true)
        assertFalse(unreadable.hasBetterEvidenceThan(partial))
        assertTrue(partial.hasBetterEvidenceThan(unreadable))
        assertTrue(complete.hasBetterEvidenceThan(partial))
        assertFalse(complete.hasBetterEvidenceThan(complete))
    }

    @Test
    fun storedWinningVideoFrameIsOutlinedButMatchedCropIsNot() = runBlocking {
        withContext(Dispatchers.IO) {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val store = EvidenceStore(context)
            val inference = Bitmap.createBitmap(100, 60, Bitmap.Config.ARGB_8888)
            val evidence = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
            try {
                val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
                try {
                    val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/video")
                    val box = Hit(0, .92f, 50f, 30f, 50f, 20f)
                    session.record(db, store, inference, 1_000L, Reading(box, "12ب34567", .9f)) { evidence }
                    session.record(db, store, inference, 201_000L, Reading(box, "12ب34567", .8f)) {
                        error("A weaker observation must not render another evidence frame")
                    }
                    val batch = db.batchDao().getAll().single()
                    val entry = db.plateEntryDao().getByBatch(batch.id).single()
                    val result = checkNotNull(db.vehicleResultDao().findById(entry.vehicleResultId!!))
                    val frameId = EvidenceImageId(UUID.fromString(result.frameImageId!!))
                    val cropId = EvidenceImageId(UUID.fromString(result.cropImageId!!))
                    try {
                        val frame = readBitmap(store, frameId)
                        try {
                            val crop = readBitmap(store, cropId)
                            try {
                                assertEquals(1, session.count)
                                assertEquals(200, frame.width)
                                assertEquals(120, frame.height)
                                assertEquals(100, crop.width)
                                assertEquals(40, crop.height)
                                val border = frame.getPixel(50, 60)
                                assertTrue(Color.green(border) - Color.red(border) > 40)
                                val cropEdge = crop.getPixel(0, 20)
                                assertTrue(kotlin.math.abs(Color.green(cropEdge) - Color.red(cropEdge)) < 12)
                                assertEquals(Color.GRAY, evidence.getPixel(50, 60))
                                assertFalse(evidence.isRecycled)
                            } finally {
                                crop.recycle()
                            }
                        } finally {
                            frame.recycle()
                        }
                    } finally {
                        store.delete(frameId)
                        store.delete(cropId)
                    }
                } finally {
                    db.close()
                }
            } finally {
                inference.recycle()
                evidence.recycle()
            }
        }
        Unit
    }

    @Test
    fun storedCameraFrameIsOutlinedWithoutChangingCropOrSource() = runBlocking {
        withContext(Dispatchers.IO) {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val store = EvidenceStore(context)
            val source = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
            val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
            try {
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                session.record(db, store, source, 1_000L, Reading(Hit(0, .92f, 100f, 60f, 100f, 40f), "SYNTHETIC", .9f))
                val entry = db.plateEntryDao().getByBatch(db.batchDao().getAll().single().id).single()
                val result = checkNotNull(db.vehicleResultDao().findById(entry.vehicleResultId!!))
                val frameId = EvidenceImageId(UUID.fromString(result.frameImageId!!))
                val cropId = EvidenceImageId(UUID.fromString(result.cropImageId!!))
                try {
                    val frame = readBitmap(store, frameId)
                    val crop = readBitmap(store, cropId)
                    try {
                        assertEquals(200, frame.width)
                        assertEquals(120, frame.height)
                        assertEquals(100, crop.width)
                        assertEquals(40, crop.height)
                        val border = frame.getPixel(50, 60)
                        assertTrue(Color.green(border) - Color.red(border) > 40)
                        val cropEdge = crop.getPixel(0, 20)
                        assertTrue(kotlin.math.abs(Color.green(cropEdge) - Color.red(cropEdge)) < 12)
                        assertEquals(Color.GRAY, source.getPixel(50, 60))
                        assertFalse(source.isRecycled)
                    } finally { frame.recycle(); crop.recycle() }
                } finally { store.delete(frameId); store.delete(cropId) }
            } finally { source.recycle(); db.close() }
        }
        Unit
    }

    private fun readBitmap(store: EvidenceStore, id: EvidenceImageId): Bitmap =
        checkNotNull(checkNotNull(store.openImage(id)).inputStream.use { BitmapFactory.decodeStream(it) })
}
