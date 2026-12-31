package com.example.iranplatereader.app.media

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewPresentationTest {
    @Test
    fun localPreviewDismissalDoesNotInterruptRunningStoppingOrPausedOperation() {
        assertEquals(setOf(DecodeStatus.IDLE, DecodeStatus.COMPLETE, DecodeStatus.ERROR),
            DecodeStatus.entries.filter(::canDismissPreview).toSet())
    }

    @Test
    fun terminalPreviewDoesNotAdvertiseResume() {
        assertEquals(setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR),
            DecodeStatus.entries.filterNot(::showPreviewResumeStatus).toSet())
    }
}
