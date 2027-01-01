package com.example.iranplatereader.app.media

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoImportOwnershipTest {
    @Test
    fun competingOwnersCannotAcquireOrReleaseSameSlot() {
        val first = Any()
        val second = Any()
        try {
            assertTrue(VideoImportOwnership.tryAcquire(first))
            assertTrue(VideoImportOwnership.tryAcquire(first))
            assertFalse(VideoImportOwnership.tryAcquire(second))
            VideoImportOwnership.release(second)
            assertTrue(VideoImportOwnership.owns(first))
            VideoImportOwnership.release(first)
            assertTrue(VideoImportOwnership.tryAcquire(second))
            VideoImportOwnership.release(first) // late completion of prior owner
            assertTrue(VideoImportOwnership.owns(second))
        } finally {
            VideoImportOwnership.release(first)
            VideoImportOwnership.release(second)
        }
    }

    @Test
    fun simultaneousClaimsHaveExactlyOneWinner() {
        val tokens = List(8) { Any() }
        val executor = Executors.newFixedThreadPool(tokens.size)
        val ready = CountDownLatch(tokens.size)
        val start = CountDownLatch(1)
        try {
            val attempts = tokens.map { token ->
                executor.submit<Boolean> {
                    ready.countDown()
                    start.await()
                    VideoImportOwnership.tryAcquire(token)
                }
            }
            ready.await()
            start.countDown()
            assertEquals(1, attempts.count { it.get() })
            assertEquals(1, tokens.count { VideoImportOwnership.owns(it) })
        } finally {
            start.countDown()
            executor.shutdownNow()
            tokens.forEach { VideoImportOwnership.release(it) }
        }
    }
}
