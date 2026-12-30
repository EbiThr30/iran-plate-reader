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

    @Test fun reportStatesExplicitExportEligibilityEvenBeforeChoosingABatch() {
        val policy = "فقط رکوردهای انتخاب‌شده، تأییدشده و دارای شواهد قابل خروجی هستند."
        assertEquals(policy, reviewPageSupportingLabel(report = true, hasBatch = false))
        assertEquals(policy, reviewPageSupportingLabel(report = true, hasBatch = true))
        assertEquals(policy, reviewPageSupportingLabel(report = false, hasBatch = true))
        assertEquals("گروه‌های محلی و بازبینی دستی", reviewPageSupportingLabel(report = false, hasBatch = false))
    }
}
