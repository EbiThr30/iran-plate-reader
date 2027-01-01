package com.example.iranplatereader.core.export

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import java.util.zip.CRC32
import java.util.zip.ZipFile

/** Output was opened, written, flushed and closed; the provider could not prove the bytes. */
class ExportDestinationVerificationException(cause: Exception) : IOException("Written destination could not be verified", cause)

/** Output succeeded (and read-back succeeded if requested); only private stage cleanup failed. */
class ExportStageCleanupException(val destinationVerified: Boolean, cause: Exception) :
    IOException("Completed export; temporary stage cleanup failed", cause)

/** The app uses a private, bounded stage before opening a user-selected destination.
 *  Never deletes that destination: a provider may have returned a pre-existing document.
 */
object StagedFileExport {
    const val MAX_STAGE_BYTES: Long = 64L * 1024 * 1024
    private const val COPY_BUFFER_BYTES = 16 * 1024

    fun <T> write(
        cacheDirectory: File,
        destination: () -> OutputStream,
        checkCancelled: () -> Unit = {},
        maxBytes: Long = MAX_STAGE_BYTES,
        verifyZip: Boolean = false,
        // The active SAF path supplies a read-back stream for the same selected URI.
        // A provider can silently discard/truncate data even after flush and close succeed.
        readBack: (() -> InputStream)? = null,
        build: (openStage: () -> OutputStream) -> T,
    ): T {
        require(maxBytes > 0) { "Invalid export stage limit" }
        checkCancelled()
        // The caller supplies only the app-owned cache directory, not a document path.
        val stage = Files.createTempFile(cacheDirectory.toPath(), "lpi-export-", ".tmp").toFile()
        var failure: Throwable? = null
        try {
            var opened = false
            // Own closure so a faulty writer that fails to close cannot leave the file open.
            val result = stage.outputStream().use { fileOutput ->
                build {
                    check(!opened) { "Export stage opened more than once" }
                    opened = true
                    LimitedOutput(fileOutput, maxBytes, checkCancelled)
                }.also { check(opened) { "Export stage never opened" } }
            }
            checkCancelled()
            val expectedBytes = stage.length()
            check(expectedBytes in 1..maxBytes) { "Empty or oversized export stage" }
            if (verifyZip) verifyArchive(stage, checkCancelled)
            val digest = readBack?.let { MessageDigest.getInstance("SHA-256") }
            var copied = 0L
            stage.inputStream().use { source ->
                // The user-selected provider is not touched until build + close succeeded.
                checkCancelled()
                destination().use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        checkCancelled()
                        val size = source.read(buffer)
                        if (size < 0) break
                        if (size == 0 || size > expectedBytes - copied) throw IOException("Export stage changed during copy")
                        output.write(buffer, 0, size)
                        digest?.update(buffer, 0, size)
                        copied += size
                    }
                    checkCancelled()
                    output.flush()
                }
            }
            checkCancelled()
            if (copied != expectedBytes) throw IOException("Incomplete export stage copy")
            // Reopen only after the output stream closes successfully. Bound reads by the
            // private stage size; do not retain another file or trust provider-reported size.
            if (readBack != null) {
                try {
                    verifyDestination(readBack, expectedBytes, requireNotNull(digest).digest(), checkCancelled)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // Do not claim a verified success or imply no bytes were written. Never
                    // delete a URI: the provider may have returned a pre-existing document.
                    throw ExportDestinationVerificationException(error)
                }
            }
            checkCancelled()
            return result
        } catch (error: Throwable) {
            failure = error
            throw error
        } finally {
            // Only delete the exact file created by this invocation, on success/failure/cancellation.
            try {
                Files.deleteIfExists(stage.toPath())
            } catch (error: Exception) {
                if (failure != null) failure.addSuppressed(error)
                else throw ExportStageCleanupException(readBack != null, error)
            }
        }
    }

    private fun verifyDestination(
        readBack: () -> InputStream, expectedBytes: Long, expectedDigest: ByteArray, checkCancelled: () -> Unit,
    ) {
        val actualDigest = MessageDigest.getInstance("SHA-256")
        var actualBytes = 0L
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        checkCancelled()
        readBack().use { input ->
            while (true) {
                checkCancelled()
                // Read at most one byte beyond the expected size to detect stale trailing data.
                val limit = minOf(buffer.size.toLong(), expectedBytes - actualBytes + 1).toInt()
                val n = input.read(buffer, 0, limit)
                if (n < 0) break
                if (n == 0 || n > expectedBytes - actualBytes) throw IOException("Export destination length mismatch")
                actualDigest.update(buffer, 0, n)
                actualBytes += n
            }
        }
        if (actualBytes != expectedBytes || !MessageDigest.isEqual(expectedDigest, actualDigest.digest())) {
            throw IOException("Export destination read-back mismatch")
        }
    }

    // Check the completed central directory and recompute each member's CRC before
    // opening the selected URI. ZipFile alone does not guarantee a CRC check.
    private fun verifyArchive(stage: File, checkCancelled: () -> Unit) {
        ZipFile(stage).use { zip ->
            val names = mutableSetOf<String>()
            val buffer = ByteArray(COPY_BUFFER_BYTES)
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                checkCancelled()
                val entry = entries.nextElement()
                check(names.add(entry.name)) { "Duplicate ZIP member" }
                val crc = CRC32()
                var size = 0L
                zip.getInputStream(entry).use { input ->
                    while (true) {
                        checkCancelled()
                        val n = input.read(buffer)
                        if (n < 0) break
                        crc.update(buffer, 0, n)
                        size += n
                    }
                }
                check(size == entry.size && crc.value == entry.crc) { "ZIP member failed verification" }
            }
            check(names.isNotEmpty()) { "Empty ZIP archive" }
        }
    }

    private class LimitedOutput(
        private val output: OutputStream,
        private val limit: Long,
        private val checkCancelled: () -> Unit,
    ) : OutputStream() {
        private var count = 0L
        private var closed = false

        private fun reserve(size: Int) {
            checkCancelled()
            check(!closed) { "Export stage is closed" }
            if (size.toLong() > limit - count) throw IOException("Export exceeds stage byte limit")
            count += size
        }

        override fun write(value: Int) {
            reserve(1)
            output.write(value)
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            require(offset >= 0 && length >= 0 && offset <= buffer.size - length)
            reserve(length)
            output.write(buffer, offset, length)
        }

        override fun flush() {
            checkCancelled()
            output.flush()
        }

        override fun close() {
            if (!closed) {
                closed = true
                // The outer stage.use closes the actual file stream on any exit.
                output.flush()
            }
        }
    }
}
