package com.example.iranplatereader.core.export

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.util.concurrent.CancellationException

class StagedFileExportTest {
    private fun withCache(block: (File) -> Unit) {
        val cache = Files.createTempDirectory("stage-test-").toFile()
        try {
            // Unrelated app file must never be removed by export cleanup.
            File(cache, "sentinel").writeText("preserve")
            block(cache)
            assertEquals(listOf("sentinel"), cache.list()?.sorted())
            assertEquals("preserve", File(cache, "sentinel").readText())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun corruptMemberCannotOverwriteDestination() = withCache { cache ->
        val bytes = ByteArrayOutputStream()
        val payload = "synthetic-payload".toByteArray()
        java.util.zip.ZipOutputStream(bytes).use { zip ->
            val member = java.util.zip.ZipEntry("test").apply {
                method = java.util.zip.ZipEntry.STORED
                size = payload.size.toLong()
                crc = java.util.zip.CRC32().apply { update(payload) }.value
            }
            zip.putNextEntry(member)
            zip.write(payload)
            zip.closeEntry()
        }
        val valid = bytes.toByteArray()
        val copy = ByteArrayOutputStream()
        StagedFileExport.write(cache, { copy }, verifyZip = true) { open -> open().use { it.write(valid) } }
        assertArrayEquals(valid, copy.toByteArray())
        val offset = valid.toString(Charsets.ISO_8859_1).indexOf("synthetic-payload")
        assertTrue(offset > 0)
        valid[offset] = 0
        var opened = false
        assertThrows(IllegalStateException::class.java) {
            StagedFileExport.write(cache, { opened = true; copy }, verifyZip = true) { open ->
                open().use { it.write(valid) }
            }
        }
        assertFalse(opened)
    }

    @Test
    fun `completed stage copies bytes and deletes only its owned file`() = withCache { cache ->
        val output = ByteArrayOutputStream()
        var built = false
        val expected = ByteArray(64) { (it % 5).toByte() }
        val count = StagedFileExport.write(cache, destination = {
            assertTrue(built)
            output
        }, maxBytes = expected.size.toLong()) { open ->
            open().use { it.write(expected) }
            built = true
            2
        }
        assertEquals(2, count)
        assertArrayEquals(expected, output.toByteArray())
    }

    @Test
    fun `incomplete or oversized stage never opens existing destination`() = withCache { cache ->
        var opened = false
        val destination = {
            opened = true
            error("Destination must not be opened")
        }
        assertThrows(IOException::class.java) {
            StagedFileExport.write(cache, destination, maxBytes = 4) { open ->
                open().use { output ->
                    output.write(byteArrayOf(1, 2, 3, 4))
                    output.write(5)
                }
            }
        }
        assertThrows(IllegalStateException::class.java) {
            StagedFileExport.write(cache, destination) { open ->
                open().use { it.write(1) }
                error("build failed")
            }
        }
        assertFalse(opened)
    }

    @Test
    fun `copy cancellation leaves destination intact for operator inspection and cleans stage`() = withCache { cache ->
        var cancelled = false
        var closed = false
        val output = object : ByteArrayOutputStream() {
            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                super.write(buffer, offset, length)
                cancelled = true
            }
            override fun close() { closed = true }
        }
        assertThrows(CancellationException::class.java) {
            StagedFileExport.write(cache, { output }, checkCancelled = {
                if (cancelled) throw CancellationException()
            }) { open ->
                open().use { it.write(ByteArray(32 * 1024) { 1 }) }
            }
        }
        assertTrue(closed)
        assertTrue(output.size() in 1 until 32 * 1024)
    }

    @Test
    fun `readback verifies exact provider bytes only after output closes`() = withCache { cache ->
        val expected = ByteArray(50_000) { (it % 239).toByte() }
        var closed = false
        val output = object : ByteArrayOutputStream() {
            override fun close() { closed = true }
        }
        val receipt = StagedFileExport.write(cache, { output }, readBack = {
            assertTrue(closed)
            // Deliberately return short chunks to exercise streamed read-back.
            object : java.io.ByteArrayInputStream(output.toByteArray()) {
                override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, minOf(len, 37))
            }
        }) { open -> open().use { it.write(expected) }; 7 }
        assertEquals(7, receipt)
        assertArrayEquals(expected, output.toByteArray())
    }

