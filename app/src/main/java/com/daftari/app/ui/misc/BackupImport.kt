package com.daftari.app.ui.misc

import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.app.data.DaftariDao
import com.daftari.app.data.DayEntry
import com.daftari.app.data.FixedTask
import com.daftari.app.data.FixedTaskState
import com.daftari.app.data.HourTask
import com.daftari.app.data.PrayerState
import com.daftari.app.data.Prefs
import com.daftari.sync.BackupCodec
import com.daftari.sync.BackupDocument
import com.daftari.sync.Either
import com.daftari.sync.Hlc
import com.daftari.sync.ImportMerger
import com.daftari.sync.ImportResult
import com.daftari.sync.LegacyV1
import com.daftari.sync.MergeEngine
import com.daftari.sync.Op
import com.daftari.sync.OpKind
import com.daftari.sync.RecordView

/**
 * استيراد نسخة احتياطية **بالدمج** بدل المسح والحقن.
 *
 * قبل كده كان `restoreBackup` بينادي `wipeDays()` … وبعدين يحقن الملف، يعني أي استيراد
 * بيمسح كل اللي المستخدم عمله بعد تاريخ الملف. ده فقدان بيانات، مش سلوك مقبول.
 *
 * القاعدة اللي بتمشي هنا هي قاعدة محرك الدمج (`com.daftari.sync`) نفسها:
 * الدمج على مستوى **الحقل** مش السجل، والأحدث بيكسب، و`updatedAt = 0` معناه «مش معروف»
 * فبيقدر يضيف سجل جديد ومايقدرش يعدّل سجل موجود.
 */
object BackupImport {

    data class Report(
        val ok: Boolean,
        val added: Int = 0,
        val updated: Int = 0,
        val unchanged: Int = 0,
        val deleted: Int = 0,
        val skipped: Int = 0,
        val conflicts: Int = 0,
        /** بلوكات في الملف البيلد ده ميعرفهاش — بتتبلّغ وما بتتمسحش. */
        val unknownBlocks: List<String> = emptyList(),
        /** إعدادات من الملف بتفضل على الجهاز ده (زي إعدادات الأذان). */
        val localOnly: Map<String, String> = emptyMap(),
        /** عدد مفاتيح التفضيلات اللي اتكتبت من البلوك الكامل (`prefs_all`). */
        val prefsRestored: Int = 0,
        /** مفاتيح كانت موجودة على الجهاز فما اتلمستش. */
        val prefsKept: Int = 0,
        val message: String = ""
    )

    private const val LOCAL_DEVICE = "local"

