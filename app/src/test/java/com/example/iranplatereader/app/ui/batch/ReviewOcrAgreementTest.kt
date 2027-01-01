package com.example.iranplatereader.app.ui.batch

import org.junit.Assert.*
import org.junit.Test

class ReviewOcrAgreementTest {
    private val plate = "12ب34567"
    private val other = "12ب34568"
    private fun read(text: String) = ReviewObservedOcr(text, text)
    private fun summarize(selected: String? = plate, manual: String? = null, vararg rows: ReviewObservedOcr) =
        summarizeReviewOcrAgreement(selected, manual, rows.asSequence())

    @Test fun repeatedExactCompleteReadsSupportOnlyTheAlreadySelectedModelText() {
        val summary = summarize(rows = arrayOf(read(plate), read(plate), read(plate), ReviewObservedOcr("", null)))
        assertEquals(4, summary.total)
        assertEquals(3, summary.complete)
        assertEquals(1, summary.distinctComplete)
        assertEquals(plate, summary.selectedModelText)
        assertEquals(3, summary.supportingSelected)
        assertEquals(0, summary.differingComplete)
        assertEquals(1, summary.withoutStoredText)
        assertEquals(0, summary.incompleteOrAmbiguous)
        assertFalse(summary.conflictingCompleteReads)
    }

    @Test fun tiedAndLeadingCompetingReadsRemainUncertainWithoutChoosingAReplacement() {
        for (reads in listOf(arrayOf(read(plate), read(other)), arrayOf(read(plate), read(other), read(other)))) {
            val summary = summarize(rows = reads)
            assertEquals(plate, summary.selectedModelText)
            assertEquals(1, summary.supportingSelected)
            assertEquals(reads.size - 1, summary.differingComplete)
            assertEquals(2, summary.distinctComplete)
            assertTrue(summary.conflictingCompleteReads)
        }
        // Exact stored text is counted; even different digit-script spellings
        // are not collapsed by a second, hidden normalization pass.
        val script = "۱۲ب۳۴۵۶۷"
        val differentScript = summarize(rows = arrayOf(read(plate), read(script)))
        assertEquals(1, differentScript.supportingSelected)
        assertEquals(1, differentScript.differingComplete)
        assertTrue(differentScript.conflictingCompleteReads)
    }

    @Test fun noSelectedCompleteTextDoesNotInventOneFromEvenUnanimousObservations() {
        val summary = summarize(null, null, read(plate), read(plate))
        assertEquals(2, summary.complete)
        assertEquals(1, summary.distinctComplete)
        assertNull(summary.selectedModelText)
        assertNull(summary.supportingSelected)
        assertNull(summary.differingComplete)
        val missing = summarize(rows = arrayOf(read(other)))
        assertEquals(0, missing.supportingSelected)
        assertEquals(1, missing.differingComplete)
        assertTrue(missing.conflictingCompleteReads)
    }

    @Test fun rawOnlyAndSpecialOrPartialNormalizedTextAreNeverCompleteSupport() {
        val summary = summarize(rows = arrayOf(
            read(plate),
            ReviewObservedOcr("", null),
            ReviewObservedOcr("   ", " "),
            ReviewObservedOcr(plate, null), // exact-looking raw-only value is not a validated read
            ReviewObservedOcr("12[taxi]34567", null),
            ReviewObservedOcr("12[D]34567", "12[D]34567"),
            ReviewObservedOcr("1234", "1234"),
            ReviewObservedOcr("", plate), // inconsistent legacy row
        ))
        assertEquals(8, summary.total)
        assertEquals(1, summary.complete)
        assertEquals(1, summary.supportingSelected)
        assertEquals(2, summary.withoutStoredText)
        assertEquals(5, summary.incompleteOrAmbiguous)
        assertFalse(summary.conflictingCompleteReads)
    }

    @Test fun manualValueNeverBecomesModelConsensusOrOverwritesProposal() {
        val summary = summarize(plate, other, read(plate), read(plate), read(other))
        assertTrue(summary.hasManualValue)
        assertEquals(plate, summary.selectedModelText)
        assertEquals(2, summary.supportingSelected)
        assertEquals(1, summary.differingComplete)
        val manualOnly = summarize(null, other, read(other), read(other))
        assertTrue(manualOnly.hasManualValue)
        assertNull(manualOnly.selectedModelText)
        assertNull(manualOnly.supportingSelected)
    }
}