    @Test
    fun `silent truncation same length corruption and extra trailing bytes cannot report verified success`() = withCache { cache ->
        val expected = ByteArray(32_000) { (it % 251).toByte() }
        for (transform in listOf<(ByteArray) -> ByteArray>(
            { it.copyOf(it.size / 2) },
            { it.copyOf().apply { this[100] = 0xff.toByte() } },
            { it + byteArrayOf(1) },
        )) {
            val written = ByteArrayOutputStream()
            var actual: ByteArray? = null
            val output = object : OutputStream() {
                override fun write(value: Int) = written.write(value)
                override fun write(buffer: ByteArray, offset: Int, length: Int) = written.write(buffer, offset, length)
                override fun close() { actual = transform(written.toByteArray()) }
            }
            assertThrows(ExportDestinationVerificationException::class.java) {
                StagedFileExport.write(cache, { output }, readBack = { requireNotNull(actual).inputStream() }) { open ->
                    open().use { it.write(expected) }
                }
            }
            assertArrayEquals(transform(expected), actual) // Never delete/repair a user-selected output.
        }
    }

    @Test
    fun `write only provider is reported written but unverified and is never deleted`() = withCache { cache ->
        val expected = ByteArray(100) { 37 }
        val output = ByteArrayOutputStream()
        val failure = assertThrows(ExportDestinationVerificationException::class.java) {
            StagedFileExport.write(cache, { output }, readBack = { throw SecurityException("Synthetic read denial") }) { open ->
                open().use { it.write(expected) }
            }
        }
        assertTrue(failure.cause is SecurityException)
        assertArrayEquals(expected, output.toByteArray())
    }

    @Test
    fun `external storage full after partial write cannot report success or attempt readback`() = withCache { cache ->
        val expected = ByteArray(40_000) { 42 }
        val partial = ByteArrayOutputStream()
        var closed = false
        var read = false
        val output = object : OutputStream() {
            override fun write(value: Int) = partial.write(value)
            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                if (partial.size() == 0) partial.write(buffer, offset, length)
                else {
                    partial.write(buffer, offset, 9)
                    throw IOException("Synthetic ENOSPC")
                }
            }
            override fun close() { closed = true }
        }
        val failure = assertThrows(IOException::class.java) {
            StagedFileExport.write(cache, { output }, readBack = { read = true; partial.toByteArray().inputStream() }) { open ->
                open().use { it.write(expected) }
            }
        }
        assertEquals("Synthetic ENOSPC", failure.message)
        assertTrue(closed)
        assertFalse(read)
        assertTrue(partial.size() in 1 until expected.size)
        assertArrayEquals(expected.copyOf(partial.size()), partial.toByteArray())
    }

    @Test
    fun `cancellation during provider readback propagates instead of verified success`() = withCache { cache ->
        val output = ByteArrayOutputStream()
        var cancelled = false
        var closed = false
        assertThrows(CancellationException::class.java) {
            StagedFileExport.write(cache, { output }, checkCancelled = { if (cancelled) throw CancellationException() }, readBack = {
                object : java.io.ByteArrayInputStream(output.toByteArray()) {
                    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                        val count = super.read(buffer, offset, length)
                        cancelled = true
                        return count
                    }
                    override fun close() { closed = true }
                }
            }) { open -> open().use { it.write(ByteArray(40_000) { 3 }) } }
        }
        assertTrue(closed)
        assertEquals(40_000, output.size())
    }

    @Test
    fun `cleanup error after verified copy remains a verified destination outcome`() {
        val cache = Files.createTempDirectory("stage-cleanup-test-").toFile()
        val output = ByteArrayOutputStream()
        try {
            val expected = byteArrayOf(1, 2, 3)
            val failure = assertThrows(ExportStageCleanupException::class.java) {
                StagedFileExport.write(cache, { output }, readBack = {
                    // Simulate a private-stage cleanup obstruction AFTER completed copy;
                    // the destination is unaffected and can still be verified.
                    val stage = cache.listFiles()!!.single()
                    assertTrue(stage.delete())
                    assertTrue(stage.mkdir())
                    File(stage, "obstruction").writeText("synthetic")
                    output.toByteArray().inputStream()
                }) { open -> open().use { it.write(expected) } }
            }
            assertTrue(failure.destinationVerified)
            assertArrayEquals(expected, output.toByteArray())
        } finally { cache.deleteRecursively() }
    }

    @Test
    fun `provider write failure closes stream and removes app stage`() = withCache { cache ->
        var closed = false
        val destination = object : OutputStream() {
            override fun write(value: Int) = throw IOException("synthetic write failure")
            override fun close() { closed = true }
        }
        assertThrows(IOException::class.java) {
            StagedFileExport.write(cache, { destination }) { open ->
                open().use { it.write(byteArrayOf(1, 2, 3)) }
            }
        }
        assertTrue(closed)
    }
}
