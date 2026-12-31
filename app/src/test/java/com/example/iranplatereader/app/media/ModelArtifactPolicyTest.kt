package com.example.iranplatereader.app.media

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ModelArtifactPolicyTest {
    @Test fun exactLocalDigestIsPreferredAndInvalidLocalCannotMaskBundledCandidate() {
        assertEquals(LocalModelStatus.ABSENT, modelArtifactStatus(false, false, false))
        assertEquals(LocalModelStatus.LOCAL_INVALID, modelArtifactStatus(true, false, false))
        assertEquals(LocalModelStatus.BUNDLED_UNVERIFIED, modelArtifactStatus(false, false, true))
        assertEquals(LocalModelStatus.BUNDLED_UNVERIFIED, modelArtifactStatus(true, false, true))
        assertEquals(LocalModelStatus.LOCAL_HASH_MATCH, modelArtifactStatus(true, true, true))
        assertEquals(LocalModelStatus.LOCAL_HASH_MATCH, modelArtifactStatus(true, true, false))
    }

    @Test fun onlyRejectedOrUnreadableAssetAllowsTheNextPinnedAssetAttempt() {
        for (error in listOf(RejectedModelArtifactException("wrong digest"), ModelArtifactCopyException(IOException("unreadable")))) {
            val attempted = mutableListOf<String>()
            installBundledModelCandidates(listOf("canonical", "legacy")) { path ->
                attempted += path
                if (path == "canonical") throw error
            }
            assertEquals(listOf("canonical", "legacy"), attempted)
        }
        val attempted = mutableListOf<String>()
        installBundledModelCandidates(listOf("canonical", "legacy")) { attempted += it }
        assertEquals(listOf("canonical"), attempted)
    }

    @Test fun runtimeAndPublicationFailuresAreNotRetriedWithSamePinnedModel() {
        for (failure in listOf(IllegalStateException("native probe"), IOException("atomic publication"))) {
            val attempted = mutableListOf<String>()
            val result = runCatching { installBundledModelCandidates(listOf("canonical", "legacy")) { path ->
                attempted += path
                throw failure
            } }
            assertSame(failure, result.exceptionOrNull())
            assertEquals(listOf("canonical"), attempted)
        }
        assertThrows(IllegalArgumentException::class.java) { installBundledModelCandidates(emptyList()) { fail("no candidates") } }
    }

    @Test fun pickerCanRecoverFromAStaleOrInvalidFileAndManagerPresenceOverridesRememberedHint() {
        assertFalse(modelPickerPresence(LocalModelStatus.ABSENT, true))
        assertTrue(modelPickerPresence(LocalModelStatus.LOCAL_INVALID, false))
        assertTrue(modelPickerPresence(LocalModelStatus.RUNTIME_VERIFIED, false))
        assertTrue(modelPickerPresence(null, true))
        assertFalse(modelPickerPresence(null, false))
        assertTrue(modelPickerVerified(null, true))
        assertFalse(modelPickerVerified(null, false))
        assertTrue(modelPickerVerified(LocalModelStatus.RUNTIME_VERIFIED, false))
        assertFalse(modelPickerVerified(LocalModelStatus.LOCAL_HASH_MATCH, true))
        assertFalse(modelPickerVerified(LocalModelStatus.RUNTIME_FAILED, true))
        assertFalse(modelPickerVerified(LocalModelStatus.ABSENT, true))
        assertEquals("انتخاب مدل آفلاین", modelPickerActionLabel(false, false))
        assertEquals("جایگزینی مدل آفلاین", modelPickerActionLabel(true, false))
        assertEquals("جایگزینی فایل مدل نامعتبر", modelPickerActionLabel(true, true))
    }
}
