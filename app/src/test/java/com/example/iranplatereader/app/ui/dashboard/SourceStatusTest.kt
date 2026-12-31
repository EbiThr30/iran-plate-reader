package com.example.iranplatereader.app.ui.dashboard

import com.example.iranplatereader.app.media.DecodeStatus
import org.junit.Assert.*
import org.junit.Test

class SourceStatusTest {
    @Test fun cameraHardwarePermissionAndVideoStateAreNotRecordingClaims() {
        assertTrue(phoneSourceLabel(false, true, DecodeStatus.IDLE).contains("سخت‌افزار"))
        assertTrue(phoneSourceLabel(true, false, DecodeStatus.IDLE).contains("اجازه"))
        assertTrue(phoneSourceLabel(true, true, DecodeStatus.RUNNING).contains("متوقف"))
        assertTrue(phoneSourceLabel(true, true, DecodeStatus.PAUSED).contains("متوقف"))
        assertTrue(phoneSourceLabel(true, true, DecodeStatus.IDLE).contains("در حال ضبط نیست"))
    }

    @Test fun allVideoStatesHaveDistinctLabels() {
        assertEquals(DecodeStatus.entries.size, DecodeStatus.entries.map(::videoSourceLabel).toSet().size)
    }

    @Test fun gpsSystemStatusNeverClaimsEvidence() {
        listOf(true, false, null).forEach { assertTrue(gpsSystemLabel(it).contains("مکان ثبت نمی‌شود")) }
    }
}
