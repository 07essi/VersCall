package com.pp.jiocall.ui

import androidx.compose.runtime.Immutable
import com.pp.jiocall.data.CallLogEntry
import com.pp.jiocall.data.ContactItem
import com.pp.jiocall.data.PhoneUtils
import com.pp.jiocall.data.SmartDial
import com.pp.jiocall.health.RustCoreBridge

/**
 * Lightweight precomputed dialer search hit with a guaranteed-unique LazyColumn key
 * and pre-formatted phone number so typing and scrolling do zero libphonenumber work.
 */
@Immutable
data class DialMatchItem(
    val key: String,
    val contact: ContactItem,
    val formattedNumber: String,
)

private class DialSearchEntry(
    val item: DialMatchItem,
    val digitsOnly: String,
    val startsWithPlus: Boolean,
    val wordT9s: List<String>,
)

/**
 * O(1) indexed contact lookup table built on [kotlinx.coroutines.Dispatchers.Default]
 * so scrolling Recents / Contacts, typing on the dialpad, or ringing CallScreen never
 * linearly scans all contacts or invokes libphonenumber repeatedly on the main thread.
 */
@Immutable
class ContactLookupIndex(
    val contacts: List<ContactItem>,
    syncToRust: Boolean = false,
) {
    private val buckets: Map<String, List<ContactItem>>
    private val suffix7Buckets: Map<String, List<ContactItem>>
    private val dialEntries: List<DialSearchEntry>
    val rustSynced: Boolean
    val precomputedMatchesLight: List<SmartDial.ContactMatch> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        SmartDial.search(contacts, "", isDark = false)
    }
    val precomputedMatchesDark: List<SmartDial.ContactMatch> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        SmartDial.search(contacts, "", isDark = true)
    }

    init {
        val grouped = HashMap<String, MutableList<ContactItem>>(contacts.size * 2)
        val suffix7 = HashMap<String, MutableList<ContactItem>>(contacts.size)
        val entries = ArrayList<DialSearchEntry>(contacts.size)
        val seenKeys = HashMap<String, Int>(contacts.size)
        for (c in contacts) {
            val bucket = PhoneUtils.lookupBucket(c.number)
            if (bucket.isNotEmpty()) {
                grouped.getOrPut(bucket) { ArrayList(2) }.add(c)
            }
            val digits = c.number.filter(Char::isDigit)
            if (digits.length >= 7) {
                suffix7.getOrPut(digits.takeLast(7)) { ArrayList(2) }.add(c)
            }
            val baseKey = "${c.id}_${c.number}_${c.name}"
            val occ = (seenKeys[baseKey] ?: 0) + 1
            seenKeys[baseKey] = occ
            val uniqueKey = if (occ == 1) baseKey else "${baseKey}#$occ"
            val formatted = if (c.number.isNotBlank()) {
                PhoneUtils.formatForDisplay(c.number).ifEmpty { c.number }
            } else {
                ""
            }
            val wordT9s = extractWordT9s(c.name)
            entries.add(
                DialSearchEntry(
                    item = DialMatchItem(key = uniqueKey, contact = c, formattedNumber = formatted),
                    digitsOnly = digits,
                    startsWithPlus = c.number.trimStart().startsWith("+"),
                    wordT9s = wordT9s,
                ),
            )
        }
        buckets = grouped
        suffix7Buckets = suffix7
        dialEntries = entries
        rustSynced = syncToRust && RustCoreBridge.loaded &&
            (RustCoreBridge.indexContacts(contacts) == contacts.size)
    }

    private fun extractWordT9s(name: String): List<String> {
        if (name.isEmpty()) return emptyList()
        val words = ArrayList<String>(4)
        var wordStart = -1
        val sb = StringBuilder()
        for (i in 0..name.length) {
            val isSep = i == name.length || name[i].isWhitespace()
            if (!isSep && wordStart < 0) {
                wordStart = i
            } else if (isSep && wordStart >= 0) {
                sb.setLength(0)
                for (j in wordStart until i) {
                    SmartDial.charToT9(name[j])?.let(sb::append)
                }
                if (sb.isNotEmpty()) words.add(sb.toString())
                wordStart = -1
            }
        }
        return words
    }

    /**
     * Fast, zero-libphonenumber-per-contact dialpad T9 & digit search.
     * Delegates to the native Rust inverted index when synced on Android.
     */
    fun searchDial(query: String, limit: Int = 30): List<DialMatchItem> {
        if (limit <= 0 || dialEntries.isEmpty()) return emptyList()
        if (rustSynced) {
            RustCoreBridge.searchDialIndices(query, limit)?.let { hits ->
                val mapped = ArrayList<DialMatchItem>(hits.size)
                for (i in hits) {
                    if (i in dialEntries.indices) mapped.add(dialEntries[i].item)
                }
                return mapped
            }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return dialEntries.take(limit).map { it.item }
        }
        val cleanQuery = trimmed.filter(Char::isDigit)
        if (cleanQuery.isEmpty()) {
            if (trimmed == "+") {
                val plusFirst = ArrayList<DialMatchItem>(minOf(limit, dialEntries.size))
                val rest = ArrayList<DialMatchItem>(minOf(limit, dialEntries.size))
                for (entry in dialEntries) {
                    if (entry.startsWithPlus) {
                        plusFirst.add(entry.item)
                        if (plusFirst.size >= limit) return plusFirst
                    } else if (plusFirst.size + rest.size < limit) {
                        rest.add(entry.item)
                    }
                }
                return (plusFirst + rest).take(limit)
            }
            return dialEntries.take(limit).map { it.item }
        }

        val variants = PhoneUtils.searchDigitVariants(trimmed).ifEmpty { listOf(cleanQuery) }
        val results = ArrayList<DialMatchItem>(minOf(limit, 32))
        for (entry in dialEntries) {
            val t9Hit = entry.wordT9s.any { it.startsWith(cleanQuery) }
            val numHit = if (t9Hit) {
                true
            } else {
                variants.any { entry.digitsOnly.contains(it) }
            }
            if (numHit) {
                results.add(entry.item)
                if (results.size >= limit) break
            }
        }
        return results
    }

    /**
     * Strictly O(1) bucketed contact resolution (Rust hash map or Kotlin bucket + 7-digit suffix).
     * Never falls back to an O(N) libphonenumber scan over all contacts!
     */
    fun resolveContact(number: String): ContactItem? {
        if (number.isBlank() || contacts.isEmpty()) return null
        if (rustSynced) {
            RustCoreBridge.resolveContactIndex(number)?.let { idx ->
                return if (idx in contacts.indices) contacts[idx] else null
            }
        }
        val bucket = PhoneUtils.lookupBucket(number)
        if (bucket.isNotEmpty()) {
            buckets[bucket]?.firstOrNull { PhoneUtils.matches(number, it.number) }?.let { return it }
        }
        val digits = number.filter(Char::isDigit)
        if (digits.length >= 7) {
            suffix7Buckets[digits.takeLast(7)]?.firstOrNull { PhoneUtils.matches(number, it.number) }?.let { return it }
        }
        return null
    }

    fun resolveName(number: String): String? = resolveContact(number)?.name

    fun resolvePhotoUri(number: String): String? = resolveContact(number)?.photoUri
}

