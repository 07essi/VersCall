package com.pp.jiocall.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCallGuardAndDoctorTest {

    @Test
    fun videoGuardDetectsFreezeWithCooldownAndCap() {
        val guard = VideoCallGuard(freezeThresholdMs = 5_000L, cooldownMs = 10_000L, maxRecoveries = 2)
        assertFalse(guard.observeRemoteVideo(0L, true, true, false, 100L))
        assertFalse(guard.observeRemoteVideo(4_000L, true, true, false, 100L))
        assertTrue(guard.observeRemoteVideo(6_000L, true, true, false, 100L))
        // Respects cooldown
        assertFalse(guard.observeRemoteVideo(12_000L, true, true, false, 100L))
        // Fires second recovery after cooldown
        assertTrue(guard.observeRemoteVideo(17_000L, true, true, false, 100L))
        // Respects maxRecoveries cap
        assertFalse(guard.observeRemoteVideo(40_000L, true, true, false, 100L))
    }

    @Test
    fun errorDoctorSuggestsSmartAutoFixes() {
        val jio403 = ErrorDoctor.diagnoseSipError(403, "Forbidden", isJio = true)
        assertEquals(AutoFixAction.RENEW_JIO, jio403.autoFix)
        assertEquals(DiagnosticSeverity.ERROR, jio403.severity)

        val airtel488 = ErrorDoctor.diagnoseSipError(488, "Not Acceptable Here", isJio = false)
        assertEquals(AutoFixAction.PRIORITIZE_PCMA, airtel488.autoFix)

        val jio488 = ErrorDoctor.diagnoseSipError(488, "Not Acceptable Here", isJio = true)
        assertEquals(AutoFixAction.PRIORITIZE_AMR, jio488.autoFix)
    }
}
