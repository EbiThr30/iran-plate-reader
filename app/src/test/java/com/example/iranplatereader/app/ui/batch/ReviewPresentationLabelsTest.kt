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
                assertEquals(ReviewPlateParts(digits.take(2), letter, digits.substring(2, 5), digits.takeLast(2)),
                    reviewPlateParts(raw))
                val label = reviewPlateLabel(raw)
                assertEquals(raw, label.filter { it.isLetterOrDigit() })
                assertEquals(normalizePlateSearch(raw), normalizePlateSearch(label))
                assertTrue(label.endsWith(" " + digits.takeLast(2) + "\u2069"))
            }
        }
        for (invalid in listOf(null, "12345678", "12ب34", "12[D]34567", "12ب345?7")) {
            assertNull(reviewPlateParts(invalid))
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

    @Test fun missingResultBlankAndRawOnlyAreDistinctWithoutInventingAPlate() {
        assertEquals("نتیجهٔ تشخیص متصل نیست", reviewCardPlateLabel(null, false, null))
        assertEquals("متن قابل اتکا ثبت نشده", reviewCardPlateLabel(null, true, ""))
        assertEquals("فقط خوانش پیشنهادی ثبت شده", reviewCardPlateLabel(null, true, "12[taxi]34567"))
        assertEquals("\u2066MANUAL\u2069", reviewCardPlateLabel("MANUAL", false, null))
        val raw = "12ب34567"
        assertEquals(reviewPlateLabel(raw), reviewCardPlateLabel(raw, true, raw))
    }

    @Test fun originAndObservationLabelsKeepUnconfirmedRawAndManualValuesSeparate() {
        val raw = "12[D]34567"
        assertEquals("متن خام تأییدنشده: \u2066$raw\u2069", reviewObservationReadingLabel(raw, null))
        assertEquals("متن قابل اتکا ثبت نشده؛ علت مشخص نیست.", reviewObservationReadingLabel("", null))
        assertTrue(reviewObservationReadingLabel("", "12ب34567").contains("نیازمند بازبینی"))
        assertEquals("متن خام ثبت‌شده: " + reviewPlateLabel("12ب34567"), reviewObservationReadingLabel("12ب34567", "12ب34567"))
        assertEquals("مقدار دستی یا بازبینی‌شده", reviewPlateOriginLabel("MANUAL", raw, raw, raw, "needs_review"))
        assertEquals("مقدار دستی یا بازبینی‌شده", reviewPlateOriginLabel(raw, raw, raw, raw, "human_confirmed"))
        assertEquals("مقدار دستی یا بازبینی‌شده", reviewPlateOriginLabel(raw, raw, raw, raw, "rejected"))
        assertEquals("مقدار پیشنهادی مدل (تأیید نشده)", reviewPlateOriginLabel(null, raw, raw, raw, "needs_review"))
        assertEquals("مقدار مدل با تأیید دستی", reviewPlateOriginLabel(null, raw, raw, raw, "human_confirmed"))
        assertEquals("مقدار پیشنهادی مدل (رد شده)", reviewPlateOriginLabel(null, raw, raw, raw, "rejected"))
        assertNull(reviewPlateOriginLabel(null, null, null, null, "needs_review"))
        assertEquals("مقدار ثبت‌شده (منشأ خوانش نامعلوم)", reviewPlateOriginLabel(null, raw, null, null, "needs_review"))
        assertEquals("مقدار ثبت‌شده (منشأ خوانش نامعلوم)", reviewPlateOriginLabel(null, raw, raw, "", "human_confirmed"))
    }

}
