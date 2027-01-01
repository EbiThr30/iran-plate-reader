package com.example.iranplatereader.app.ui.batch

import org.junit.Assert.*
import org.junit.Test

class BulkReviewConfirmationTest {
    @Test fun confirmationRequiresExactIdsAndExactSelectedFieldValues() {
        val consent = BulkReviewChange(setOf("a", "b"), true, "violation", true, "synthetic address")
        assertTrue(consent.authorizes(consent.copy(ids = setOf("b", "a"))))
        assertFalse(consent.authorizes(consent.copy(ids = setOf("a"))))
        assertFalse(consent.authorizes(consent.copy(ids = setOf("a", "c"))))
        assertFalse(consent.authorizes(consent.copy(changeViolation = false)))
        assertFalse(consent.authorizes(consent.copy(violationId = null)))
        assertFalse(consent.authorizes(consent.copy(changeAddress = false)))
        assertFalse(consent.authorizes(consent.copy(address = "other")))
    }

    @Test fun emptyOrNoChangeCanNeverBecomeAValidConfirmation() {
        val noChange = BulkReviewChange(setOf("a"), false, null, false, "")
        assertFalse(noChange.authorizes(noChange))
        val empty = noChange.copy(ids = emptySet(), changeAddress = true)
        assertFalse(empty.authorizes(empty))
    }
}
