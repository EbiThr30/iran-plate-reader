package com.example.iranplatereader.app.media

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelSnapshotTest {
    @get:Rule val tmp = TemporaryFolder()
    private val original = byteArrayOf(1, 2, 3)
    private val pin = MessageDigest.getInstance("SHA-256").digest(original)
        .joinToString("") { "%02x".format(it) }

    @Test fun replacementCannotChangeVerifiedBytesAndNextOpenRejectsIt() {
        val file = tmp.newFile()
        file.writeBytes(original)
        val bytes = modelSnapshot(file, pin)
        file.writeBytes(byteArrayOf(1, 2, 4))
        assertArrayEquals(original, bytes)
        assertThrows(IllegalArgumentException::class.java) { modelSnapshot(file, pin) }
    }

    @Test fun missingOrEmptyCannotOpen() {
        for (file in listOf(File(tmp.root, "missing"), tmp.newFile(), tmp.root)) {
            assertThrows(IllegalArgumentException::class.java) { modelSnapshot(file, pin) }
        }
    }

    @Test fun oversizedFileRejected() {
        val file = tmp.newFile()
        RandomAccessFile(file, "rw").use { it.setLength(MAX_MODEL_BYTES + 1L) }
        assertThrows(IllegalArgumentException::class.java) { modelSnapshot(file, pin) }
    }
}
