package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.export.EvidenceImageSource
import com.example.iranplatereader.core.export.ExportEvidenceImage
import com.example.iranplatereader.core.export.ZipExportLimits
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.UUID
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

    private val archive = File(context.applicationContext.filesDir, "observation-pairs")

    // Test seam: inject failure into the Nth save() call (1-indexed).
    internal var failOnSaveNumber: Int? = null
        private set
    private var saveCount = 0

    // Test seam: pause after a successful publication but before the ID reaches the caller.
    internal var afterPublicationForTest: (suspend () -> Unit)? = null

    internal fun failOnSave(number: Int) {
        failOnSaveNumber = number
        saveCount = 0
    }

    suspend fun save(bitmap: Bitmap): EvidenceImageId {
        val id = EvidenceImageId(UUID.randomUUID())
        var published = false
        try {
            return withContext(Dispatchers.IO) {
                writerLock.withLock {
                    saveCount++
                    val failNumber = failOnSaveNumber
                    if (failNumber != null && saveCount >= failNumber) {
                        failOnSaveNumber = null
                        throw IOException("Injected evidence store failure")
                    }
                    require(!bitmap.isRecycled) { "Cannot save a recycled bitmap" }
                    currentCoroutineContext().ensureActive()
                    if ((!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) ||
                        !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                        throw IOException("Cannot create private evidence directory")
                    }
                    val key = directory.toPath().toAbsolutePath().normalize()
                    if (key !in sweptDirectories) {
                        EvidenceFileOperations.removeAbandonedTemps(key)
                        sweptDirectories.add(key)
                    }
                    // Preserve existing records instead of evicting evidence on a low-space device.
                    if (directory.usableSpace < STORAGE_RESERVE + ZipExportLimits.MAX_IMAGE_BYTES) {
                        throw EvidenceSpaceException()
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
                        EvidenceFileOperations.publishAtomically(temporary.toPath(), imageFile(id).toPath())
                        published = true
                        afterPublicationForTest?.invoke()
                        currentCoroutineContext().ensureActive()
                        id
                    } catch (failure: Throwable) {
                        // Do not hide the original error behind a separate cleanup failure.
                        try {
                            Files.deleteIfExists(temporary.toPath())
                        } catch (cleanup: Throwable) {
                            sweptDirectories.remove(key)
                            if (cleanup !== failure) failure.addSuppressed(cleanup)
                        }
                        throw failure
                    }
                }
            }
        } catch (failure: Throwable) {
            if (published) {
                // Publication succeeded but no caller received the ID; this file is not referenced.
                // Keep the original error/cancellation if the cleanup itself fails.
                try {
                    withContext(NonCancellable + Dispatchers.IO) {
                        writerLock.withLock { Files.deleteIfExists(imageFile(id).toPath()) }
                    }
                } catch (cleanup: Throwable) {
                    if (cleanup !== failure) failure.addSuppressed(cleanup)
                }
            }
            throw failure
        }
    }

    /** Publish before the Room transaction. Only a committed observation can resolve the pair.
     * Each manifest binds two UUIDs to the exact observation, track and source time.
     */
    internal fun archivePair(
        observationId: String, trackId: String, ticks: Long, frame: EvidenceImageId, crop: EvidenceImageId,
    ) {
        require(frame != crop)
        val obs = UUID.fromString(observationId)
        val track = UUID.fromString(trackId)
        if ((!archive.isDirectory && !archive.mkdirs() && !archive.isDirectory) ||
            !Files.isDirectory(archive.toPath(), LinkOption.NOFOLLOW_LINKS)) throw IOException("Archive unavailable")
        val data = ByteBuffer.allocate(PAIR_BYTES).apply {
            for (id in listOf(obs, track, frame.value, crop.value)) {
                putLong(id.mostSignificantBits)
                putLong(id.leastSignificantBits)
            }
            putLong(ticks)
        }.array()
        val tmp = File.createTempFile("pending-", ".pair.tmp", archive)
        try {
            FileOutputStream(tmp).use { output ->
                output.write(data)
                output.write(MessageDigest.getInstance("SHA-256").digest(data))
                output.fd.sync()
            }
            EvidenceFileOperations.publishAtomically(tmp.toPath(), File(archive, "$obs.pair").toPath())
        } finally {
            tmp.delete()
        }
    }

    /** Called only when the owning observation transaction fails. */
    internal fun forgetPair(observationId: String) {
        File(archive, "${UUID.fromString(observationId)}.pair").delete()
    }

    /** IO dispatcher. Legacy rows, damaged manifests and mismatched associations fail closed. */
    internal fun archivedPair(observationId: String, trackId: String, ticks: Long): Pair<EvidenceImageId, EvidenceImageId>? {
        try {
            if (!Files.isDirectory(archive.toPath(), LinkOption.NOFOLLOW_LINKS)) return null
            val file = File(archive, "${UUID.fromString(observationId)}.pair").toPath()
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) != PAIR_BYTES + 32L) return null
            val data = ByteArray(PAIR_BYTES)
            val checksum = ByteArray(32)
            java.io.DataInputStream(Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)).use {
                it.readFully(data)
                it.readFully(checksum)
            }
            if (!MessageDigest.isEqual(checksum, MessageDigest.getInstance("SHA-256").digest(data))) return null
            val buf = ByteBuffer.wrap(data)
            fun nextId() = UUID(buf.long, buf.long)
            if (nextId().toString() != observationId || nextId().toString() != trackId) return null
            val frame = EvidenceImageId(nextId())
            val crop = EvidenceImageId(nextId())
            if (frame == crop || buf.long != ticks || !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS) ||
                !Files.isRegularFile(imageFile(frame).toPath(), LinkOption.NOFOLLOW_LINKS) ||
                !Files.isRegularFile(imageFile(crop).toPath(), LinkOption.NOFOLLOW_LINKS)) return null
            return frame to crop
        } catch (_: IOException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
    }

    /** Only incomplete temp filenames are eligible; published UUID JPEGs are never swept. */
    internal suspend fun cleanupAbandonedTemporaryFiles(): Int = withContext(Dispatchers.IO) {
        writerLock.withLock {
            val key = directory.toPath().toAbsolutePath().normalize()
            EvidenceFileOperations.removeAbandonedTemps(key).also {
                if (Files.isDirectory(key, LinkOption.NOFOLLOW_LINKS)) sweptDirectories.add(key)
            }
        }
    }

    override fun openImage(imageId: EvidenceImageId): ExportEvidenceImage? =
        openPrivateReviewImage(imageId)?.let { ExportEvidenceImage(EvidenceImageFormat.JPEG, it) }

    /** Review reads only regular, private UUID files; do not follow a replaced symlink. */
    internal fun openPrivateReviewImage(imageId: EvidenceImageId): java.io.InputStream? {
        val path = imageFile(imageId).toPath()
        if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS) ||
            !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return null
        return Files.newInputStream(path, java.nio.file.StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)
    }

    /** A capture may replace an evidence reference, but not remove files an active export can reopen. */
    internal suspend fun <T> keepImagesDuringExport(block: suspend () -> T): T =
        exportEvidenceLock.withLock { block() }

    suspend fun delete(imageId: EvidenceImageId): Boolean = withContext(Dispatchers.IO) {
        exportEvidenceLock.withLock { Files.deleteIfExists(imageFile(imageId).toPath()) }
    }

    private companion object {
        const val PAIR_BYTES = 4 * 16 + 8
        const val STORAGE_RESERVE = 64L * 1024 * 1024
        val exportEvidenceLock = Mutex()
        // The manifest has one application process. Keep a single writer lock across store instances.
        val writerLock = Mutex()
        val sweptDirectories = mutableSetOf<Path>()
    }

    private fun imageFile(imageId: EvidenceImageId): File = File(directory, "${imageId.value}.jpg")
}

internal class EvidenceSpaceException : IOException("Insufficient space to save evidence")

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
