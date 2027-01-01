package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation

/** The recorded text only; no OCR, image transformation or identity decision is made here. */
internal data class ReviewObservedOcr(val rawText: String, val normalizedText: String?) {
    override fun toString() = "ReviewObservedOcr(text=<redacted>)"
}

/** Counts for the existing selected record, never a new recognition result. */
internal data class ReviewOcrAgreement(
    val total: Int,
    val complete: Int,
    val distinctComplete: Int,
    val selectedModelText: String?,
    val supportingSelected: Int?,
    val differingComplete: Int?,
    val withoutStoredText: Int,
    val incompleteOrAmbiguous: Int,
    val hasManualValue: Boolean,
) {
    val conflictingCompleteReads: Boolean get() = distinctComplete > 1 || (differingComplete ?: 0) > 0
    override fun toString() =
        "ReviewOcrAgreement(total=$total, complete=$complete, distinctComplete=$distinctComplete, " +
            "supportingSelected=$supportingSelected, differingComplete=$differingComplete, " +
            "withoutStoredText=$withoutStoredText, incompleteOrAmbiguous=$incompleteOrAmbiguous, hasManualValue=$hasManualValue)"
}

/**
 * Count exact stored complete normalized strings from this record only.
 * Do not substitute raw text, derive a new string, normalize competing stored
 * values together, vote for a winner, or compare the observations to a manual
 * correction as if that correction were a model read. The parser is just a
 * defensive syntax check on persisted normalized values (including old rows);
 * its output is never used as a replacement for the stored text.
 */
internal fun summarizeReviewOcrAgreement(
    selectedModelText: String?, manualText: String?, observations: Sequence<ReviewObservedOcr>,
): ReviewOcrAgreement {
    val parser = ConfigurablePlateParser()
    val completeCache = mutableMapOf<String, Boolean>()
    fun isComplete(text: String?): Boolean = !text.isNullOrBlank() && completeCache.getOrPut(text) {
        parser.parse(OcrResult(text, null, confidence = 0f)).validation == PlateValidation.VALID
    }

    val proposal = selectedModelText?.takeIf(::isComplete)
    val counts = mutableMapOf<String, Int>()
    var total = 0
    var complete = 0
    var withoutStoredText = 0
    var incomplete = 0
    for (observation in observations) {
        total++
        val raw = observation.rawText
        val normalized = observation.normalizedText
        when {
            // Blank text may result from ambiguity rejection as well as an unreadable crop.
            // The stored row does not say which; count its absence, not an inferred cause.
            raw.isBlank() && normalized.isNullOrBlank() -> withoutStoredText++
            raw.isBlank() || !isComplete(normalized) -> incomplete++
            else -> {
                val exact = requireNotNull(normalized)
                counts[exact] = (counts[exact] ?: 0) + 1
                complete++
            }
        }
    }
    val support = proposal?.let { counts[it] ?: 0 }
    return ReviewOcrAgreement(total, complete, counts.size, proposal, support, support?.let { complete - it },
        withoutStoredText, incomplete, !manualText.isNullOrBlank())
}
