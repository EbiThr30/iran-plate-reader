package com.example.iranplatereader.app.media

import java.io.Closeable

/** Own at most one lazily rendered detail frame. The first-pass raster is borrowed;
 * retries share one high-resolution render with selected evidence, not a second capture. */
internal class FrameDetail<T : Any>(
    private val first: T,
    val scale: Float = 1f,
    private val render: (() -> T)? = null,
    private val release: (T) -> Unit,
) : Closeable {
    init {
        require(scale in 1f..2f)
        require(scale == 1f || render != null)
    }

    private var detail: T? = null
    private var closed = false

    private fun highResolution(): T {
        check(!closed)
        val source = render ?: return first
        return detail ?: source().also { detail = it }
    }

    // Close-up recovery zooms *out* to find a missing enclosure; no extra raster needed.
    fun forRetry(view: RetryView): T =
        if (view.target != null && view.scale > 1f && scale > 1f) highResolution()
        else first.also { check(!closed) }

    fun forEvidence(useDetail: Boolean): T =
        if (useDetail) highResolution() else first.also { check(!closed) }

    override fun close() {
        if (closed) return
        closed = true
        detail?.takeUnless { it === first }?.let(release)
        detail = null
    }
}
