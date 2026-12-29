package com.example.iranplatereader.app.media

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.app.media.PlateSession
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.model.SourceKind
import java.io.File
import java.io.IOException
import java.util.Random
import java.util.UUID
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EvidenceStoreTest {
    @Test
    fun savesDistinctDecodablePrivateImagesAndDeletesOnlyTheRequestedId() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.RED)
            val first = store.save(bitmap)
            bitmap.eraseColor(Color.BLUE)
            val second = store.save(bitmap)
            assertNotEquals(first, second)
            val frame = requireNotNull(store.openImage(first))
            val crop = requireNotNull(store.openImage(second))
            assertEquals(EvidenceImageFormat.JPEG, frame.format)
            val firstBytes = frame.inputStream.use { it.readBytes() }
            val secondBytes = crop.inputStream.use { it.readBytes() }
            val firstBitmap = requireNotNull(BitmapFactory.decodeByteArray(firstBytes, 0, firstBytes.size))
            val secondBitmap = requireNotNull(BitmapFactory.decodeByteArray(secondBytes, 0, secondBytes.size))
            try {
                assertTrue(Color.red(firstBitmap.getPixel(0, 0)) > Color.blue(firstBitmap.getPixel(0, 0)))
                assertTrue(Color.blue(secondBitmap.getPixel(0, 0)) > Color.red(secondBitmap.getPixel(0, 0)))
            } finally {
                firstBitmap.recycle()
                secondBitmap.recycle()
            }
            assertTrue(store.delete(first))
            assertNull(store.openImage(first))
            assertFalse(store.delete(first))
            assertTrue(store.delete(second))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun missingIdAndRecycledBitmapDoNotProduceEvidence() {
        runBlocking {
            val store = EvidenceStore(ApplicationProvider.getApplicationContext<Application>())
            assertNull(store.openImage(EvidenceImageId(UUID.randomUUID())))
            val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            bitmap.recycle()
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { store.save(bitmap) }
            }
        }
    }

    @Test
    fun oversizedAndCancelledWritesLeaveNoEvidenceFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val directory = File(context.filesDir, "plate-evidence")
        val before = directory.list()?.toSet().orEmpty()
        val width = 2048
        val bitmap = Bitmap.createBitmap(width, width, Bitmap.Config.ARGB_8888)
        try {
            val random = Random(31)
            val pixels = IntArray(width * width) { random.nextInt() or (0xff shl 24) }
            bitmap.setPixels(pixels, 0, width, 0, 0, width, width)
            assertThrows(IOException::class.java) {
                runBlocking { store.save(bitmap) }
            }
            assertEquals(before, directory.list()?.toSet().orEmpty())
            val job = launch(start = CoroutineStart.UNDISPATCHED) { store.save(bitmap) }
            job.cancelAndJoin()
            assertEquals(before, directory.list()?.toSet().orEmpty())
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun secondImageWriteFailureLeavesOldPairReadableAndNoDanglingReferences() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                val boxA = Hit(0, .9f, 160f, 100f, 160f, 36f)
                val boxB = Hit(0, .9f, 80f, 100f, 60f, 36f)
                val readingA = Reading(boxA, "12ب34567", .83f)
                val readingB = Reading(boxB, "12ب34567", .83f)

                session.record(db, store, bitmap, 0, readingA)
                assertEquals(1, session.count)

                val batchId = db.batchDao().getAll().single().id
                val projectId = db.batchDao().findById(batchId)!!.projectId
                val trackA = db.vehicleTrackDao().getByProject(projectId).single()
                val resultA = db.vehicleResultDao().getByTrack(trackA.id).single()
                val frameIdA = EvidenceImageId(UUID.fromString(resultA.frameImageId!!))
                val cropIdA = EvidenceImageId(UUID.fromString(resultA.cropImageId!!))

                store.failOnSave(2)
                val bitmapB = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                assertThrows(IOException::class.java) {
                    runBlocking { session.record(db, store, bitmapB, 100_000L, readingB) }
                }

                val oldFrame = requireNotNull(store.openImage(frameIdA))
                val oldCrop = requireNotNull(store.openImage(cropIdA))
                oldFrame.inputStream.use { it.readBytes() }
                oldCrop.inputStream.use { it.readBytes() }

                val directory = File(context.filesDir, "plate-evidence")
                val remaining = directory.list()?.toSet().orEmpty()
                assertEquals(setOf("${frameIdA.value}.jpg", "${cropIdA.value}.jpg"), remaining)
                assertEquals(1, db.plateEntryDao().getByBatch(batchId).size)

                session.record(db, store, bitmapB, 200_000L, readingB)
                assertEquals(2, db.plateEntryDao().getByBatch(batchId).size)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun dbTransactionFailureLeavesNoDanglingReferencesAndRetryDoesNotDuplicate() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                val boxA = Hit(0, .9f, 160f, 100f, 160f, 36f)
                val boxB = Hit(0, .9f, 80f, 100f, 60f, 36f)
                val readingA = Reading(boxA, "12ب34567", .83f)
                val readingB = Reading(boxB, "12ب34567", .83f)

                session.record(db, store, bitmap, 0, readingA)
                assertEquals(1, session.count)

                val batchId = db.batchDao().getAll().single().id
                val projectId = db.batchDao().findById(batchId)!!.projectId
                val trackA = db.vehicleTrackDao().getByProject(projectId).single()
                val resultA = db.vehicleResultDao().getByTrack(trackA.id).single()
                val frameIdA = EvidenceImageId(UUID.fromString(resultA.frameImageId!!))
                val cropIdA = EvidenceImageId(UUID.fromString(resultA.cropImageId!!))

                val bitmapB = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                db.close()
                assertThrows(Exception::class.java) {
                    runBlocking { session.record(db, store, bitmapB, 100_000L, readingB) }
                }

                val directory = File(context.filesDir, "plate-evidence")
                val remaining = directory.list()?.toSet().orEmpty()
                assertEquals(setOf("${frameIdA.value}.jpg", "${cropIdA.value}.jpg"), remaining)

                val db2 = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
                val session2 = PlateSession(SourceKind.LIVE_CAMERA)
                try {
                    withContext(Dispatchers.IO) {
                        session2.record(db2, store, bitmap, 0, readingA)
                        session2.record(db2, store, bitmapB, 100_000L, readingB)
                        assertEquals(2, db2.plateEntryDao().getByBatch(db2.batchDao().getAll().single().id).size)
                    }
                } finally {
                    db2.close()
                }
            }
        } finally {
        }
    }

    @Test
    fun sameFileReopenAfterFailureRetriesWithoutDuplication() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Application>()
            val store = EvidenceStore(context)
            val tempFile = File.createTempFile("plate-reopen-test", ".db", context.cacheDir)
            tempFile.deleteOnExit()
            val db = Room.databaseBuilder(context, PlateReaderDatabase::class.java, tempFile.absolutePath).build()
            try {
                withContext(Dispatchers.IO) {
                    val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                    val session = PlateSession(SourceKind.LIVE_CAMERA)
                    val boxA = Hit(0, .9f, 160f, 100f, 160f, 36f)
                    val readingA = Reading(boxA, "12ب34567", .83f)

                    session.record(db, store, bitmap, 0, readingA)
                    assertEquals(1, session.count)

                    val batchId = db.batchDao().getAll().single().id
                    val entriesBefore = db.plateEntryDao().getByBatch(batchId).size
                    assertEquals(1, entriesBefore)

                    val projectId = db.batchDao().findById(batchId)!!.projectId
                    val trackA = db.vehicleTrackDao().getByProject(projectId).single()
                    val resultA = db.vehicleResultDao().getByTrack(trackA.id).single()
                    val frameIdA = EvidenceImageId(UUID.fromString(resultA.frameImageId!!))
                    val cropIdA = EvidenceImageId(UUID.fromString(resultA.cropImageId!!))

                    // Inject failure on the next save.
                    store.failOnSave(1)
                    val boxB = Hit(0, .9f, 80f, 100f, 60f, 36f)
                    val readingB = Reading(boxB, "99ب99999", .83f)
                    val bitmapB = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                    assertThrows(IOException::class.java) {
                        runBlocking { session.record(db, store, bitmapB, 100_000L, readingB) }
                    }

                    // Close and reopen the SAME file.
                    db.close()
                    val directory = File(context.filesDir, "plate-evidence")
                    val remainingAfterFailure = directory.list()?.toSet().orEmpty()
                    assertEquals(setOf("${frameIdA.value}.jpg", "${cropIdA.value}.jpg"), remainingAfterFailure)

                    val db2 = Room.databaseBuilder(context, PlateReaderDatabase::class.java, tempFile.absolutePath).build()
                    try {
                        withContext(Dispatchers.IO) {
                            // Same file: prior entry still present, no duplication.
                            val entriesAfterReopen = db2.plateEntryDao().getByBatch(batchId).size
                            assertEquals(entriesBefore, entriesAfterReopen)

                            // Retry succeeds on the same file (new session creates its own batch).
                            val session2 = PlateSession(SourceKind.LIVE_CAMERA)
                            session2.record(db2, store, bitmapB, 200_000L, readingB)
                            val newBatchCount = db2.batchDao().getAll().size
                            assertEquals(2, newBatchCount)

                            // Old evidence still readable, no dangling references.
                            val oldFrame = requireNotNull(store.openImage(frameIdA))
                            val oldCrop = requireNotNull(store.openImage(cropIdA))
                            oldFrame.inputStream.use { it.readBytes() }
                            oldCrop.inputStream.use { it.readBytes() }
                        }
                    } finally {
                        db2.close()
                    }
                }
            } finally {
                db.close()
            }
        }
    }
}
