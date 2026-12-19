package com.daftari.sync

/**
 * The bridge between the app's flat storage and the sync records.
 *
 * The app keeps everything in SharedPreferences as scalars, comma-joined lists, and single numbers.
 * Sync needs records with fields, sets and per-device counters. This file is the only place that
 * knows the difference, so the rule engine never has to know about prefs and the app never has to
 * know about records.
 *
 * Only keys classified SYNC are touched. Everything else is left exactly as it is, which is what
 * makes "محلي بس" true in practice and not just in a table.
 */
object LocalMapping {

    /** Prefs keys that hold a comma-joined list. */
    val SET_KEYS = listOf("bookmarks", "libBm", "fastingDays", "savedCards")

    /** Prefs keys that hold one device's own running number. */
    val COUNTER_KEYS = listOf("sabhaCount", "khatmaDone", "khatmaCount")

    /** Counters that belong to one day (so yesterday's record does not keep adding up). */
    private val DATE_SCOPED = setOf("sabhaCount")

    fun recordForCounter(key: String, today: String, device: String): String =
        if (key in DATE_SCOPED) "prefs:$key:$today:$device" else "prefs:$key:$device"

    /** Reads the app's current values and emits the ops that carry them. Returns how many were written. */
    fun toOps(prefs: Map<String, String>, device: String, today: String, writer: SyncWriter): Int {
        var n = 0
        for (key in SyncPolicy.syncKeys()) {
            val raw = prefs[key] ?: continue
            if (SyncPolicy.classifyKey(key) != SyncLevel.SYNC) continue
            when {
                key in SET_KEYS -> for (member in raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                    if (writer.add("prefs:$key", "value", member)) n++
                }
                key in COUNTER_KEYS -> {
                    val v = raw.toLongOrNull() ?: continue
                    if (writer.reset(recordForCounter(key, today, device), "value", v)) n++
                }
                else -> if (writer.set("prefs:$key", "value", raw)) n++
            }
        }
        return n
    }

    /**
     * Writes the merged state back into the app's storage map. Local-only and never-sync keys in
     * [into] are left alone; keys the merge produced replace the synced ones.
     */
    fun apply(views: Collection<RecordView>, into: MutableMap<String, String>, today: String): Int {
        var n = 0
        val counterTotals = HashMap<String, Long>()
        for (v in views) {
            val id = v.id
            if (!id.startsWith("prefs:")) continue
            val rest = id.removePrefix("prefs:")
            val key = rest.substringBefore(':')
            if (SyncPolicy.classifyKey(key) != SyncLevel.SYNC) continue
            when {
                rest == key -> {
                    // scalar or set record
                    if (key in SET_KEYS) {
                        val members = v.sets["value"] ?: emptyList()
                        into[key] = members.joinToString(",")
                    } else {
                        v.fields["value"]?.let { into[key] = it }
                    }
                    n++
                }
                else -> {
                    // per-device counter: prefs:<key>:<device> or prefs:<key>:<today>:<device>
                    val parts = rest.split(':')
                    val isToday = parts.size == 3 && parts[1] == today
                    val isTotal = parts.size == 2
                    if (isToday || isTotal) {
                        val value = v.counters["value"] ?: continue
                        counterTotals[key] = (counterTotals[key] ?: 0L) + value
                    }
                }
            }
        }
        for ((key, total) in counterTotals) {
            into[key] = total.toString()
            n++
        }
        return n
    }
}
