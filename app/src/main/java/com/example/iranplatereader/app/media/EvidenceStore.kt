package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import com.example.iranplatereader.core.database.PlateReaderDatabase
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
    private val pending = File(context.applicationContext.filesDir, "pending-observations")

    // Test seam: inject failure into the Nth save() call (1-indexed).
    internal var failOnSaveNumber: Int? = null
        private set
    private var saveCount = 0

    // Test seam: pause after a successful publication but before the ID reaches the caller.
    internal var afterPublicationForTest: (suspend () -> Unit)? = null

    /** Synthetic-space injection only; production checks the destination filesystem. */
    internal var storageSpaceForTest: (() -> EvidenceStorageSpace)? = null

    internal fun failOnSave(number: Int) {
        failOnSaveNumber = number
        saveCount = 0
    }

    suspend fun save(bitmap: Bitmap): EvidenceImageId = save(bitmap, EvidenceImageId(UUID.randomUUID()))

    internal suspend fun save(bitmap: Bitmap, id: EvidenceImageId): EvidenceImageId {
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
                    val key = prepareEvidenceDirectory()
                    // Check each JPEG independently; free space can change after the pair preflight.
                    requireStorageSpace(1)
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

    /** Caller holds the common writer lock. Only abandoned app-owned temp files may be removed. */
    private fun prepareEvidenceDirectory(): Path {
        if ((!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) ||
            !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            throw IOException("Cannot create private evidence directory")
        }
        val key = directory.toPath().toAbsolutePath().normalize()
        if (key !in sweptDirectories) {
            EvidenceFileOperations.removeAbandonedTemps(key)
            sweptDirectories.add(key)
        }
        return key
    }

    private fun requireStorageSpace(images: Int) {
        val space = storageSpaceForTest?.invoke() ?: EvidenceStorageSpace(directory.totalSpace, directory.usableSpace)
        if (!EvidenceStoragePolicy.canWrite(space.totalBytes, space.usableBytes, images)) throw EvidenceSpaceException()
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
        val data = PendingPair(obs, track, ticks, frame, crop).bytes()
        val tmp = File.createTempFile("pending-", ".pair.tmp", archive)
        try {
            FileOutputStream(tmp).use { output ->
                output.write(data)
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

    /** A durable reservation precedes either JPEG. Only these explicitly owned IDs may be
     * reclaimed after interruption. Never infer ownership from a filename or missing row alone. */
    internal data class PendingPair(
        val observation: UUID, val track: UUID, val ticks: Long,
        val frame: EvidenceImageId, val crop: EvidenceImageId,
    ) {
        fun bytes(): ByteArray {
            val data = ByteBuffer.allocate(PAIR_BYTES).apply {
                for (id in listOf(observation, track, frame.value, crop.value)) {
                    putLong(id.mostSignificantBits)
                    putLong(id.leastSignificantBits)
                }
                putLong(ticks)
            }.array()
            return data + MessageDigest.getInstance("SHA-256").digest(data)
        }
    }

    /** Serialize the reservation, publication and Room commit against recovery across store
     * instances. The app has a single process. Named Room databases have separate journals. */
    internal suspend fun <T> withPendingPair(
        db: PlateReaderDatabase, observation: String, track: String, ticks: Long,
        block: suspend (PendingPair) -> T,
    ): T = publicationLock.withLock {
        val journal = journalDirectory(db)
        if (journal != null) recoverPendingLocked(db, journal)
        // A complete pair must fit before creating its journal or its first JPEG.
        writerLock.withLock {
            prepareEvidenceDirectory()
            requireStorageSpace(2)
        }
        val pair = PendingPair(UUID.fromString(observation), UUID.fromString(track), ticks,
            EvidenceImageId(UUID.randomUUID()), EvidenceImageId(UUID.randomUUID()))
        // An existing ID is not ours to reserve, regardless of how it was created.
        if (listOf(imageFile(pair.frame), imageFile(pair.crop), File(archive, "${pair.observation}.pair"))
                .any { Files.exists(it.toPath(), LinkOption.NOFOLLOW_LINKS) }) {
            throw IOException("Evidence reservation collides with existing file")
        }
        val marker = journal?.let { writeReservation(it, pair) }
        val result = block(pair)
        // If a committed marker cannot be removed, recovery checks Room next time.
        try { if (marker != null) Files.deleteIfExists(marker) } catch (_: IOException) { }
        result
    }

    internal suspend fun recoverPendingObservations(db: PlateReaderDatabase): Int = withContext(Dispatchers.IO) {
        publicationLock.withLock {
            val journal = journalDirectory(db) ?: return@withLock 0
            recoverPendingLocked(db, journal)
        }
    }

    private fun journalDirectory(db: PlateReaderDatabase): File? {
        val name = db.openHelper.databaseName ?: return null // in-memory test DB
        val digest = MessageDigest.getInstance("SHA-256").digest(name.toByteArray(Charsets.UTF_8))
        val key = digest.joinToString("") { "%02x".format(it) }
        return File(pending, key)
    }

    private fun writeReservation(journal: File, pair: PendingPair): Path {
        if ((!pending.isDirectory && !pending.mkdirs() && !pending.isDirectory) ||
            !Files.isDirectory(pending.toPath(), LinkOption.NOFOLLOW_LINKS) ||
            (!journal.isDirectory && !journal.mkdirs() && !journal.isDirectory) ||
            !Files.isDirectory(journal.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            throw IOException("Pending evidence journal unavailable")
        }
        val marker = File(journal, "${pair.observation}.txn").toPath()
        val temporary = File.createTempFile("pending-", ".txn.tmp", journal)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(pair.bytes())
                output.fd.sync()
            }
            EvidenceFileOperations.publishAtomically(temporary.toPath(), marker)
            return marker
        } finally { temporary.delete() }
    }

    private fun readReservation(path: Path): PendingPair? {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) != PAIR_BYTES + 32L) return null
        val bytes = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { it.readBytes() }
        if (bytes.size != PAIR_BYTES + 32) return null
        val buffer = ByteBuffer.wrap(bytes)
        fun nextId() = UUID(buffer.long, buffer.long)
        val observation = nextId()
        val track = nextId()
        val frame = EvidenceImageId(nextId())
        val crop = EvidenceImageId(nextId())
        val pair = PendingPair(observation, track, buffer.long, frame, crop)
        return pair.takeIf { frame != crop && path.fileName.toString() == "${observation}.txn" &&
            MessageDigest.isEqual(bytes, pair.bytes()) }
    }

    private suspend fun recoverPendingLocked(db: PlateReaderDatabase, journal: File): Int {
        if (!Files.isDirectory(pending.toPath(), LinkOption.NOFOLLOW_LINKS) ||
            !Files.isDirectory(journal.toPath(), LinkOption.NOFOLLOW_LINKS)) return 0
        var removed = 0
        Files.newDirectoryStream(journal.toPath(), "*.txn").use { entries ->
            for (marker in entries) {
                val pair = readReservation(marker) ?: continue
                // An observation may be nonselected, but still owns its archived pair. A present
                // observation or any result reference protects the entire pair, even if damaged.
                if (db.plateObservationDao().findById(pair.observation.toString()) != null ||
                    db.vehicleResultDao().referencesEvidence(pair.frame.toString()) ||
                    db.vehicleResultDao().referencesEvidence(pair.crop.toString())) {
                    Files.deleteIfExists(marker)
                    continue
                }
                // A conflicting, symlinked or malformed manifest is not this reservation's property.
                val manifest = File(archive, "${pair.observation}.pair").toPath()
                if (Files.exists(archive.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                    !Files.isDirectory(archive.toPath(), LinkOption.NOFOLLOW_LINKS)) continue
                if (Files.exists(manifest, LinkOption.NOFOLLOW_LINKS)) {
                    if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS) || Files.size(manifest) != PAIR_BYTES + 32L ||
                        !MessageDigest.isEqual(Files.newInputStream(manifest, LinkOption.NOFOLLOW_LINKS).use { it.readBytes() }, pair.bytes())) continue
                }
                val paths = listOf(imageFile(pair.frame).toPath(), imageFile(pair.crop).toPath())
                if (Files.exists(directory.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                    !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) continue
                // Refuse the reservation as a whole if an unexpected filesystem object appears.
                if (paths.any { Files.exists(it, LinkOption.NOFOLLOW_LINKS) &&
                        !Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }) continue
                exportEvidenceLock.withLock {
                    writerLock.withLock {
                        paths.forEach { if (Files.deleteIfExists(it)) removed++ }
                        Files.deleteIfExists(manifest)
                        Files.deleteIfExists(marker) // Last: interruption during cleanup is idempotent.
                    }
                }
            }
        }
        return removed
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
        } catch (_: SecurityException) {
            return null
        } catch (_: UnsupportedOperationException) {
            return null
        }
    }

    /** Approval/export must agree with any existing exact observation manifest. Older rows
     * with no manifest keep their prior DB-reference/manual-review path; unreadable, corrupt,
     * or conflicting manifests are never treated as legacy absence. No files are modified. */
    internal fun selectedPairConsistentWithArchive(
        observationId: String, trackId: String, ticks: Long, frame: EvidenceImageId, crop: EvidenceImageId,
    ): Boolean = try {
        val root = archive.toPath()
        if (Files.notExists(root, LinkOption.NOFOLLOW_LINKS)) true
        else if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) false
        else {
            // Old non-UUID observation IDs have no canonical archive path. Never resolve
            // arbitrary identifiers as filenames. The selected DB references still apply.
            val id = runCatching { UUID.fromString(observationId) }.getOrNull()
            if (id == null || !id.toString().equals(observationId, ignoreCase = true)) true
            else {
                val manifest = File(archive, "$id.pair").toPath()
                if (Files.notExists(manifest, LinkOption.NOFOLLOW_LINKS)) true
                else archivedPair(observationId, trackId, ticks) == (frame to crop)
            }
        }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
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
        val exportEvidenceLock = Mutex()
        // The manifest has one application process. Keep a single writer lock across store instances.
        val publicationLock = Mutex()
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