    /**
     * يقرا الملف ويطبّق الدمج على الجهاز.
     * بيرجّع تقريرًا باللي حصل، ومش بيرمي استثناء لو الملف غلط — بيرجّع `ok = false` ورسالة.
     */
    suspend fun run(ctx: Context, dao: DaftariDao, prefs: Prefs, text: String): Report {
        // ١) الملف قديم (v1) ولا ملف الدمج الجديد (v2)؟
        val legacy = LegacyV1.upgrade(text)
        val doc: BackupDocument
        var unknown: List<String> = emptyList()
        var localOnly: Map<String, String> = emptyMap()
        when (legacy) {
            is Either.Fail -> {
                // مش ملف v1 — جرّب v2
                val parsed = try { BackupCodec.parse(text) } catch (e: Throwable) { null }
                when (parsed) {
                    is Either.Ok -> doc = parsed.value
                    else -> return Report(ok = false, message = legacy.message)
                }
            }
            is Either.Ok -> {
                doc = legacy.value.document
                unknown = legacy.value.unknownBlocks
                localOnly = legacy.value.localOnly
            }
        }

        // ٢) ابذر المحرك بحالة الجهاز الحالية، عشان الدمج يشوف الموجود قبل ما يقرر.
        val engine = MergeEngine()
        val localUpdatedAt = HashMap<String, Long>()
        seedFromRoom(dao, engine, localUpdatedAt)
        // التفضيلات اللي في الملف كمان بتتبذر، وإلا كل استيراد كان هيعدّها «سجلات جديدة»
        // وهي موجودة أصلًا على الجهاز. البذر ده بيخلّي القاعدة واحدة: الموجود محليًا ما بيتغلبش
        // بقيمة مش معروف وقتها.
        seedFromPrefs(prefs, engine, localUpdatedAt)

        // ٣) ادمج.
        val result = ImportMerger.merge(engine, doc)
        if (result is ImportResult.Refused) return Report(ok = false, message = result.message)
        val m = result as ImportResult.Merged

        // ٤) اكتب النتيجة في Room: كل سجل بقى له قيمة واحدة محسومة.
        val fileStamp = HashMap<String, Long>()
        for (r in doc.records) fileStamp[r.recordId] = r.updatedAt
        val views = engine.materialize()
        for ((id, v) in views) {
            val stamp = maxOf(localUpdatedAt[id] ?: 0L, fileStamp[id] ?: 0L)
            writeRecord(dao, id, v, stamp)
        }

        // ٥) الحذف: السجلات اللي كانت موجودة وبقت مش موجودة بعد الدمج.
        val before = localUpdatedAt.keys
        for (id in before) if (!views.containsKey(id)) deleteRecord(dao, id)

        // ٦) التفضيلات المتزامنة: بتتكتب من نفس المحرك.
        applyPrefs(ctx, prefs, views.values)

        // ٧) إعدادات الملف اللي بتفضل على الجهاز ده.
        applyLocalOnly(ctx, prefs, localOnly)

        // ٨) بلوك التفضيلات الكامل (اكتشاف): بيتكتب بعد نجاح الدمج. المفتاح اللي مش في
        // النسخة ما بيتمسحش، فالاستيراد بيضيف ويحدّث وما بيمسحش إعدادات الجهاز.
        val prefsResult = PrefsDump.restore(ctx, PrefsDump.blockOf(text))
        // ٩) بلوك `tools` في النسخ القديمة (قبل تصنيف `daftari_tools`): `prefs_all` في النسخة
        // القديمة **مفيهوش** الملف ده، فالبلوك هو الحامل الوحيد للبيانات. بيتنادى **بعد**
        // `PrefsDump` وبيملأ الفاضي بس، فلو الجهاز فيه شغل أحدث ما بيتلمسش.
        try { com.daftari.app.tools.ToolsBackup.restoreFromText(ctx, text) } catch (e: Throwable) { CrashGuard.log(e) }

        return Report(
            ok = true,
            added = m.added, updated = m.updated, unchanged = m.unchanged,
            deleted = m.deleted, skipped = m.skipped, conflicts = m.conflicts,
            unknownBlocks = unknown, localOnly = localOnly,
            prefsRestored = prefsResult.written, prefsKept = prefsResult.kept
        )
    }

    // ---------- بذر المحرك من Room ----------

    private suspend fun seedFromRoom(dao: DaftariDao, engine: MergeEngine, stamps: MutableMap<String, Long>) {
        for (d in dao.allDays()) {
            val id = "days:${d.date}"
            stamps[id] = d.updatedAt
            val h = Hlc(if (d.updatedAt > 0) d.updatedAt else 1L, 0, LOCAL_DEVICE)
            fun set(k: String, v: String) { engine.apply(Op(OpKind.SET, id, k, v, h, Hlc.ZERO)) }
            set("intention", d.intention)
            set("phraseIndex", d.phraseIndex.toString())
            set("q1", d.q1); set("q2", d.q2); set("q3", d.q3)
            set("q4", d.q4); set("q5", d.q5); set("q6", d.q6)
            set("stars", d.stars.toString())
            set("extraHours", d.extraHours)
            set("progress", d.progress.toString())
        }
        for (t in dao.allTasks()) {
            val id = "fixed_tasks:${t.id}"
            stamps[id] = t.updatedAt
            val h = Hlc(if (t.updatedAt > 0) t.updatedAt else 1L, 0, LOCAL_DEVICE)
            engine.apply(Op(OpKind.SET, id, "title", t.title, h, Hlc.ZERO))
            engine.apply(Op(OpKind.SET, id, "position", t.position.toString(), h, Hlc.ZERO))
            engine.apply(Op(OpKind.SET, id, "active", t.active.toString(), h, Hlc.ZERO))
        }
        for (s in dao.allTaskStates()) {
            val id = "fixed_task_state:${s.date}:${s.taskId}"
            stamps[id] = s.updatedAt
            val h = Hlc(if (s.updatedAt > 0) s.updatedAt else 1L, 0, LOCAL_DEVICE)
            engine.apply(Op(OpKind.SET, id, "done", s.done.toString(), h, Hlc.ZERO))
        }
        for (p in dao.allPrayerStates()) {
            val id = "prayer_state:${p.date}:${p.prayer}"
            stamps[id] = p.updatedAt
            val h = Hlc(if (p.updatedAt > 0) p.updatedAt else 1L, 0, LOCAL_DEVICE)
            engine.apply(Op(OpKind.SET, id, "done", p.done.toString(), h, Hlc.ZERO))
        }
        for (t in dao.allHourTasks()) {
            val id = "hour_tasks:${t.date}:${t.hour}"
            stamps[id] = t.updatedAt
            val h = Hlc(if (t.updatedAt > 0) t.updatedAt else 1L, 0, LOCAL_DEVICE)
            engine.apply(Op(OpKind.SET, id, "task", t.task, h, Hlc.ZERO))
            engine.apply(Op(OpKind.SET, id, "done", t.done.toString(), h, Hlc.ZERO))
        }
    }

