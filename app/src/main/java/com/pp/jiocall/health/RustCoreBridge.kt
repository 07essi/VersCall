package com.pp.jiocall.health

import android.util.Log

/**
 * JNI bridge to VersCall's native Rust core (`libverscall_core.so`).
 * Accelerates TCP router/SIP probes, SIP error classification, E-model MOS scoring,
 * exponential-backoff jitter planning, and JioFiber virtual MAC/UUID derivation.
 */
object RustCoreBridge {
    private const val TAG = "RustCoreBridge"

    @Volatile
    var loaded: Boolean = false
        private set

    init {
        loaded = runCatching {
            System.loadLibrary("verscall_core")
            true
        }.onFailure {
            Log.w(TAG, "libverscall_core.so not available on this ABI; falling back to Kotlin: ${it.message}")
        }.getOrDefault(false)
    }

    fun engineVersion(): String =
        if (loaded) runCatching { nativeVersion() }.getOrDefault("kotlin-fallback") else "kotlin-fallback"

    fun tcpProbeMs(host: String, port: Int, timeoutMs: Int = 1_800): Long? {
        if (!loaded) return null
        return runCatching {
            val ms = nativeTcpProbeMs(host, port, timeoutMs)
            if (ms > 0L) ms else null
        }.getOrNull()
    }

    fun calculateMos(packets: Long, lost: Long, jitterMs: Double, rttMs: Double): Double? {
        if (!loaded) return null
        return runCatching { nativeCalculateMos(packets, lost, jitterMs, rttMs) }.getOrNull()
    }

    fun backoffMs(attempt: Int, baseMs: Long, maxMs: Long, code: Int): Long? {
        if (!loaded) return null
        return runCatching { nativeBackoffMs(attempt, baseMs, maxMs, code) }.getOrNull()
    }

    fun classifyErrorJson(code: Int, detail: String, isJio: Boolean): String? {
        if (!loaded) return null
        return runCatching { nativeClassifyError(code, detail, if (isJio) 1 else 0) }.getOrNull()
    }

    fun jioIdentityJson(hostname: String): String? {
        if (!loaded) return null
        return runCatching { nativeJioIdentity(hostname) }.getOrNull()
    }

    private external fun nativeVersion(): String
    private external fun nativeTcpProbeMs(host: String, port: Int, timeoutMs: Int): Long
    private external fun nativeCalculateMos(packets: Long, lost: Long, jitterMs: Double, rttMs: Double): Double
    private external fun nativeBackoffMs(attempt: Int, baseMs: Long, maxMs: Long, code: Int): Long
    private external fun nativeClassifyError(code: Int, detail: String, isJio: Int): String
    private external fun nativeJioIdentity(hostname: String): String
}
