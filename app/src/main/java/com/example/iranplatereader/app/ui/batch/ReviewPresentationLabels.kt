package com.example.iranplatereader.app.ui.batch

/** Presentation-only bidi isolation for mixed Persian and ISO date/duration text.
 * Raw values, filtering, storage and exported timestamps must stay untouched. */
internal fun isolateReviewTimeForRtl(value: String): String =
    if (value == "نامعلوم") value else "\u2066$value\u2069"

/** Logical order in storage, visual order from the left edge of an Iranian passenger plate. */
internal data class ReviewPlateParts(val prefix: String, val letter: Char, val serial: String, val region: String)

internal fun reviewPlateParts(value: String?): ReviewPlateParts? {
    if (value == null || value.length != 8 || value[2] !in '\u0600'..'\u06ff' || !value[2].isLetter() ||
        value.indices.any { it != 2 && !value[it].isDigit() }) return null
    return ReviewPlateParts(value.take(2), value[2], value.substring(3, 6), value.takeLast(2))
}

/** Keep the two digits, Persian letter, three digits and region in visual order.
 * Never write these display marks to the editable value, database or export. */
internal fun reviewPlateLabel(value: String?): String {
    if (value.isNullOrBlank()) return "پلاک خوانده نشده"
    val (prefix, letter, serial, region) = reviewPlateParts(value) ?: return value
    return "\u2066$prefix\u200E$letter\u200E$serial\u200E $region\u2069"
}

/** Keep an unvalidated OCR candidate visible without presenting it as the plate.
 * This text is presentation-only and must never become the editable or exported value. */
internal fun reviewUnconfirmedReadingLabel(plate: String?, raw: String?): String? {
    if (!plate.isNullOrBlank() || raw.isNullOrBlank()) return null
    return "خوانش پیشنهادی تأییدنشده: ${isolateReviewOcrForRtl(raw)}"
}

/** Keep even partial/mixed-script OCR isolated in the surrounding Persian sentence. */
internal fun isolateReviewOcrForRtl(raw: String): String {
    val display = reviewPlateLabel(raw)
    return if (display.startsWith("\u2066")) display else "\u2066$display\u2069"
}

/** A missing linked result is not evidence that the detector saw an unreadable plate.
 * Blank stored text can be absent, discarded ambiguous glyphs, or another cause;
 * the persisted row does not distinguish those cases. */
internal fun reviewCardPlateLabel(plate: String?, hasResult: Boolean, raw: String?): String = when {
    !plate.isNullOrBlank() -> isolateReviewOcrForRtl(plate)
    !hasResult -> "نتیجهٔ تشخیص متصل نیست"
    !raw.isNullOrBlank() -> "فقط خوانش پیشنهادی ثبت شده"
    else -> "متن قابل اتکا ثبت نشده"
}

/** Describe the record's source, never the correctness of its plate text. */
internal fun reviewPlateOriginLabel(
    manual: String?, storedPlate: String?, normalizedModel: String?, raw: String?, status: String,
): String? = when {
    !manual.isNullOrBlank() -> "مقدار دستی یا بازبینی‌شده"
    storedPlate.isNullOrBlank() -> null
    raw.isNullOrBlank() || storedPlate != normalizedModel -> "مقدار ثبت‌شده (منشأ خوانش نامعلوم)"
    status == "human_confirmed" -> "مقدار مدل با تأیید دستی"
    status == "rejected" -> "مقدار پیشنهادی مدل (رد شده)"
    else -> "مقدار پیشنهادی مدل (تأیید نشده)"
}

/** Present an existing observation, including inconsistent legacy rows, without
 * converting raw text into an accepted or normalized plate. */
internal fun reviewObservationReadingLabel(raw: String, normalized: String?): String = when {
    raw.isBlank() && normalized.isNullOrBlank() -> "متن قابل اتکا ثبت نشده؛ علت مشخص نیست."
    raw.isBlank() -> "متن خام ثبت نشده؛ مقدار نرمال‌شدهٔ قبلی (نیازمند بازبینی): ${isolateReviewOcrForRtl(requireNotNull(normalized))}"
    normalized.isNullOrBlank() -> "متن خام تأییدنشده: ${isolateReviewOcrForRtl(raw)}"
    else -> "متن خام ثبت‌شده: ${isolateReviewOcrForRtl(raw)}"
}
