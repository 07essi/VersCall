package com.pp.jiocall.health

import android.util.Log
import com.pp.jiocall.data.ContactItem

/**
 * JNI bridge to VersCall's native Rust core (`libverscall_core.so`, v0.2.0).
 *
 * Powers all hot-path non-UI logic:
 * - O(1) contact lookup & T9/digit smart dial index (zero `libphonenumber` on keystrokes)
 * - Fast phone cleaning, bucket hashing, matching, and live as-you-type formatting
 * - Zero-regex Linksys/Cisco dial plan engine
 * - TCP router/SIP latency probes
 * - SIP error classification & exponential backoff with deterministic jitter
 * - ITU-T E-model MOS scoring
 * - JioFiber virtual MAC / `+sip.instance` UUID derivation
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

    // --------------------------------------------------------- Diagnostics & Jio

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

    // --------------------------------------------------------- Phone Engine

    fun cleanDialInput(raw: String): String? {
        if (!loaded) return null
        return runCatching { nativeCleanDialInput(raw) }.getOrNull()
    }

    fun lookupBucket(raw: String): String? {
        if (!loaded) return null
        return runCatching { nativeLookupBucket(raw) }.getOrNull()
    }

    fun formatDisplay(raw: String, region: String): String? {
        if (!loaded) return null
        return runCatching { nativeFormatDisplay(raw, region) }.getOrNull()
    }

    fun formatAsYouType(raw: String, region: String): String? {
        if (!loaded) return null
        return runCatching { nativeFormatAsYouType(raw, region) }.getOrNull()
    }

    fun searchDigitVariants(query: String, region: String): List<String>? {
        if (!loaded) return null
        return runCatching {
            val joined = nativeSearchDigitVariants(query, region)
            if (joined.isEmpty()) emptyList() else joined.split('\n')
        }.getOrNull()
    }

    fun matchNumbers(numA: String, numB: String, region: String): Boolean? {
        if (!loaded) return null
        return runCatching { nativeMatchNumbers(numA, numB, region) }.getOrNull()
    }

    // --------------------------------------------------------- Contact Index

    /** Encodes contacts using byte-length-prefixed UTF-8 so emoji/quotes/newlines are lossless. */
    fun indexContacts(contacts: List<ContactItem>): Int? {
        if (!loaded) return null
        return runCatching {
            val sb = StringBuilder(contacts.size * 36)
            for (c in contacts) {
                val nameBytes = c.name.toByteArray(Charsets.UTF_8)
                val numBytes = c.number.toByteArray(Charsets.UTF_8)
                sb.append(nameBytes.size).append(':').append(c.name)
                sb.append(numBytes.size).append(':').append(c.number)
            }
            nativeIndexContacts(sb.toString())
        }.getOrNull()
    }

    fun resolveContactIndex(number: String): Int? {
        if (!loaded) return null
        return runCatching { nativeResolveContactIndex(number) }.getOrNull()
    }

    fun searchDialIndices(query: String, limit: Int): IntArray? {
        if (!loaded) return null
        return runCatching { nativeSearchDialIndices(query, limit) }.getOrNull()
    }

    fun searchContactIndices(query: String): IntArray? {
        if (!loaded) return null
        return runCatching { nativeSearchContactIndices(query) }.getOrNull()
    }

    // --------------------------------------------------------- Dial Plan

    /** Returns pair(true, resultOrNull) when Rust evaluated the plan, or null to fall back. */
    fun formatDialPlan(number: String, prefix: String, plan: String): Pair<Boolean, String?>? {
        if (!loaded) return null
        return runCatching { true to nativeFormatDialPlan(number, prefix, plan) }.getOrNull()
    }

    private external fun nativeVersion(): String
    private external fun nativeTcpProbeMs(host: String, port: Int, timeoutMs: Int): Long
    private external fun nativeCalculateMos(packets: Long, lost: Long, jitterMs: Double, rttMs: Double): Double
    private external fun nativeBackoffMs(attempt: Int, baseMs: Long, maxMs: Long, code: Int): Long
    private external fun nativeClassifyError(code: Int, detail: String, isJio: Int): String
    private external fun nativeJioIdentity(hostname: String): String

    private external fun nativeCleanDialInput(raw: String): String
    private external fun nativeLookupBucket(raw: String): String
    private external fun nativeFormatDisplay(raw: String, region: String): String
    private external fun nativeFormatAsYouType(raw: String, region: String): String
    private external fun nativeSearchDigitVariants(query: String, region: String): String
    private external fun nativeMatchNumbers(numA: String, numB: String, region: String): Boolean

    private external fun nativeIndexContacts(payload: String): Int
    private external fun nativeResolveContactIndex(number: String): Int
    private external fun nativeSearchDialIndices(query: String, limit: Int): IntArray
    private external fun nativeSearchContactIndices(query: String): IntArray

    private external fun nativeFormatDialPlan(number: String, prefix: String, plan: String): String?
}
