package com.example.iranplatereader.app.media

import java.io.IOException

internal class DecodeProgressGuard(private val timeoutMs: Long, startMs: Long) {
    private var lastProgressMs = startMs

    fun check(nowMs: Long, progressed: Boolean) {
        if (progressed) lastProgressMs = nowMs
        else if (nowMs - lastProgressMs >= timeoutMs) throw IOException("Video decoder stalled")
    }
}
