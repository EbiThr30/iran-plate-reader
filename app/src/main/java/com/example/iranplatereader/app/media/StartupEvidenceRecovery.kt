package com.example.iranplatereader.app.media

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Only aggregate, non-identifying information may leave this startup operation. A null count
 * means recovery did not finish, not that there were no orphans. deferred also covers close failure. */
internal data class StartupEvidenceRecoveryResult(val removedImages: Int?, val deferred: Boolean)

/** A best-effort startup task must not crash the Activity if the local DB cannot be opened,
 * recovery fails, or releasing its caller-owned handle fails. Coroutine cancellation remains
 * cancellation, and fatal errors are deliberately not swallowed. A close is attempted whenever
 * opening returned a handle, including during cancellation; no extra cleanup/data deletion occurs. */
internal suspend fun <T : Any> runStartupEvidenceRecovery(
    open: () -> T,
    recover: suspend (T) -> Int,
    close: (T) -> Unit,
): StartupEvidenceRecoveryResult {
    var handle: T? = null
    var removed: Int? = null
    var deferred = false
    var cancellation: CancellationException? = null
    try {
        currentCoroutineContext().ensureActive()
        val opened = open()
        handle = opened
        currentCoroutineContext().ensureActive()
        removed = recover(opened)
    } catch (cancelled: CancellationException) {
        cancellation = cancelled
    } catch (_: Exception) {
        deferred = true
    } finally {
        handle?.let { opened ->
            try {
                close(opened)
            } catch (cancelled: CancellationException) {
                // A failed close cannot replace an earlier cancellation.
                if (cancellation == null) cancellation = cancelled
            } catch (_: Exception) {
                deferred = true
            }
        }
    }
    cancellation?.let { throw it }
    // Also honor a cancellation that arrived during a non-suspending open/close.
    currentCoroutineContext().ensureActive()
    return StartupEvidenceRecoveryResult(removedImages = removed, deferred = deferred)
}
