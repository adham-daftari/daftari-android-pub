package com.daftari.sync

/**
 * Importing a backup file without losing anything.
 *
 * Today the app's import replaces local data with the file (MoreFragment), so importing an older
 * backup on a second device deletes everything done since. This file is the fix: a versioned
 * document, merged field by field with the same rule the live sync uses.
 *
 * Two rules make it safe:
 *  - A record missing from the file is NOT a deletion. Only records listed under "deleted" delete,
 *    so an old backup can never erase a newer local record by simply not containing it.
 *  - A value in the file wins only if it is newer than the local value for that same field.
 *
 * The document is deliberately readable JSON, because the user is the one moving it between
 * devices and may open it once to see what is inside.
 */
data class BackupRecord(
    val type: String,
    val id: String,
    val updatedAt: Long,
    val fields: Map<String, String> = emptyMap(),
    val set: List<String> = emptyList(),
    val counters: Map<String, Long> = emptyMap()
) {
    val recordId: String get() = "$type:$id"
}

data class BackupDocument(
    val format: String,
    val version: Int,
    val schema: Int,
    val device: String,
    val exportedAt: Long,
    val appVersion: Int,
    val records: List<BackupRecord>,
    val deleted: List<BackupRecord>
)

sealed class ImportResult {
    /** The file is not something this build can merge; local data is untouched. */
    data class Refused(val reason: String, val message: String) : ImportResult()

    data class Merged(
        val added: Int,
        val updated: Int,
        val unchanged: Int,
        val deleted: Int,
        val conflicts: Int,
        val trash: Int,
        val skipped: Int
    ) : ImportResult() {
        val changed: Int get() = added + updated + deleted
    }
}

object BackupCodec {

    const val FORMAT = "daftari-backup"
    const val VERSION = 2
    const val SCHEMA = 1

    fun encode(doc: BackupDocument): String {
        val root = linkedMapOf<String, Any?>(
            "format" to doc.format,
            "version" to doc.version,
            "schema" to doc.schema,
            "device" to doc.device,
            "exportedAt" to doc.exportedAt,
            "appVersion" to doc.appVersion,
            "records" to doc.records.map { r ->
                linkedMapOf<String, Any?>(
                    "type" to r.type,
                    "id" to r.id,
                    "updatedAt" to r.updatedAt,
                    "fields" to r.fields,
                    "set" to r.set,
                    "counters" to r.counters
                )
            },
            "deleted" to doc.deleted.map { r ->
                linkedMapOf<String, Any?>("type" to r.type, "id" to r.id, "updatedAt" to r.updatedAt)
            }
        )
        return Json.write(root)
    }