    /** بذر سجلات التفضيلات اللي ملفات v1 بتحملها. الموجود محليًا بياخد ختمًا أحدث من «مش معروف». */
    private fun seedFromPrefs(prefs: Prefs, engine: MergeEngine, stamps: MutableMap<String, Long>) {
        fun seed(key: String, value: String) {
            if (value.isBlank()) return
            val id = "prefs:$key"
            stamps[id] = 1L
            engine.apply(Op(OpKind.SET, id, "value", value, Hlc(1L, 0, LOCAL_DEVICE), Hlc.ZERO))
        }
        seed("ayahMarks", prefs.ayahMarksJson)
        seed("khatmaSura", prefs.khatmaSura.toString())
        seed("khatmaAyah", prefs.khatmaAyah.toString())
        seed("khatmaCount", prefs.khatmaCount.toString())
        seed("adminEntries", prefs.adminJson)
    }

    // ---------- الكتابة ----------

    private suspend fun writeRecord(dao: DaftariDao, id: String, v: RecordView, stamp: Long) {
        val f = v.fields
        when {
            id.startsWith("days:") -> dao.saveDay(
                DayEntry(
                    date = id.removePrefix("days:"),
                    intention = f["intention"] ?: "",
                    phraseIndex = f["phraseIndex"]?.toIntOrNull() ?: -1,
                    q1 = f["q1"] ?: "", q2 = f["q2"] ?: "", q3 = f["q3"] ?: "",
                    q4 = f["q4"] ?: "", q5 = f["q5"] ?: "", q6 = f["q6"] ?: "",
                    stars = f["stars"]?.toIntOrNull() ?: 0,
                    extraHours = f["extraHours"] ?: "",
                    progress = f["progress"]?.toIntOrNull() ?: 0,
                    updatedAt = stamp
                )
            )
            id.startsWith("fixed_tasks:") -> dao.saveTask(
                FixedTask(
                    id = id.removePrefix("fixed_tasks:").toLongOrNull() ?: return,
                    title = f["title"] ?: "",
                    position = f["position"]?.toIntOrNull() ?: 0,
                    active = f["active"]?.toBooleanStrictOrNull() ?: true,
                    updatedAt = stamp,
                    // الأعمدة الجديدة: نسخة قديمة مش فيها المفاتيح دي، فبترجع للافتراضي
                    // («بلا مدة» · «بلا مرساة») بدل ما الاستيراد يفشل أو يخترع قيمة.
                    durationMin = f["durationMin"]?.toIntOrNull() ?: 0,
                    anchorKind = f["anchorKind"] ?: "",
                    anchorRef = f["anchorRef"] ?: ""
                )
            )
            id.startsWith("fixed_task_state:") -> {
                val rest = id.removePrefix("fixed_task_state:")
                val date = rest.substringBefore(':')
                val taskId = rest.substringAfter(':').toLongOrNull() ?: return
                dao.saveTaskState(FixedTaskState(date, taskId, f["done"]?.toBooleanStrictOrNull() ?: false, stamp))
            }
            id.startsWith("prayer_state:") -> {
                val rest = id.removePrefix("prayer_state:")
                val date = rest.substringBefore(':')
                val prayer = rest.substringAfter(':')
                dao.savePrayerState(PrayerState(date, prayer, f["done"]?.toBooleanStrictOrNull() ?: false, "", stamp))
            }
            id.startsWith("hour_tasks:") -> {
                val rest = id.removePrefix("hour_tasks:")
                val date = rest.substringBefore(':')
                val hour = rest.substringAfter(':').toIntOrNull() ?: return
                dao.saveHourTask(HourTask(date, hour, f["task"] ?: "", f["done"]?.toBooleanStrictOrNull() ?: false, stamp))
            }
        }
    }