/**
 * Precomputed, immutable Recents row state so LazyColumn composition does zero regex parsing,
 * zero date-formatter allocations, and zero O(N) contact/call-history scans during scroll.
 */
@Immutable
data class RecentsItemUi(
    val key: String,
    val entry: CallLogEntry,
    val count: Int,
    val history: List<CallLogEntry>,
    val displayName: String,
    val formattedNumber: String,
    val showNumberSubtitle: Boolean,
    val photoUri: String?,
    val timeText: String,
    val durationText: String,
    val dateBucket: String,
    val isFirstInBucket: Boolean,
    val matchingCount: Int,
    val matchingHistory: List<CallLogEntry>,
    val whatsAppEnabled: Boolean,
    val hasRecording: Boolean,
    val searchKeyLower: String,
    val hasMissed: Boolean = entry.missed,
    /** True only when the newest call in this group was missed (used for row color/icon). */
    val latestMissed: Boolean = entry.missed,
    val recordingPath: String? = entry.recordingPath,
    val recordedCount: Int = 0,
)

/**
 * Precomputed, immutable Contact row state eliminating per-row libphonenumber calls on scroll.
 */
@Immutable
data class ContactRowUi(
    val key: String,
    val contact: ContactItem,
    val initial: String,
    val isFirstOfGroup: Boolean,
    val formattedNumber: String,
    val recentCount: Int,
    val matchingHistory: List<CallLogEntry>,
    val whatsAppEnabled: Boolean,
    val searchKeyLower: String,
)

/**
 * Builds precomputed UI list models on a background thread.
 */
internal object UiIndexBuilder {

    fun formatWhatsAppDigitsFast(number: String): String? {
        if (number.isBlank()) return null
        val normalized = PhoneUtils.normalizeForDialing(number).ifEmpty { number }
        val digits = normalized.filter(Char::isDigit)
        return if (digits.length in 10..15) digits else null
    }

    private fun buildHistoryBuckets(calls: List<CallLogEntry>): Map<String, MutableList<CallLogEntry>> {
        val map = HashMap<String, MutableList<CallLogEntry>>(calls.size)
        for (call in calls) {
            val bucket = PhoneUtils.lookupBucket(call.number)
            if (bucket.isNotEmpty()) {
                map.getOrPut(bucket) { ArrayList(4) }.add(call)
            }
        }
        return map
    }

    private fun matchingHistoryFast(
        calls: List<CallLogEntry>,
        buckets: Map<String, MutableList<CallLogEntry>>,
        number: String,
    ): List<CallLogEntry> {
        if (number.isBlank() || calls.isEmpty()) return emptyList()
        val trimmed = number.trim()
        val bucket = PhoneUtils.lookupBucket(trimmed)
        val candidates = if (bucket.isNotEmpty()) buckets[bucket] ?: emptyList() else calls
        val hits = ArrayList<CallLogEntry>(candidates.size)
        for (c in candidates) {
            if (c.number.trim() == trimmed || PhoneUtils.matches(c.number, trimmed)) {
                hits.add(c)
            }
        }
        return hits
    }

