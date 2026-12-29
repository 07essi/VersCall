package com.pp.jiocall.health

/**
 * Watches live video call state to detect frozen remote video streams
 * and trigger clean, rate-limited recovery without dropping the call.
 * Pure Kotlin so it can be unit-tested on JVM.
 */
class VideoCallGuard(
    private val freezeThresholdMs: Long = 6_000L,
    private val cooldownMs: Long = 15_000L,
    private val maxRecoveries: Int = 3,
) {
    private var lastRxBytes: Long = -1L
    private var lastProgressAtMs: Long = 0L
    private var lastRecoveryAtMs: Long = 0L
    private var recoveries: Int = 0

    fun observeRemoteVideo(
        nowMs: Long,
        callActive: Boolean,
        videoReceiving: Boolean,
        onHold: Boolean,
        rxMetric: Long,
    ): Boolean {
        if (!callActive || !videoReceiving || onHold) {
            lastRxBytes = -1L
            lastProgressAtMs = nowMs
            return false
        }
        if (recoveries >= maxRecoveries) return false
        if (lastRxBytes < 0L || rxMetric != lastRxBytes) {
            lastRxBytes = rxMetric
            lastProgressAtMs = nowMs
            return false
        }
        if (nowMs - lastProgressAtMs < freezeThresholdMs) return false
        if (lastRecoveryAtMs > 0L && nowMs - lastRecoveryAtMs < cooldownMs) return false
        recoveries++
        lastRecoveryAtMs = nowMs
        lastProgressAtMs = nowMs
        return true
    }

    fun reset() {
        lastRxBytes = -1L
        lastProgressAtMs = 0L
        lastRecoveryAtMs = 0L
        recoveries = 0
    }

    companion object {
        fun qualityLabel(mos: Double?): String = when {
            mos == null -> "Checking…"
            mos >= 4.1 -> "HD Crystal"
            mos >= 3.6 -> "Good"
            mos >= 3.0 -> "Fair"
            else -> "Weak"
        }
    }
}
