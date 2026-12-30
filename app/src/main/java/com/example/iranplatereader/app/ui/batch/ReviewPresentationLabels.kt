package com.example.iranplatereader.app.ui.batch

/** Presentation-only bidi isolation for mixed Persian and ISO date/duration text.
 * Raw values, filtering, storage and exported timestamps must stay untouched. */
internal fun isolateReviewTimeForRtl(value: String): String =
    if (value == "نامعلوم") value else "\u2066$value\u2069"

internal fun reviewPageSupportingLabel(report: Boolean, hasBatch: Boolean): String =
    if (report || hasBatch) "فقط رکوردهای انتخاب‌شده، تأییدشده و دارای شواهد قابل خروجی هستند."
    else "گروه‌های محلی و بازبینی دستی"
