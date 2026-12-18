package com.example.iranplatereader.app.media

import java.io.IOException
import org.junit.Assert.assertThrows
import org.junit.Test

class DecodeProgressGuardTest {
    @Test
    fun timesOutOnlyAfterContinuousInactivity() {
        val guard = DecodeProgressGuard(30, 0)
        guard.check(29, false)
        guard.check(30, true)
        guard.check(59, false)
        assertThrows(IOException::class.java) { guard.check(60, false) }
    }
}
