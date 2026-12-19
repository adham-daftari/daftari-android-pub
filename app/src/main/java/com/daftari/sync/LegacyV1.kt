package com.daftari.sync

/**
 * The upgrade path for backup files made before this module existed.
 *
 * The current export (`MoreFragment.buildBackup`, version 1) is one flat JSON object:
 * days, fixed_tasks, fixed_task_state, prayer_state, hour_tasks, ayah_marks, khatma, prayer_plus,
 * admin_entries, plus whatever the tools screen adds. Its import wipes all five tables first and
 * then inserts, which is the bug that loses data: restoring an old file on a second device deletes
 * everything done since.
 *
 * This reads that format and turns it into a v2 document the merger understands, without inventing
 * anything:
 *  - `prayer_state.timeText` is dropped. It is a time computed on the exporting device, and syncing
 *    it would show another city's prayer time on the other device.
 *  - `prayer_plus` (adhan volume, iqama gap, quiet hours, reminders) is returned separately as
 *    local-only. It belongs to one device and must never become a sync record.
 *  - Anything the module does not recognise (for example the tools backup block) is reported back
 *    and left on the device, never dropped silently and never uploaded.
 *  - Records with no timestamp in the old file keep `updatedAt = 0`, which the merger treats as
 *    "oldest": it can add a record, it can never overwrite a value the user changed later.
 */
object LegacyV1 {

    const val DEVICE = "import-v1"

    data class Result(
        val document: BackupDocument,
        /** Settings from the old file that stay on this device. The app may apply them locally. */
        val localOnly: Map<String, String>,
        /** Top-level blocks this build does not understand, kept for the report the user sees. */
        val unknownBlocks: List<String>,
        /** Records the old file had that were not usable (missing key fields). */
        val skippedRecords: Int
    )

    private val KNOWN = setOf(
        "version", "days", "fixed_tasks", "fixed_task_state", "prayer_state", "hour_tasks",
        "ayah_marks", "khatma", "prayer_plus", "admin_entries"
    )

    /** True for the flat version-1 export, as opposed to a document this module wrote. */
    fun isLegacy(root: Map<String, Any?>): Boolean =
        root["format"] != BackupCodec.FORMAT &&
            root["version"] != null &&
            (root["days"] is List<*> || root["fixed_tasks"] is List<*> || root["hour_tasks"] is List<*>)

