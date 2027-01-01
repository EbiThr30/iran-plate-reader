package com.example.iranplatereader.app.media

/** The durable decoder slot and URI grants are app-wide, not ViewModel-local.
 * Never let another Activity instance replace, resume or clear the active
 * selection/checkpoint while an owner still uses it. No ViewModel is retained. */
internal object VideoImportOwnership {
    private var owner: Any? = null

    @Synchronized
    fun tryAcquire(token: Any): Boolean {
        if (owner != null && owner !== token) return false
        owner = token
        return true
    }

    @Synchronized
    fun owns(token: Any): Boolean = owner === token

    @Synchronized
    fun release(token: Any) {
        if (owner === token) owner = null
    }
}
