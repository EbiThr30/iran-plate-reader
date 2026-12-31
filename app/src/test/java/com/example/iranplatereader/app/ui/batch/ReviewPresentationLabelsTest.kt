package com.example.iranplatereader.app.ui.batch

import org.junit.Assert.*
import org.junit.Test

class ReviewPresentationLabelsTest {
    @Test fun isoRegistrationAndRelativeTimeStayInOriginalOrderInsidePersianText() {
        for (raw in listOf("1970-01-01T00:00:01Z", "2026-01-03T03:29:00+03:30", "PT1.200S")) {
            val display = isolateReviewTimeForRtl(raw)
            assertEquals("\u2066$raw\u2069", display)
            assertEquals(raw, display.removePrefix("\u2066").removeSuffix("\u2069"))
        }
        assertEquals("نامعلوم", isolateReviewTimeForRtl("نامعلوم"))
    }

    @Test fun plateDisplayKeepsLogicalSlotsAndRegionSeparateInPersianText() {
        for (digits in listOf("1234567", "۱۲۳۴۵۶۷", "١٢٣٤٥٦٧")) {
            for (letter in "بپعقکلی") {
                val raw = digits.take(2) + letter + digits.drop(2)
                val label = reviewPlateLabel(raw)
                assertEquals(raw, label.filter { it.isLetterOrDigit() })
                assertEquals(normalizePlateSearch(raw), normalizePlateSearch(label))
                assertTrue(label.endsWith(" " + digits.takeLast(2) + "\u2069"))
            }
        }
        assertEquals("پلاک خوانده نشده", reviewPlateLabel(" "))
        assertEquals("TEST-CORRECTED", reviewPlateLabel("TEST-CORRECTED"))
    }

    @Test fun rawOnlyReadingIsExplicitlyUnconfirmedAndNeverSubstitutesForPlate() {
        for (raw in listOf("89133", "12[taxi]34567", "12[D]34567")) {
            assertEquals("خوانش پیشنهادی تأییدنشده: \u2066$raw\u2069", reviewUnconfirmedReadingLabel(null, raw))
            // Validated or manually corrected plate text takes precedence.
            assertNull(reviewUnconfirmedReadingLabel("12ب34567", raw))
            assertNull(reviewUnconfirmedReadingLabel("MANUAL-CORRECTION", raw))
        }
        assertNull(reviewUnconfirmedReadingLabel(null, null))
        assertNull(reviewUnconfirmedReadingLabel(null, "  "))
        val raw = "12ب34567"
        assertEquals("خوانش پیشنهادی تأییدنشده: " + reviewPlateLabel(raw), reviewUnconfirmedReadingLabel(null, raw))
    }
}
