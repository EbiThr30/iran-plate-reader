package com.example.iranplatereader.app.ui.batch

/** Presentation-only bidi isolation for mixed Persian and ISO date/duration text.
 * Raw values, filtering, storage and exported timestamps must stay untouched. */
internal fun isolateReviewTimeForRtl(value: String): String =
    if (value == "نامعلوم") value else "\u2066$value\u2069"
