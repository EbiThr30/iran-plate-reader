package com.example.iranplatereader.app.media

import java.io.ByteArrayInputStream
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SourceIdentityTest {
    @Test
    fun hashesAllBytesAndRejectsChangedContentOfTheSameLength() = runBlocking {
        val original = sourceFingerprint(ByteArrayInputStream("abc".toByteArray()))
        val changed = sourceFingerprint(ByteArrayInputStream("abd".toByteArray()))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", original)
        assertNotEquals(original, changed)
        assertThrows(IOException::class.java) { requireSameSource(original, changed) }
        Unit
    }

    @Test
    fun rejectsStreamsThatDoNotProgress() {
        val input = object : ByteArrayInputStream(byteArrayOf(1)) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = 0
        }
        assertThrows(IOException::class.java) { runBlocking { sourceFingerprint(input) } }
    }
}
