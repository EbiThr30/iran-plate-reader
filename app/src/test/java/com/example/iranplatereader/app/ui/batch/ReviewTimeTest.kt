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

    @Test fun groupFiltersUseStoredSourceNameAndDateTogether() {
        val before = Instant.parse("2026-01-02T12:00:00Z").epochSecond
        val match = Instant.parse("2026-01-03T12:00:00Z").epochSecond
        val batches = listOf(
            BatchEntity("old", "گروه ۱", "v", before, 0),
            BatchEntity("video", "گروه ۱", "v", match, 0),
            BatchEntity("camera", "گروه ۱", "c", match, 0),
            BatchEntity("unknown", "گروه ۲", "u", match, 0),
        )
        val sources = mapOf("v" to "VIDEO_FILE", "c" to "LIVE_CAMERA")
        val range = parseReviewDateRange("2026-01-03", "2026-01-03")
        val zone = ZoneId.of("UTC")
        assertEquals(listOf("video"), filterReviewBatches(batches, sources, range, zone, "گروه 1", "VIDEO_FILE").map { it.id })
        assertEquals(listOf("unknown"), filterReviewBatches(batches, sources, range, zone, "", "UNKNOWN").map { it.id })
        assertTrue(filterReviewBatches(batches, sources, null, zone, "", null).isEmpty())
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