    fun buildRecents(
        calls: List<CallLogEntry>,
        contactIndex: ContactLookupIndex,
        availableRecordings: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<RecentsItemUi> {
        if (calls.isEmpty()) return emptyList()
        val grouped = ArrayList<Triple<CallLogEntry, Int, MutableList<CallLogEntry>>>(calls.size)
        for (next in calls) {
            val prev = grouped.lastOrNull()
            val sameNumber = prev != null && (
                (prev.first.number.isNotEmpty() && prev.first.number == next.number) ||
                    PhoneUtils.matchTenDigits(prev.first.number, next.number)
                )
            if (prev != null && sameNumber) {
                prev.third.add(next)
                grouped[grouped.lastIndex] = Triple(prev.first, prev.second + 1, prev.third)
            } else {
                grouped.add(Triple(next, 1, mutableListOf(next)))
            }
        }

        val callBuckets = buildHistoryBuckets(calls)
        val whatsAppMemo = HashMap<String, Boolean>(grouped.size)
        val matchMemo = HashMap<String, List<CallLogEntry>>(grouped.size)
        var lastBucket: String? = null

        return grouped.map { (entry, count, history) ->
            val matchedContact = contactIndex.resolveContact(entry.number)
            val formatted = PhoneUtils.formatForDisplay(entry.number).ifEmpty { entry.number }
            val resolvedName = matchedContact?.name?.takeIf { it.isNotBlank() }
            val displayName = resolvedName ?: entry.name.ifEmpty { formatted }
            val photoUri = matchedContact?.photoUri
            val bucket = entry.dayBucket(nowMs)
            val isFirstInBucket = bucket != lastBucket
            lastBucket = bucket
            val recordedMatches = history.filter { h ->
                val p = h.recordingPath
                p != null && p in availableRecordings
            }
            val latestRecordingPath = recordedMatches.firstOrNull()?.recordingPath
            val hasRec = latestRecordingPath != null
            val hasMissed = history.any { it.missed }
            val numKey = entry.number.trim()
            val matching = matchMemo.getOrPut(numKey) {
                matchingHistoryFast(calls, callBuckets, numKey)
            }
            val waOk = whatsAppMemo.getOrPut(numKey) {
                formatWhatsAppDigitsFast(numKey) != null
            }
            RecentsItemUi(
                key = "${entry.id}_${entry.startedAt}",
                entry = entry,
                count = count,
                history = history,
                displayName = displayName,
                formattedNumber = formatted,
                showNumberSubtitle = displayName != formatted,
                photoUri = photoUri,
                timeText = entry.formattedTimestamp(nowMs),
                durationText = if (entry.durationSec > 0) entry.formattedDuration() else "",
                dateBucket = bucket,
                isFirstInBucket = isFirstInBucket,
                matchingCount = matching.size,
                matchingHistory = matching,
                whatsAppEnabled = waOk,
                hasRecording = hasRec,
                searchKeyLower = "${displayName.lowercase()}|${entry.number.lowercase()}|${formatted.lowercase()}",
                hasMissed = hasMissed,
                latestMissed = entry.missed,
                recordingPath = latestRecordingPath,
                recordedCount = recordedMatches.size,
            )
        }
    }

    fun buildContacts(
        contacts: List<ContactItem>,
        calls: List<CallLogEntry>,
    ): List<ContactRowUi> {
        if (contacts.isEmpty()) return emptyList()
        val callBuckets = buildHistoryBuckets(calls)
        val whatsAppMemo = HashMap<String, Boolean>(contacts.size)
        val matchMemo = HashMap<String, List<CallLogEntry>>(contacts.size)
        val grouped = contacts.groupBy { it.initial.uppercase() }.toSortedMap()
        val result = ArrayList<ContactRowUi>(contacts.size)

        for ((initial, list) in grouped) {
            for (idx in list.indices) {
                val contact = list[idx]
                val numKey = contact.number.trim()
                val formatted = if (numKey.isNotBlank()) {
                    PhoneUtils.formatForDisplay(contact.number).ifEmpty { contact.number }
                } else {
                    ""
                }
                val matching = if (numKey.isNotBlank()) {
                    matchMemo.getOrPut(numKey) { matchingHistoryFast(calls, callBuckets, numKey) }
                } else {
                    emptyList()
                }
                val waOk = if (numKey.isNotBlank()) {
                    whatsAppMemo.getOrPut(numKey) { formatWhatsAppDigitsFast(numKey) != null }
                } else {
                    false
                }
                result.add(
                    ContactRowUi(
                        key = "${initial}_${contact.id}_${contact.name}_${contact.number}_$idx",
                        contact = contact,
                        initial = initial,
                        isFirstOfGroup = idx == 0,
                        formattedNumber = formatted,
                        recentCount = matching.size,
                        matchingHistory = matching,
                        whatsAppEnabled = waOk,
                        searchKeyLower = "${contact.name.lowercase()}|${contact.number.lowercase()}",
                    ),
                )
            }
        }
        return result
    }
}
