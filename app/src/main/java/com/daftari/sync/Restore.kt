package com.daftari.sync

/**
 * Bringing a record back from the trash.
 *
 * The trash is not a Google Drive folder: files in the app-data folder cannot be trashed at all
 * (Drive rejects it with `notSupportedForAppDataFolderFiles`). The trash here is **logical**: a
 * delete travels as a DEL op, and the values it displaced are kept in `sync_trash` on the device,
 * derived from the op log itself.
 *
 * Restoring therefore means: write the values again with a fresh stamp whose `seen` includes the
 * delete. That is exactly the "the user brought it back on purpose" case in the merge rule, so every
 * device agrees the record is alive again instead of re-applying the tombstone.
 */
object Restore {

    /** Emits the ops that bring [entry] back. Returns how many were written. */
    fun opsFor(entry: TrashEntry, writer: SyncWriter): Int {
        var n = 0
        val isPrefs = entry.record.startsWith("prefs:")
        val key = if (isPrefs) entry.record.removePrefix("prefs:").substringBefore(':') else ""
        for ((field, value) in entry.values) {
            when {
                // a counter was stored as "<field>#"
                field.endsWith("#") -> if (writer.reset(entry.record, field.dropLast(1), value.toLongOrNull() ?: 0L)) n++
                // a set was stored as one comma-joined value; put the members back one by one
                isPrefs && key in LocalMapping.SET_KEYS && field == "value" ->
                    for (member in value.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                        if (writer.add(entry.record, field, member)) n++
                    }
                else -> if (writer.set(entry.record, field, value)) n++
            }
        }
        return n
    }
}