    private suspend fun deleteRecord(dao: DaftariDao, id: String) {
        // الحذف من الاستيراد مش بيحصل في نسخة v1 (مفيش tombstones فيها)، فده للحماية بس.
        try {
            when {
                id.startsWith("days:") -> dao.deleteDay(id.removePrefix("days:"))
                id.startsWith("fixed_task_state:") -> {
                    val rest = id.removePrefix("fixed_task_state:")
                    dao.deleteTaskState(rest.substringBefore(':'), rest.substringAfter(':').toLongOrNull() ?: return)
                }
                id.startsWith("prayer_state:") -> {
                    val rest = id.removePrefix("prayer_state:")
                    dao.deletePrayerState(rest.substringBefore(':'), rest.substringAfter(':'))
                }
                id.startsWith("hour_tasks:") -> {
                    val rest = id.removePrefix("hour_tasks:")
                    dao.deleteHourTask(rest.substringBefore(':'), rest.substringAfter(':').toIntOrNull() ?: return)
                }
                id.startsWith("fixed_tasks:") -> dao.deleteTask(id.removePrefix("fixed_tasks:").toLongOrNull() ?: return)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** التفضيلات: `LocalMapping` بتعرف تحوّل سجلات `prefs:` لحالة، بنطبّقها على SharedPreferences. */
    private fun applyPrefs(ctx: Context, prefs: Prefs, views: Collection<RecordView>) {
        val prefsViews = views.filter { it.id.startsWith("prefs:") }
        if (prefsViews.isEmpty()) return
        val target = HashMap<String, String>()
        com.daftari.sync.LocalMapping.apply(prefsViews, target, com.daftari.app.tools.T.today())
        for ((k, v) in target) {
            when (k) {
                "ayahMarks" -> prefs.ayahMarksJson = v
                "khatmaSura" -> v.toIntOrNull()?.let { prefs.khatmaSura = it }
                "khatmaAyah" -> v.toIntOrNull()?.let { prefs.khatmaAyah = it }
                "khatmaCount" -> v.toIntOrNull()?.let { prefs.khatmaCount = it }
                "adminEntries" -> com.daftari.app.data.AdminStore.replaceAll(ctx, v)
            }
        }
    }

    /** إعدادات الملف اللي بتاعة الجهاز: بتتطبّق محليًا زي ما كانت، ومش بتروح لسجلات. */
    private fun applyLocalOnly(ctx: Context, prefs: Prefs, localOnly: Map<String, String>) {
        if (localOnly.isEmpty()) return
        fun v(k: String): String? = localOnly["prayer_plus.$k"]
        v("pre")?.toIntOrNull()?.let { prefs.preReminderMin = it }
        v("iqamaOn")?.toBooleanStrictOrNull()?.let { prefs.iqamaOn = it }
        v("gap")?.toIntOrNull()?.let { prefs.iqamaGapMin = it }
        v("silenceOn")?.toBooleanStrictOrNull()?.let { prefs.silenceOn = it }
        v("silenceMin")?.toIntOrNull()?.let { prefs.silenceMin = it }
        v("dhikrOn")?.toBooleanStrictOrNull()?.let { prefs.dhikrOn = it }
        v("dhikrMin")?.toIntOrNull()?.let { prefs.dhikrIntervalMin = it }
        v("quietFrom")?.toIntOrNull()?.let { prefs.quietFrom = it }
        v("quietTo")?.toIntOrNull()?.let { prefs.quietTo = it }
        v("jumuahOn")?.toBooleanStrictOrNull()?.let { prefs.jumuahOn = it }
        v("jumuahAt")?.toIntOrNull()?.let { prefs.jumuahAt = it }
        v("fastOn")?.toBooleanStrictOrNull()?.let { prefs.fastOn = it }
        v("fastAt")?.toIntOrNull()?.let { prefs.fastAt = it }
        v("barOn")?.toBooleanStrictOrNull()?.let { prefs.barOn = it }
    }
}
