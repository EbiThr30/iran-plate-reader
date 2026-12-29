package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.export.EvidenceImageSource
import com.example.iranplatereader.core.export.ExportEvidenceImage
import com.example.iranplatereader.core.export.ZipExportLimits
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * App-private JPEG storage. Callers must keep the bitmap valid until [save] returns and persist
 * the returned opaque ID alongside the correct record and image role. No association is inferred.
 * The caller must open images and perform exports off the UI thread.
 */
class EvidenceStore(context: Context) : EvidenceImageSource {
    private val directory = File(context.applicationContext.filesDir, "plate-evidence")

    // Test seam: inject failure into the Nth save() call (1-indexed).
    internal var failOnSaveNumber: Int? = null
        private set
    private var saveCount = 0

    internal fun failOnSave(number: Int) {
        failOnSaveNumber = number
        saveCount = 0
    }

    suspend fun save(bitmap: Bitmap): EvidenceImageId {
        saveCount++
        val failNumber = failOnSaveNumber
        if (failNumber != null && saveCount >= failNumber) {
            failOnSaveNumber = null
            throw IOException("Injected evidence store failure")
        }
        val id = EvidenceImageId(UUID.randomUUID())
        var published = false
        try {
            return withContext(Dispatchers.IO) {
                require(!bitmap.isRecycled) { "Cannot save a recycled bitmap" }
                currentCoroutineContext().ensureActive()
                if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
                    throw IOException("Cannot create private evidence directory")
                }
                val temporary = File.createTempFile("pending-", ".jpg.tmp", directory)
                try {
                    FileOutputStream(temporary).use { output ->
                        val bounded = BoundedOutputStream(output, ZipExportLimits.MAX_IMAGE_BYTES)
                        try {
                            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, bounded)) {
                                currentCoroutineContext().ensureActive()
                                bounded.failure?.let { throw it }
                                throw IOException("Cannot encode evidence as JPEG")
                            }
                        } catch (error: IOException) {
                            currentCoroutineContext().ensureActive()
                            bounded.failure?.let { throw it }
                            throw error
                        }
                        bounded.flush()
                        output.fd.sync()
                    }
                    currentCoroutineContext().ensureActive()
                    Files.move(temporary.toPath(), imageFile(id).toPath())
                    published = true
                    id
                } finally {
                    Files.deleteIfExists(temporary.toPath())
                }
            }
        } catch (cancelled: CancellationException) {
            if (published) {
                withContext(NonCancellable + Dispatchers.IO) {
                    Files.deleteIfExists(imageFile(id).toPath())
                }
            }
            throw cancelled
        }
    }

    override fun openImage(imageId: EvidenceImageId): ExportEvidenceImage? {
        val file = imageFile(imageId)
        val input = try {
            FileInputStream(file)
        } catch (error: FileNotFoundException) {
            if (!file.exists()) return null
            throw error
        }
        return ExportEvidenceImage(EvidenceImageFormat.JPEG, input)
    }

    /** A capture may replace an evidence reference, but not remove files an active export can reopen. */
    internal suspend fun <T> keepImagesDuringExport(block: suspend () -> T): T =
        exportEvidenceLock.withLock { block() }

    suspend fun delete(imageId: EvidenceImageId): Boolean = withContext(Dispatchers.IO) {
        exportEvidenceLock.withLock { Files.deleteIfExists(imageFile(imageId).toPath()) }
    }

    private companion object {
        val exportEvidenceLock = Mutex()
    }

    private fun imageFile(imageId: EvidenceImageId): File = File(directory, "${imageId.value}.jpg")
}

private class BoundedOutputStream(
    private val output: OutputStream,
    private val limit: Int,
) : OutputStream() {
    private var count = 0
    var failure: IOException? = null
        private set

    override fun write(value: Int) {
        try {
            ensureCapacity(1)
            output.write(value)
            count++
        } catch (error: IOException) {
            failure = error
            throw error
        }
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        require(offset >= 0 && length >= 0 && offset <= bytes.size - length)
        try {
            ensureCapacity(length)
            output.write(bytes, offset, length)
            count += length
        } catch (error: IOException) {
            failure = error
            throw error
        }
    }

    override fun flush() = output.flush()

    private fun ensureCapacity(length: Int) {
        if (length > limit - count) throw IOException("Evidence image exceeds the export size limit")
    }
}
