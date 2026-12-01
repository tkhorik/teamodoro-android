package com.teamodoro.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAccessTest {
    @Test fun freshInstallCanAskEvenWithoutRationale() {
        val access = NotificationAccess.resolve(granted = false, showRationale = false, hadDecision = null)
        assertEquals(NotificationAccess.FirstRequest, access)
        assertFalse(access.showBlocked(isTracking = false))
        assertTrue(access.showBlocked(isTracking = true))
    }

    @Test fun denialOffersRetryWhileAndroidCanPrompt() {
        val access = NotificationAccess.resolve(granted = false, showRationale = true, hadDecision = true)
        assertEquals(NotificationAccess.Retry, access)
        assertTrue(access.showBlocked(isTracking = false))
    }

    @Test fun fixedDenialOffersSettingsEvenAfterRelaunch() {
        val access = NotificationAccess.resolve(granted = false, showRationale = false, hadDecision = true)
        assertEquals(NotificationAccess.SettingsOnly, access)
        assertTrue(access.showBlocked(isTracking = true))
    }

    @Test fun dismissedFirstPromptKeepsBothRoutesReachable() {
        val access = NotificationAccess.resolve(granted = false, showRationale = false, hadDecision = false)
        assertEquals(NotificationAccess.RetryOrSettings, access)
        assertTrue(access.showBlocked(isTracking = false))
    }

    @Test fun grantOverridesPastDenialWithoutImplyingTracking() {
        val access = NotificationAccess.resolve(granted = true, showRationale = false, hadDecision = true)
        assertEquals(NotificationAccess.Allowed, access)
        assertFalse(access.showBlocked(isTracking = false))
    }

    @Test fun olderAndroidBypassesRuntimePermission() {
        val access = NotificationAccess.resolve(granted = null, showRationale = false, hadDecision = null)
        assertEquals(NotificationAccess.Allowed, access)
        assertFalse(access.showBlocked(isTracking = true))
    }

    @Test fun existingRationaleAllowsRetryWithoutLocalHistory() {
        val access = NotificationAccess.resolve(granted = false, showRationale = true, hadDecision = null)
        assertEquals(NotificationAccess.Retry, access)
        assertTrue(access.showBlocked(isTracking = false))
    }
}