    fun upgrade(text: String): Either<Result> {
        val root = try {
            @Suppress("UNCHECKED_CAST")
            Json.parse(text) as? Map<String, Any?> ?: return Either.Fail("not_json", NOT_A_BACKUP)
        } catch (e: Exception) {
            return Either.Fail("not_json", NOT_A_BACKUP)
        }
        if (!isLegacy(root)) return Either.Fail("not_legacy", NOT_A_BACKUP)

        val version = (root["version"] as? Double)?.toInt() ?: 0
        if (version > 1) {
            return Either.Fail("newer_version", "الملف اتعمل بنسخة أحدث من التطبيق. حدّث التطبيق الأول؛ مفيش أي حاجة اتغيرت.")
        }

        val records = ArrayList<BackupRecord>()
        var skipped = 0

        for (o in objects(root["days"])) {
            val date = o["date"] as? String ?: run { skipped++; null } ?: continue
            records.add(BackupRecord("days", date, num(o["updatedAt"]) ?: 0L, mapOf(
                "intention" to str(o["intention"]),
                "phraseIndex" to str(o["phraseIndex"]),
                "q1" to str(o["q1"]), "q2" to str(o["q2"]), "q3" to str(o["q3"]),
                "q4" to str(o["q4"]), "q5" to str(o["q5"]), "q6" to str(o["q6"]),
                "stars" to str(o["stars"]),
                "extraHours" to str(o["extraHours"]),
                "progress" to str(o["progress"])
            )))
        }
        for (o in objects(root["fixed_tasks"])) {
            val id = num(o["id"])?.toString() ?: run { skipped++; null } ?: continue
            records.add(BackupRecord("fixed_tasks", id, num(o["updatedAt"]) ?: 0L, mapOf(
                "title" to str(o["title"]),
                "position" to str(o["position"]),
                "active" to str(o["active"])
            )))
        }
        for (o in objects(root["fixed_task_state"])) {
            val date = o["date"] as? String ?: run { skipped++; null } ?: continue
            val taskId = num(o["taskId"])?.toString() ?: run { skipped++; null } ?: continue
            records.add(BackupRecord("fixed_task_state", "$date:$taskId", num(o["updatedAt"]) ?: 0L,
                mapOf("done" to str(o["done"]))))
        }
        for (o in objects(root["prayer_state"])) {
            val date = o["date"] as? String ?: run { skipped++; null } ?: continue
            val prayer = o["prayer"] as? String ?: run { skipped++; null } ?: continue
            // timeText is deliberately not carried: it is another device's clock and city.
            records.add(BackupRecord("prayer_state", "$date:$prayer", num(o["updatedAt"]) ?: 0L,
                mapOf("done" to str(o["done"]))))
        }
        for (o in objects(root["hour_tasks"])) {
            val date = o["date"] as? String ?: run { skipped++; null } ?: continue
            val hour = num(o["hour"])?.toString() ?: run { skipped++; null } ?: continue
            records.add(BackupRecord("hour_tasks", "$date:$hour", num(o["updatedAt"]) ?: 0L,
                mapOf("task" to str(o["task"]), "done" to str(o["done"]))))
        }

        (root["ayah_marks"] as? String)?.takeIf { it.startsWith("[") || it.startsWith("{") }?.let {
            records.add(BackupRecord("prefs", "ayahMarks", 0L, mapOf("value" to it)))
        }
        (root["khatma"] as? Map<*, *>)?.let { k ->
            num(k["sura"])?.let { records.add(BackupRecord("prefs", "khatmaSura", 0L, mapOf("value" to it.toString()))) }
            num(k["ayah"])?.let { records.add(BackupRecord("prefs", "khatmaAyah", 0L, mapOf("value" to it.toString()))) }
            num(k["count"])?.let { records.add(BackupRecord("prefs", "khatmaCount", 0L, mapOf("value" to it.toString()))) }
        }
        (root["admin_entries"] as? List<*>)?.takeIf { it.isNotEmpty() }?.let {
            records.add(BackupRecord("prefs", "adminEntries", 0L, mapOf("value" to Json.write(it))))
        }

        val localOnly = LinkedHashMap<String, String>()
        (root["prayer_plus"] as? Map<*, *>)?.forEach { (k, v) -> localOnly["prayer_plus.$k"] = str(v) }

        val unknown = root.keys.filter { it !in KNOWN }.sorted()

        val doc = BackupDocument(
            format = BackupCodec.FORMAT,
            version = BackupCodec.VERSION,
            schema = BackupCodec.SCHEMA,
            device = DEVICE,
            exportedAt = 0L,          // the old format never recorded when it was written
            appVersion = 0,
            records = records,
            deleted = emptyList()     // an old file has no tombstones, so it can never delete anything
        )
        return Either.Ok(Result(doc, localOnly, unknown, skipped))
    }

    private fun objects(v: Any?): List<Map<*, *>> = (v as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

    private fun num(v: Any?): Long? = when (v) {
        is Double -> v.toLong()
        is Int -> v.toLong()
        is Long -> v
        is String -> v.toLongOrNull()
        else -> null
    }

    private fun str(v: Any?): String = when (v) {
        null -> ""
        is Double -> if (v == Math.floor(v) && Math.abs(v) < 1e15) v.toLong().toString() else v.toString()
        is Boolean -> if (v) "true" else "false"
        else -> v.toString()
    }

    private const val NOT_A_BACKUP = "الملف مش نسخة احتياطية من دفتري. مفيش أي حاجة اتغيرت على جهازك."
}
