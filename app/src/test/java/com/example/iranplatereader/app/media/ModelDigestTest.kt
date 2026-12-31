package com.example.iranplatereader.app.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class ModelDigestTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun onlyMatchingBoundedLocalFileIsAccepted() {
        val path = folder.newFile()
        val abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertFalse(verifyModelDigest(path, abcSha))
        path.writeText("abc")
        assertTrue(verifyModelDigest(path, abcSha))
        path.writeText("abd")
        assertFalse(verifyModelDigest(path, abcSha))
        java.io.RandomAccessFile(path, "rw").use { it.setLength(16_000_001) }
        assertFalse(verifyModelDigest(path, abcSha))
        assertTrue(path.delete())
        assertFalse(verifyModelDigest(path, abcSha))
    }

    @Test fun stagingChecksBytesBeforeAnyActiveModelCouldBeReplaced() {
        val active = folder.newFile()
        val temp = folder.newFile()
        val original = "previous".toByteArray()
        active.writeBytes(original)
        val abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertThrows(IllegalArgumentException::class.java) {
            "wrong".byteInputStream().use { writePinnedModel(it, temp, abcSha) }
        }
        assertArrayEquals(original, active.readBytes())
        "abc".byteInputStream().use { writePinnedModel(it, temp, abcSha) }
        assertArrayEquals("abc".toByteArray(), temp.readBytes())
    }

}
