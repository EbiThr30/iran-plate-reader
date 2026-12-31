package com.example.iranplatereader.app.security

internal enum class AppLockRequest { ENABLE, UNLOCK, DISABLE }

/** Session access is never persisted. Only the user's opt-in bit is saved. */
internal data class AppLockState(
    val enabled: Boolean,
    val locked: Boolean = enabled,
    val deviceSecure: Boolean = false,
    val request: AppLockRequest? = null,
) {
    fun withDeviceSecurity(secure: Boolean): AppLockState =
        if (secure) copy(deviceSecure = true)
        else copy(deviceSecure = false, locked = enabled, request = null)

    fun begin(action: AppLockRequest): AppLockState {
        if (!deviceSecure || request != null) return this
        val allowed = when (action) {
            AppLockRequest.ENABLE -> !enabled
            AppLockRequest.UNLOCK -> enabled && locked
            AppLockRequest.DISABLE -> enabled && !locked
        }
        return if (allowed) copy(request = action) else this
    }

    /** Keep an in-progress system credential challenge across its own background transition. */
    fun background(): AppLockState = if (enabled) copy(locked = true) else this

    fun credentialResult(granted: Boolean, secureNow: Boolean): AppLockState {
        val current = withDeviceSecurity(secureNow)
        val pending = current.request ?: return current
        val settled = current.copy(request = null)
        if (!granted) return settled
        return when (pending) {
            AppLockRequest.ENABLE -> settled.copy(enabled = true, locked = false)
            AppLockRequest.UNLOCK -> settled.copy(locked = false)
            AppLockRequest.DISABLE -> settled.copy(enabled = false, locked = false)
        }
    }
}
