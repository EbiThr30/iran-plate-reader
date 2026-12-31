package com.example.iranplatereader.app.ui.batch

/** Presentation-only bidi isolation for mixed Persian and ISO date/duration text.
 * Raw values, filtering, storage and exported timestamps must stay untouched. */
internal fun isolateReviewTimeForRtl(value: String): String =
    if (value == "نامعلوم") value else "\u2066$value\u2069"

/** Keep the two digits, Persian letter, three digits and region in visual order.
 * Never write these display marks to the editable value, database or export. */
internal fun reviewPlateLabel(value: String?): String {
    if (value.isNullOrBlank()) return "پلاک خوانده نشده"
    if (value.length != 8 || value[2] !in '\u0600'..'\u06ff' || !value[2].isLetter() ||
        value.indices.any { it != 2 && !value[it].isDigit() }) return value
    return "\u2066${value.take(2)}\u200E${value[2]}\u200E${value.substring(3, 6)}\u200E ${value.takeLast(2)}\u2069"
}
