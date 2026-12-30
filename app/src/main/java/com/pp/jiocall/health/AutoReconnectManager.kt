package com.pp.jiocall.health

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import kotlin.math.min
import kotlin.random.Random

enum class FailureKind(val label: String, val autoRenewable: Boolean) {
    NONE("Healthy", false),
    AUTH_EXPIRED("Credentials expired", true),
    SERVER_5XX("Server / Router busy (5xx)", false),
    TIMEOUT("Connection timeout", false),
    NETWORK_LOST("Network lost", false),
    TLS_ERROR("TLS / Certificate error", false),
    DNS_ERROR("DNS lookup failed", false),
    MEDIA_ONE_WAY("One-way audio (no RX)", false),
    VIDEO_FROZEN("Video stream frozen", false),
    UNKNOWN("Registration error", false),
}

enum class ReconnectPhase {
    IDLE,
    CONNECTED,
    WAITING_RETRY,
    RECONNECTING,
    RENEWING_CREDS,
    PAUSED_IN_CALL,
    NEEDS_ATTENTION,
}

data class ReconnectSnapshot(
    val accountId: Long = 0L,
    val phase: ReconnectPhase = ReconnectPhase.IDLE,
    val attempt: Int = 0,
    val maxFastAttempts: Int = 8,
    val nextRetryAtMs: Long = 0L,
    val lastFailure: FailureKind = FailureKind.NONE,
    val lastMessage: String = "Ready",
    val lastCode: Int = 0,
    val totalRecoveries: Int = 0,
    val lastRecoveredAtMs: Long = 0L,
)

/**
 * Smart exponential-backoff auto-reconnect planner & state tracker.
 * Pure backoff logic is easy to unit test on JVM without Android deps.
 */
