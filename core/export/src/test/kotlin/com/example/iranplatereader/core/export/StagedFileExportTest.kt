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
