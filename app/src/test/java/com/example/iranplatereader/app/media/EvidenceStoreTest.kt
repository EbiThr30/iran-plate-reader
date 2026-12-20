package com.example.iranplatereader.app.media

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.EvidenceImageId
import java.io.File
import java.io.IOException
import java.util.Random
import java.util.UUID
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
}
