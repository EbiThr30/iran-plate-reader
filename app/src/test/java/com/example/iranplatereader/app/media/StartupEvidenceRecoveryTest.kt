package com.example.iranplatereader.app.media

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class StartupEvidenceRecoveryTest {
    private class Handle

    @Test fun failedOpenDoesNotCallRecoveryOrClose() = runBlocking {
        var recovered = false
        var closed = false
        val result = runStartupEvidenceRecovery<Handle>(
            open = { throw IllegalStateException("synthetic open failure") },
            recover = { recovered = true; 0 },
            close = { closed = true },
        )
        assertEquals(StartupEvidenceRecoveryResult(null, true), result)
        assertFalse(recovered)
        assertFalse(closed)
    }

    @Test fun failedRecoveryStillClosesTheOpenedHandle() = runBlocking {
        val handle = Handle()
        val closed = mutableListOf<Handle>()
        val result = runStartupEvidenceRecovery(
            open = { handle },
            recover = { assertSame(handle, it); throw IOException("synthetic read failure") },
            close = { closed += it },
        )
        assertEquals(StartupEvidenceRecoveryResult(null, true), result)
        assertEquals(listOf(handle), closed)
    }

    @Test fun failedCloseIsNonfatalAndPreservesCompletedAggregateCount() = runBlocking {
        var closed = 0
        val result = runStartupEvidenceRecovery(
            open = { Handle() }, recover = { 7 },
            close = { closed++; throw IllegalStateException("synthetic close failure") },
        )
        assertEquals(StartupEvidenceRecoveryResult(7, true), result)
        assertEquals(1, closed)
    }

    @Test fun successReportsCountAndClosesExactlyOnce() = runBlocking {
        val handle = Handle()
        val closed = mutableListOf<Handle>()
        val result = runStartupEvidenceRecovery(
            open = { handle }, recover = { assertSame(handle, it); 0 }, close = { closed += it },
        )
        assertEquals(StartupEvidenceRecoveryResult(0, false), result)
        assertEquals(listOf(handle), closed)
    }

    @Test fun recoveryCancellationIsNotMaskedByFailedClose() = runBlocking {
        val cancelled = CancellationException("synthetic cancellation")
        var closed = false
        val failure = runCatching {
            runStartupEvidenceRecovery(
                open = { Handle() }, recover = { throw cancelled },
                close = { closed = true; throw IOException("synthetic close failure") },
            )
        }.exceptionOrNull()
        assertSame(cancelled, failure)
        assertTrue(closed)
    }

    @Test fun cancellationDuringActualSuspendedRecoveryStillCloses() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        var closed = false
        val task = launch {
            runStartupEvidenceRecovery(
                open = { Handle() }, recover = { entered.complete(Unit); awaitCancellation() },
                close = { closed = true },
            )
        }
        entered.await()
        task.cancelAndJoin()
        assertTrue(task.isCancelled)
        assertTrue(closed)
    }

    @Test fun openOrCloseCancellationRemainsCancellationAndNoHandleIsInvented() = runBlocking {
        val openCancel = CancellationException("synthetic open cancellation")
        var closed = false
        assertSame(openCancel, runCatching {
            runStartupEvidenceRecovery<Handle>(open = { throw openCancel }, recover = { 0 }, close = { closed = true })
        }.exceptionOrNull())
        assertFalse(closed)
        val closeCancel = CancellationException("synthetic close cancellation")
        assertSame(closeCancel, runCatching {
            runStartupEvidenceRecovery(open = { Handle() }, recover = { 1 }, close = { throw closeCancel })
        }.exceptionOrNull())
    }

    @Test fun fatalErrorIsNotReportedAsAnOrdinaryRecoveryFailure() = runBlocking {
        val fatal = AssertionError("synthetic fatal error")
        var closed = false
        val result = runCatching {
            runStartupEvidenceRecovery(open = { Handle() }, recover = { throw fatal }, close = { closed = true })
        }
        assertSame(fatal, result.exceptionOrNull())
        assertTrue(closed)
    }
}
