package com.example.iranplatereader.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockStateTest {
    @Test fun noDeviceCredentialDoesNotLockDefaultSessionOrAllowOptIn() {
        val state = AppLockState(enabled = false)
        assertFalse(state.background().locked)
        assertEquals(state, state.begin(AppLockRequest.ENABLE))
        assertEquals(state, state.credentialResult(granted = true, secureNow = false))
    }

    @Test fun optInRequiresTheCurrentSuccessfulDeviceChallenge() {
        val initial = AppLockState(enabled = false).withDeviceSecurity(true)
        assertFalse(initial.credentialResult(granted = true, secureNow = true).enabled)
        val challenge = initial.begin(AppLockRequest.ENABLE)
        assertEquals(AppLockRequest.ENABLE, challenge.request)
        assertEquals(challenge, challenge.begin(AppLockRequest.ENABLE))
        assertFalse(challenge.credentialResult(granted = false, secureNow = true).enabled)
        val enabled = challenge.credentialResult(granted = true, secureNow = true)
        assertTrue(enabled.enabled)
        assertFalse(enabled.locked)
        assertTrue(enabled.background().locked)
        assertTrue(AppLockState(enabled = enabled.enabled).locked)
    }

    @Test fun unlockChallengeSurvivesItsOwnBackgroundEventButNotCredentialRemoval() {
        val locked = AppLockState(enabled = true).withDeviceSecurity(true)
        val challenge = locked.begin(AppLockRequest.UNLOCK).background()
        assertTrue(challenge.credentialResult(granted = false, secureNow = true).locked)
        assertFalse(challenge.credentialResult(granted = true, secureNow = true).locked)
        val removed = challenge.credentialResult(granted = true, secureNow = false)
        assertTrue(removed.enabled)
        assertTrue(removed.locked)
        assertNull(removed.request)
        val newCredential = removed.withDeviceSecurity(true)
        assertTrue(newCredential.credentialResult(granted = true, secureNow = true).locked)
    }

    @Test fun disablingRequiresAnUnlockedSessionAndFreshAuthentication() {
        val locked = AppLockState(enabled = true).withDeviceSecurity(true)
        assertEquals(locked, locked.begin(AppLockRequest.DISABLE))
        val open = locked.begin(AppLockRequest.UNLOCK).credentialResult(granted = true, secureNow = true)
        val challenge = open.begin(AppLockRequest.DISABLE).background()
        assertTrue(challenge.credentialResult(granted = false, secureNow = true).enabled)
        assertTrue(challenge.credentialResult(granted = true, secureNow = false).locked)
        val disabled = challenge.credentialResult(granted = true, secureNow = true)
        assertFalse(disabled.enabled)
        assertFalse(disabled.locked)
    }
}