    /** Parses and validates. Returns a refusal instead of throwing for anything a user can hit. */
    fun parse(text: String): Either<BackupDocument> {
        val root = try {
            @Suppress("UNCHECKED_CAST")
            Json.parse(text) as? Map<String, Any?>
        } catch (e: Exception) {
            null
        } ?: return Either.Fail("not_json", "الملف مش مقروء. اتأكد إنه ملف نسخة احتياطية من دفتري.")

        val format = root["format"] as? String
        if (format != FORMAT) {
            return Either.Fail(
                "wrong_format",
                "الملف ده مش نسخة احتياطية من دفتري. مفيش أي حاجة اتغيرت على جهازك."
            )
        }
        val version = (root["version"] as? Double)?.toInt() ?: 0
        if (version > VERSION) {
            return Either.Fail(
                "newer_version",
                "الملف اتعمل بنسخة أحدث من التطبيق. حدّث التطبيق الأول؛ مفيش أي حاجة اتغيرت."
            )
        }
        if (version < 1) return Either.Fail("bad_version", "الملف ناقص رقم نسخة. مفيش أي حاجة اتغيرت.")
        val schema = (root["schema"] as? Double)?.toInt() ?: 0
        if (schema > SCHEMA) {
            return Either.Fail(
                "newer_schema",
                "شكل البيانات في الملف أحدث من اللي التطبيق ده بيفهمه. مفيش أي حاجة اتغيرت."
            )
        }
        val device = root["device"] as? String ?: "unknown"
        val exportedAt = (root["exportedAt"] as? Double)?.toLong() ?: 0L
        val appVersion = (root["appVersion"] as? Double)?.toInt() ?: 0

        val records = ArrayList<BackupRecord>()
        for (item in (root["records"] as? List<*>) ?: emptyList<Any?>()) {
            val m = item as? Map<*, *> ?: continue
            val type = m["type"] as? String ?: continue
            val id = m["id"] as? String ?: continue
            @Suppress("UNCHECKED_CAST")
            val fields = (m["fields"] as? Map<String, Any?>)?.mapValues { (it.value ?: "").toString() } ?: emptyMap()
            val set = (m["set"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val counters = (m["counters"] as? Map<String, Any?>)?.mapValues { (it.value as? Double)?.toLong() ?: 0L } ?: emptyMap()
            records.add(BackupRecord(type, id, (m["updatedAt"] as? Double)?.toLong() ?: 0L, fields, set, counters))
        }
        val deleted = ArrayList<BackupRecord>()
        for (item in (root["deleted"] as? List<*>) ?: emptyList<Any?>()) {
            val m = item as? Map<*, *> ?: continue
            val type = m["type"] as? String ?: continue
            val id = m["id"] as? String ?: continue
            deleted.add(BackupRecord(type, id, (m["updatedAt"] as? Double)?.toLong() ?: 0L))
        }
        if (records.isEmpty() && deleted.isEmpty()) {
            return Either.Fail("empty", "الملف مفيهوش أي بيانات. مفيش أي حاجة اتغيرت على جهازك.")
        }
        return Either.Ok(BackupDocument(format, version, schema, device, exportedAt, appVersion, records, deleted))
    }
}

sealed class Either<out T> {
    data class Ok<T>(val value: T) : Either<T>()
    data class Fail(val code: String, val message: String) : Either<Nothing>()
}

object ImportMerger {

    /**
     * Turns a document into the same ops the live sync uses, so there is one rule and one set of
     * tests for both transports.
     *
     * The stamp of an imported value is the record's own `updatedAt`; when the app has no timestamp
     * for that record (four of the five Room tables have none today) the document's export time is
     * used, which is why the import can only be as precise as the file is. `seen` is left empty on
     * purpose: an old file does not know about a delete the user made on this device, and a delete
     * must not be undone by importing something older.
     */
    fun toOps(doc: BackupDocument): Pair<List<Op>, Int> {
        val ops = ArrayList<Op>()
        var skipped = 0
        fun stamp(rec: BackupRecord): Hlc = Hlc(if (rec.updatedAt > 0) rec.updatedAt else doc.exportedAt, 0, doc.device)

        for (rec in doc.records) {
            if (!SyncPolicy.mayLeaveRecord(rec.recordId)) { skipped++; continue }
            val h = stamp(rec)
            for ((field, value) in rec.fields) ops.add(Op(OpKind.SET, rec.recordId, field, value, h, Hlc.ZERO))
            for (member in rec.set) ops.add(Op(OpKind.ADD, rec.recordId, "value", member, h, Hlc.ZERO))
            for ((field, value) in rec.counters) ops.add(Op(OpKind.RESET, rec.recordId, field, value.toString(), h, Hlc.ZERO))
        }
        for (rec in doc.deleted) {
            if (!SyncPolicy.mayLeaveRecord(rec.recordId)) { skipped++; continue }
            ops.add(Op(OpKind.DEL, rec.recordId, "", "", stamp(rec), Hlc.ZERO))
        }
        return ops to skipped
    }

    /**
     * Merges a parsed document into the local engine and reports what changed, so the screen can
     * say "3 جديد · 5 اتحدّثوا · 0 اتمسح" (through the app's number formatter, see SyncUi.importSummary)
     * instead of a vague "تم الاستيراد".
     */
    fun merge(engine: MergeEngine, doc: BackupDocument): ImportResult {
        val before = engine.materialize()
        var (ops, skipped) = toOps(doc)
        // A record with no timestamp in the file ("we do not know when this was written") may add a
        // record this device does not have, but it must never overwrite one it does: the user's
        // value on this device is at least as new as a value whose age is unknown.
        val undated = doc.records.filter { it.updatedAt <= 0 }.map { it.recordId }.toSet()
        if (undated.isNotEmpty()) {
            val guarded = ArrayList<Op>(ops.size)
            for (op in ops) {
                if (op.record in undated && before.containsKey(op.record)) { skipped++; continue }
                guarded.add(op)
            }
            ops = guarded
        }
        engine.applyAll(ops)
        val after = engine.materialize()

        var added = 0; var updated = 0; var unchanged = 0; var deleted = 0
        for ((id, v) in after) {
            val b = before[id]
            if (b == null) added++
            else if (b == v) unchanged++ else updated++
        }
        for (id in before.keys) if (!after.containsKey(id)) deleted++
        return ImportResult.Merged(added, updated, unchanged, deleted, engine.conflicts().size, engine.trashEntries().size, skipped)
    }
}
