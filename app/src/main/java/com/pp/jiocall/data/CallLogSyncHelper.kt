package com.pp.jiocall.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Mirrors VersCall VoIP calls into Android's native system CallLog database
 * (ported from jf-landline's JioCallLogHelper, permission-guarded).
 */
object CallLogSyncHelper {
    private const val TAG = "CallLogSyncHelper"

    fun normalizeNumber(number: String?): String {
        val clean = number?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        val digitsOnly = clean.filter { it.isDigit() }
        return if (clean.startsWith("0") && digitsOnly.length == 11) {
            digitsOnly.drop(1)
        } else {
            clean
        }
    }

    fun writeCall(
        context: Context,
        entry: CallLogEntry,
        label: String = "VersCall",
    ): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val normalized = normalizeNumber(entry.number)
        if (normalized.isBlank()) return false
        val type = when {
            entry.missed -> CallLog.Calls.MISSED_TYPE
            entry.outgoing -> CallLog.Calls.OUTGOING_TYPE
            else -> CallLog.Calls.INCOMING_TYPE
        }
        return runCatching {
            val values = ContentValues().apply {
                put(CallLog.Calls.NUMBER, normalized)
                put(CallLog.Calls.DATE, entry.startedAt)
                put(CallLog.Calls.DURATION, entry.durationSeconds.coerceAtLeast(0L))
                put(CallLog.Calls.TYPE, type)
                put(CallLog.Calls.NEW, if (entry.missed) 1 else 0)
                put(CallLog.Calls.CACHED_NAME, entry.name.ifBlank { label })
            }
            context.contentResolver.insert(CallLog.Calls.CONTENT_URI, values) != null
        }.onFailure {
            Log.w(TAG, "Failed writing system call log: ${it.message}")
        }.getOrDefault(false)
    }
}
