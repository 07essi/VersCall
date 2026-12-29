package com.pp.jiocall.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReconnectManagerTest {

    @Test
    fun classifiesSipAndNetworkErrors() {
        val mgr = AutoReconnectManager(randomProvider = { 0.5 })
        assertEquals(FailureKind.AUTH_EXPIRED, mgr.classifyFailure(403, "Forbidden"))
        assertEquals(FailureKind.AUTH_EXPIRED, mgr.classifyFailure(401, "Unauthorized"))
        assertEquals(FailureKind.SERVER_5XX, mgr.classifyFailure(502, "Bad Gateway"))
        assertEquals(FailureKind.TIMEOUT, mgr.classifyFailure(408, "Request Timeout"))
        assertEquals(FailureKind.TLS_ERROR, mgr.classifyFailure(0, "SSL handshake failed"))
        assertEquals(FailureKind.DNS_ERROR, mgr.classifyFailure(0, "UnknownHostException"))
        assertEquals(FailureKind.MEDIA_ONE_WAY, mgr.classifyFailure(0, "No remote audio rx=0"))
    }

    @Test
    fun exponentialBackoffGrowsAndCaps() {
        val mgr = AutoReconnectManager(baseDelayMs = 2_000L, maxDelayMs = 30_000L, jitterRatio = 0.0)
        assertEquals(2_000L, mgr.computeBackoffMs(1, FailureKind.UNKNOWN))
        assertEquals(4_000L, mgr.computeBackoffMs(2, FailureKind.UNKNOWN))
        assertEquals(8_000L, mgr.computeBackoffMs(3, FailureKind.UNKNOWN))
        assertEquals(30_000L, mgr.computeBackoffMs(10, FailureKind.UNKNOWN))
    }

    @Test
    fun pausesDuringActiveCallAndCountsRecoveries() {
        val mgr = AutoReconnectManager(randomProvider = { 0.5 })
        val paused = mgr.onFailure(1L, 502, "Bad Gateway", callActive = true, isJio = true)
        assertEquals(-1L, paused)
        assertEquals(ReconnectPhase.PAUSED_IN_CALL, mgr.state.value.phase)

        val delay = mgr.onFailure(1L, 403, "Forbidden", callActive = false, isJio = true)
        assertTrue(delay > 0L)
        assertEquals(ReconnectPhase.RENEWING_CREDS, mgr.state.value.phase)

        mgr.onConnected(1L)
        assertEquals(ReconnectPhase.CONNECTED, mgr.state.value.phase)
        assertEquals(1, mgr.state.value.totalRecoveries)
        assertEquals(0, mgr.state.value.attempt)
    }
}
