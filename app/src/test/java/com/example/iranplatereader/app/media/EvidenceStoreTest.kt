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
import java.nio.file.Files
import java.util.Random
import java.util.UUID
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertArrayEquals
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

    @Test fun activeExportKeepsSupersededImageReadableAcrossStoreInstances() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val firstStore = EvidenceStore(context)
        val secondStore = EvidenceStore(context)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val id = try { firstStore.save(bitmap) } finally { bitmap.recycle() }
        val removal = firstStore.keepImagesDuringExport {
            val deletion = async(start = CoroutineStart.UNDISPATCHED) { secondStore.delete(id) }
            assertNull(withTimeoutOrNull(200) { deletion.await() })
            repeat(2) { requireNotNull(firstStore.openImage(id)).inputStream.use { it.read() } }
            deletion
        }
        assertTrue(removal.await())
        assertNull(firstStore.openImage(id))
    }

    @Test
    fun exportRejectsSymlinkInsteadOfReadingUnrelatedPrivateFile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val directory = File(context.filesDir, "plate-evidence")
        assertTrue(directory.isDirectory || directory.mkdirs())
        val id = EvidenceImageId(UUID.randomUUID())
        val link = File(directory, "${id.value}.jpg").toPath()
        val sentinel = Files.createTempFile(context.cacheDir.toPath(), "synthetic-sentinel-", ".tmp")
        val expected = byteArrayOf(1, 2, 3, 4)
        try {
            Files.write(sentinel, expected)
            Files.createSymbolicLink(link, sentinel)
            val opened = store.openImage(id)
            opened?.inputStream?.close()
            assertNull(opened)
            assertNull(store.openPrivateReviewImage(id))
            assertTrue(store.delete(id))
            assertArrayEquals(expected, Files.readAllBytes(sentinel))
        } finally {
            Files.deleteIfExists(link)
            Files.deleteIfExists(sentinel)
        }
        Unit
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
    fun cancellationAfterAtomicPublicationRemovesOnlyUnreturnedImage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val directory = File(context.filesDir, "plate-evidence")
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            val prior = store.save(bitmap)
            val before = directory.list()?.toSet().orEmpty()
            val published = CompletableDeferred<Unit>()
            store.afterPublicationForTest = {
                published.complete(Unit)
                awaitCancellation()
            }
            val job = launch { store.save(bitmap) }
            try {
                withTimeout(5_000) { published.await() }
                assertEquals(before.size + 1, requireNotNull(directory.list()).size)
            } finally {
                job.cancelAndJoin()
                store.afterPublicationForTest = null
            }
            assertEquals(before, directory.list()?.toSet().orEmpty())
            requireNotNull(store.openImage(prior)).inputStream.use { it.read() }
            assertTrue(store.delete(prior))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun temporaryCleanupWaitsForWriterInAnotherStoreInstance() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val writer = EvidenceStore(context)
        val sweeper = EvidenceStore(context)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val entered = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        writer.afterPublicationForTest = {
            entered.complete(Unit)
            resume.await()
        }
        try {
            val saved = async { writer.save(bitmap) }
            val cleanup = try {
                withTimeout(5_000) { entered.await() }
                async(start = CoroutineStart.UNDISPATCHED) { sweeper.cleanupAbandonedTemporaryFiles() }
                    .also { assertNull(withTimeoutOrNull(200) { it.await() }) }
            } finally {
                resume.complete(Unit)
            }
            val id = saved.await()
            assertEquals(0, cleanup.await())
            requireNotNull(sweeper.openImage(id)).inputStream.use { it.read() }
            assertTrue(sweeper.delete(id))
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
    fun lowSpaceBeforePairOrBetweenImagesPreservesExistingRowsAndAllowsRetry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
        val total = 16L * 1024 * 1024 * 1024
        val enough = EvidenceStorageSpace(total, EvidenceStoragePolicy.requiredBytes(total, 2))
        val insufficient = EvidenceStorageSpace(total, EvidenceStoragePolicy.requiredBytes(total, 1) - 1)
        try {
            store.storageSpaceForTest = { enough }
            val session = PlateSession(SourceKind.LIVE_CAMERA)
            val first = Reading(Hit(0, .9f, 160f, 100f, 160f, 36f), "SYNTHETIC-A", .8f, valid = false)
            val second = Reading(Hit(0, .9f, 40f, 100f, 60f, 36f), "SYNTHETIC-B", .8f, valid = false)
            session.record(db, store, bitmap, 0, first)
            val batchId = db.batchDao().getAll().single().id
            val entry = db.plateEntryDao().getByBatch(batchId).single()
            val result = requireNotNull(db.vehicleResultDao().findById(requireNotNull(entry.vehicleResultId)))
            val ids = listOf(result.frameImageId, result.cropImageId).map { EvidenceImageId(UUID.fromString(requireNotNull(it))) }
            val contents = ids.map { requireNotNull(store.openImage(it)).inputStream.use { input -> input.readBytes() } }
            val directory = File(context.filesDir, "plate-evidence")
            val before = directory.list()?.toSet().orEmpty()

            // Pair budget is just below the required amount: no first JPEG should be published.
            store.storageSpaceForTest = { EvidenceStorageSpace(total, enough.usableBytes - 1) }
            assertThrows(EvidenceSpaceException::class.java) { runBlocking { session.record(db, store, bitmap, 2_000_000L, second) } }
            assertEquals(before, directory.list()?.toSet().orEmpty())
            assertEquals(1, db.plateEntryDao().countAll())

            // The filesystem has sufficient space at preflight and first image, but another
            // process uses space before crop. The capture transaction must roll back its own JPEG.
            var checks = 0
            store.storageSpaceForTest = { if (++checks <= 2) enough else insufficient }
            assertThrows(EvidenceSpaceException::class.java) { runBlocking { session.record(db, store, bitmap, 2_100_000L, second) } }
            assertEquals(3, checks)
            assertEquals(before, directory.list()?.toSet().orEmpty())
            assertEquals(1, db.plateEntryDao().countAll())
            ids.forEachIndexed { index, id ->
                assertArrayEquals(contents[index], requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() })
            }
            store.storageSpaceForTest = { enough }
            session.record(db, store, bitmap, 2_200_000L, second)
            assertEquals(2, db.plateEntryDao().countAll())
        } finally {
            bitmap.recycle()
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
}
