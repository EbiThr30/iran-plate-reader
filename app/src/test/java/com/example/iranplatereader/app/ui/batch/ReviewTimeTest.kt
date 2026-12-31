package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.BatchEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ReviewTimeTest {
    @Test fun inclusiveDatesAndInvalidInput() {
        val range = requireNotNull(parseReviewDateRange("۲۰۲۶-۰۱-۰۳", "2026-01-05"))
        assertTrue(range.contains(LocalDate.parse("2026-01-03")))
        assertTrue(range.contains(LocalDate.parse("2026-01-05")))
        assertFalse(range.contains(LocalDate.parse("2026-01-06")))
        assertNull(parseReviewDateRange("2026-01-06", "2026-01-05"))
        assertNull(parseReviewDateRange("2026-02-31", ""))
        assertTrue(requireNotNull(parseReviewDateRange("", "")).contains(LocalDate.parse("2026-01-01")))
    }

    @Test fun registrationUsesDeviceZoneNotVideoPts() {
        val seconds = Instant.parse("2026-01-02T23:59:00Z").epochSecond
        val batch = BatchEntity("b", "fixture", "p", seconds, 0)
        assertEquals(LocalDate.parse("2026-01-02"), registrationDate(batch, ZoneId.of("UTC")))
        assertEquals(LocalDate.parse("2026-01-03"), registrationDate(batch, ZoneId.of("Asia/Tehran")))
        assertTrue(registrationLabel(batch, ZoneId.of("Asia/Tehran")).endsWith("+03:30"))
    }

    @Test fun timestampUsesSourceUnitsAndInvalidUnknown() {
        assertEquals("PT1.200S", sourceClockLabel(1200, 1, 1000))
        assertEquals("نامعلوم", sourceClockLabel(10, 1, 0))
    }
    @Test fun historySourceNeverInventsCameraOrVideo() {
        assertEquals("فایل ویدئو", batchSourceLabel("VIDEO_FILE"))
        assertEquals("دوربین", batchSourceLabel("LIVE_CAMERA"))
        assertEquals("نامعلوم یا تأییدنشده", batchSourceLabel(null))
        assertEquals("نامعلوم یا تأییدنشده", batchSourceLabel("unrecognized"))
    }
}