class AutoReconnectManager(
    private val baseDelayMs: Long = 2_000L,
    private val maxDelayMs: Long = 60_000L,
    private val jitterRatio: Double = 0.2,
    private val maxAutoAttemptsBeforeWarning: Int = 8,
    private val randomProvider: () -> Double = { Random.nextDouble() },
) {
    private val _state = MutableStateFlow(ReconnectSnapshot())
    val state: StateFlow<ReconnectSnapshot> = _state.asStateFlow()

    private val attemptsByAccount = mutableMapOf<Long, Int>()
    private val recoveryCountByAccount = mutableMapOf<Long, Int>()

    fun classifyFailure(code: Int, detail: String): FailureKind {
        RustCoreBridge.classifyErrorJson(code, detail, isJio = true)?.let { json ->
            val kind = runCatching { JSONObject(json).optString("kind") }.getOrNull()
            when (kind) {
                "AUTH_EXPIRED", "FORBIDDEN" -> return FailureKind.AUTH_EXPIRED
                "SERVER_5XX" -> return FailureKind.SERVER_5XX
                "TIMEOUT" -> return FailureKind.TIMEOUT
                "DNS_ERROR" -> return FailureKind.DNS_ERROR
                "TLS_ERROR" -> return FailureKind.TLS_ERROR
                "NETWORK_LOST" -> return FailureKind.NETWORK_LOST
                "MEDIA_ONE_WAY" -> return FailureKind.MEDIA_ONE_WAY
                "VIDEO_FROZEN" -> return FailureKind.VIDEO_FROZEN
            }
        }
        val d = detail.lowercase()
        return when {
            code in setOf(401, 403, 407) -> FailureKind.AUTH_EXPIRED
            code in 500..599 -> FailureKind.SERVER_5XX
            code == 408 || "timeout" in d || "timed out" in d -> FailureKind.TIMEOUT
            "dns" in d || "unknownhost" in d || "resolve" in d || "ejabberd" in d -> FailureKind.DNS_ERROR
            "tls" in d || "ssl" in d || "cert" in d || "handshake" in d -> FailureKind.TLS_ERROR
            "network" in d || "unreachable" in d || "enetunreach" in d || "no route" in d || "socket" in d ->
                FailureKind.NETWORK_LOST
            "no remote audio" in d || "rx=0" in d -> FailureKind.MEDIA_ONE_WAY
            "video" in d && ("freeze" in d || "stall" in d) -> FailureKind.VIDEO_FROZEN
            code == 0 && d.isBlank() -> FailureKind.NONE
            else -> FailureKind.UNKNOWN
        }
    }

    /** Computes capped exponential backoff with jitter (native Rust engine on Android). */
    fun computeBackoffMs(attempt: Int, failure: FailureKind = FailureKind.UNKNOWN): Long {
        val codeSentinel = when (failure) {
            FailureKind.SERVER_5XX -> 503
            FailureKind.TLS_ERROR -> -100
            FailureKind.DNS_ERROR -> -101
            else -> 0
        }
        RustCoreBridge.backoffMs(attempt, baseDelayMs, maxDelayMs, codeSentinel)?.let { return it }
        val safeAttempt = attempt.coerceAtLeast(1)
        val floor = when (failure) {
            FailureKind.SERVER_5XX -> baseDelayMs * 2
            FailureKind.TLS_ERROR -> baseDelayMs * 3
            FailureKind.DNS_ERROR -> baseDelayMs * 2
            else -> baseDelayMs
        }
        val exp = (safeAttempt - 1).coerceAtMost(6)
        val raw = min(maxDelayMs, floor * (1L shl exp))
        val spread = (raw * jitterRatio).toLong()
        if (spread <= 0L) return raw
        val offset = ((randomProvider().coerceIn(0.0, 1.0) * 2.0 - 1.0) * spread).toLong()
        return (raw + offset).coerceIn(1_000L, maxDelayMs)
    }

    @Synchronized
    fun onConnected(accountId: Long, nowMs: Long = System.currentTimeMillis()) {
        val hadFailure = (attemptsByAccount[accountId] ?: 0) > 0 ||
            (_state.value.phase == ReconnectPhase.RECONNECTING || _state.value.phase == ReconnectPhase.WAITING_RETRY || _state.value.phase == ReconnectPhase.RENEWING_CREDS)
        attemptsByAccount[accountId] = 0
        val recoveries = if (hadFailure) {
            (recoveryCountByAccount[accountId] ?: 0) + 1
        } else {
            recoveryCountByAccount[accountId] ?: 0
        }
        recoveryCountByAccount[accountId] = recoveries
        _state.value = ReconnectSnapshot(
            accountId = accountId,
            phase = ReconnectPhase.CONNECTED,
            attempt = 0,
            maxFastAttempts = maxAutoAttemptsBeforeWarning,
            nextRetryAtMs = 0L,
            lastFailure = FailureKind.NONE,
            lastMessage = if (hadFailure) "Auto-reconnected" else "Registered & healthy",
            lastCode = 200,
            totalRecoveries = recoveries,
            lastRecoveredAtMs = if (hadFailure) nowMs else _state.value.lastRecoveredAtMs,
        )
    }

    /**
     * Records a failure and returns the recommended delay before the next retry attempt.
     */
    @Synchronized
    fun onFailure(
        accountId: Long,
        code: Int,
        detail: String,
        callActive: Boolean,
        isJio: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        val kind = classifyFailure(code, detail)
        if (callActive) {
            _state.value = _state.value.copy(
                accountId = accountId,
                phase = ReconnectPhase.PAUSED_IN_CALL,
                lastFailure = kind,
                lastCode = code,
                lastMessage = "Paused during active call — will recover after hangup",
            )
            return -1L
        }
        val attempt = (attemptsByAccount[accountId] ?: 0) + 1
        attemptsByAccount[accountId] = attempt
        val delay = computeBackoffMs(attempt, kind)
        val needsUser = attempt >= maxAutoAttemptsBeforeWarning && kind == FailureKind.AUTH_EXPIRED && !isJio
        _state.value = ReconnectSnapshot(
            accountId = accountId,
            phase = when {
                needsUser -> ReconnectPhase.NEEDS_ATTENTION
                kind == FailureKind.AUTH_EXPIRED && isJio -> ReconnectPhase.RENEWING_CREDS
                else -> ReconnectPhase.WAITING_RETRY
            },
            attempt = attempt,
            maxFastAttempts = maxAutoAttemptsBeforeWarning,
            nextRetryAtMs = if (needsUser) 0L else nowMs + delay,
            lastFailure = kind,
            lastMessage = when {
                needsUser -> "Check SIP username/password ($code)"
                kind == FailureKind.AUTH_EXPIRED && isJio -> "Renewing Jio credentials…"
                else -> "${kind.label} • retry #$attempt in ${delay / 1000}s"
            },
            lastCode = code,
            totalRecoveries = recoveryCountByAccount[accountId] ?: 0,
            lastRecoveredAtMs = _state.value.lastRecoveredAtMs,
        )
        return if (needsUser) -1L else delay
    }

    @Synchronized
    fun onAttemptStarted(accountId: Long, renewing: Boolean = false) {
        _state.value = _state.value.copy(
            accountId = accountId,
            phase = if (renewing) ReconnectPhase.RENEWING_CREDS else ReconnectPhase.RECONNECTING,
            nextRetryAtMs = 0L,
            lastMessage = if (renewing) "Renewing Jio credentials…" else "Reconnecting…",
        )
    }

    @Synchronized
    fun onNetworkChanged(accountId: Long, summary: String) {
        attemptsByAccount[accountId] = 0
        _state.value = _state.value.copy(
            accountId = accountId,
            phase = ReconnectPhase.RECONNECTING,
            attempt = 0,
            nextRetryAtMs = 0L,
            lastMessage = "Network changed ($summary) — refreshing route…",
        )
    }

    @Synchronized
    fun reset(accountId: Long) {
        attemptsByAccount.remove(accountId)
        _state.value = ReconnectSnapshot(accountId = accountId)
    }
}
