package com.daftari.app.prayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs

object AdhanScheduler {
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_KIND = "kind"
    const val KIND_NAHY = "nahy"
    /** «باقٍ على خروج الوقت» — تنبيه قبل نهاية نافذة الصلاة. */
    const val KIND_EXIT = "exit"
    const val EXTRA_WINDOW_END = "window_end"
    /** قبل نهاية النافذة بكام دقيقة. ثابت في التطبيق — مش اختيار مستخدم (السبيك). */
    const val EXIT_WARN_MIN = 15L
    const val EXTRA_NAHY_START = "nahy_start"
    const val EXTRA_NAHY_END = "nahy_end"
    const val NAHY_FAJR = "nahy_fajr"
    const val NAHY_ISTIWA = "nahy_istiwa"
    const val NAHY_ASR = "nahy_asr"

    // --- تذكير الدواء (P12) ---
    const val KIND_MED = "med"
    const val EXTRA_MED_ID = "med_id"
    const val EXTRA_MED_TIME = "med_time"
    /** نطاق أرقام طلبات مستقل عن الأذان (0..) والتذكيرات (٥٠٠٠٠٠) والمهام (١٠٠٠٠٠٠) والأذكار (٩٠٠٠٠٠). */
    private const val MED_REQ_BASE = 2_000_000

    fun reschedule(ctx: Context) {
        val prefs = Prefs(ctx)
        // تذكيرات الأذكار: نفس نقطة إعادة الجدولة (إقلاع · تغيير وقت · تغيير إعداد).
        try { com.daftari.app.build.dhikr.DhikrNotifs.schedule(ctx, com.daftari.app.build.dhikr.DhikrNotifs.active(ctx)) } catch (e: Throwable) { CrashGuard.log(e) }
        // PRAY-23 — تعويض أذان وقته عدّى في آخر ١٥ دقيقة ومفيش أثر إن صوته اشتغل ولا «تمت».
        // compensate() بيسجّل «تعويض» قبل ما يبعت، فالنداء المتكرر (الريسيفر بينادي reschedule)
        // بيلاقيه مسجّل ومش بيعوّض تاني — تعويض واحد بس.
        try { AdhanGuard.compensate(ctx) } catch (e: Throwable) { CrashGuard.log(e) }
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        // ١٤ ديسمبر ٢٠٢٦ — مراجعة أول إقلاع، بند ١: المواقيت بتتحسب من `prefs.lat/lon`، وافتراضهم
        // القاهرة (30.0444 · 31.2357) قبل ما المستخدم يحدد مدينته. جدولة أذان من إحداثيات القاهرة
        // لمستخدم بره القاهرة = منبّهات في أوقات غلط (فجر القاهرة ٥:٠٩ بيضرب ٧:٠٩ مساءً بتوقيت
        // الجهاز). فبلا مدينة: نلغي منبّهات الصلاة، ونكمل اللي مالهوش علاقة بالمواقيت
        // (أذكار · كنز · تحفيظ · مهام) — دول بساعات اليوم، مش بإحداثيات.
        if (!prefs.locationSet) {
            cancelPrayerAlarms(ctx, am)
        } else {
            for (dayOff in 0..2) {
                val date = java.time.LocalDate.now().plusDays(dayOff.toLong())
                for (p in PrayerEngine.FIVE) {
                    val d = PrayerEngine.timesFor(prefs, date)[p] ?: continue
                    val t = PrayerEngine.dateWithOffset(prefs, p, d).time
                    if (t <= now) continue
                    val i = Intent(ctx, AdhanReceiver::class.java).apply {
                        putExtra(EXTRA_PRAYER, p); putExtra(EXTRA_KIND, "adhan")
                    }
                    val pi = PendingIntent.getBroadcast(ctx, reqCode(p, dayOff, false), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    // منبّه الصلاة: دقيق لو الصلاحية ممنوحة، وتقريبي غير كده — مش صامت.
                    AlarmGuard.set(ctx, am, t, pi, "أذان «$p» +$dayOff يوم")
                    if (prefs.preReminderMin > 0) {
                        val rt = t - prefs.preReminderMin * 60_000L
                        if (rt > now) {
                            val ri = Intent(ctx, AdhanReceiver::class.java).apply {
                                putExtra(EXTRA_PRAYER, p); putExtra(EXTRA_KIND, "reminder")
                            }
                            val rpi = PendingIntent.getBroadcast(ctx, reqCode(p, dayOff, true), ri, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                            AlarmGuard.set(ctx, am, rt, rpi, "تذكير قبل أذان «$p»")
                        }
                    }
                    // «باقٍ على خروج الوقت»: قبل نهاية نافذة الصلاة بـEXIT_WARN_MIN دقيقة.
                    val end = windowEnd(prefs, date, p)
                    val warnAt = if (end > 0) end - EXIT_WARN_MIN * 60_000L else 0L
                    if (warnAt > now) {
                        val ei = Intent(ctx, AdhanReceiver::class.java).apply {
                            putExtra(EXTRA_PRAYER, p); putExtra(EXTRA_KIND, KIND_EXIT)
                            putExtra(EXTRA_WINDOW_END, end)
                        }
                        val epi = PendingIntent.getBroadcast(
                            ctx, reqCodeExit(p, dayOff), ei,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        AlarmGuard.set(ctx, am, warnAt, epi, "خروج وقت «$p» +$dayOff يوم")
                    }
                }
            }
            scheduleNahy(ctx, prefs, am, now)
        }
        scheduleAdhkarReminders(ctx, prefs, am, now)
        scheduleKanzReminder(ctx, prefs, am, now)
        scheduleHifzReminder(ctx, prefs, am, now)
        PrayerPlus.schedule(ctx, prefs, now)
        scheduleTodos(ctx, am, now)
        scheduleMeds(ctx, am, now)
        try { com.daftari.app.tools.ToolsScheduler.schedule(ctx, now) } catch (e: Throwable) { CrashGuard.log(e) }
        NextPrayerWidget.refresh(ctx)
    }

    /**
     * يلغي منبّهات الصلاة المجدولة (أذان + تذكير قبل الأذان) لأيام الجدولة الثلاثة.
     *
     * `FLAG_NO_CREATE` عن قصد: بنلغي الـPendingIntent الموجود، وما بنعملش واحد جديد لمجرد
     * إننا نلغيه. الـIntent بلا extras كفاية للمطابقة — المطابقة على المكوّن ورقم الطلب،
     * والـextras مش جزء منها.
     */
    private fun cancelPrayerAlarms(ctx: Context, am: AlarmManager) {
        val bare = Intent(ctx, AdhanReceiver::class.java)
        for (dayOff in 0..2) for (p in PrayerEngine.FIVE) for (reminder in booleanArrayOf(false, true)) {
            val pi = PendingIntent.getBroadcast(
                ctx, reqCode(p, dayOff, reminder), bare,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: continue
            am.cancel(pi)
        }
        // منبّهات «خروج الوقت» برضه بتتلغي مع منبّهات الصلاة.
        for (dayOff in 0..2) for (p in PrayerEngine.FIVE) {
            val pi = PendingIntent.getBroadcast(
                ctx, reqCodeExit(p, dayOff), bare,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: continue
            am.cancel(pi)
        }
    }

    /**
     * إشعارات أوقات النهي (الفجر→الشروق، الاستواء، العصر→المغرب).
     * تُجدول في النواة نفسها مع الأذان، لا في شاشة العرض، فلو الواجهة تعطلت تبقى تعمل.
     * تحترم ساعات الهدوء، وتُعاد جدولتها تلقائيًا عند تغيير التوقيت أو المنطقة الزمنية.
     */
    fun scheduleNahy(ctx: Context, prefs: Prefs, am: AlarmManager, now: Long) {
        if (!prefs.nahyMaster) return
        val on = mapOf(
            NAHY_FAJR to prefs.nahyFajr,
            NAHY_ISTIWA to prefs.nahyIstiwa,
            NAHY_ASR to prefs.nahyAsr
        )
        for (dayOff in 0..2) {
            val date = java.time.LocalDate.now().plusDays(dayOff.toLong())
            val t = PrayerEngine.timesFor(prefs, date)
            val fajr = t["الفجر"] ?: continue
            val sunrise = t["الشروق"] ?: continue
            val dhuhr = t["الظهر"] ?: continue
            val asr = t["العصر"] ?: continue
            val maghrib = t["المغرب"] ?: continue
            val windows = listOf(
                Triple(NAHY_FAJR, fajr.time, sunrise.time),
                Triple(NAHY_ISTIWA, dhuhr.time - 5 * 60_000L, dhuhr.time),
                Triple(NAHY_ASR, asr.time, maghrib.time)
            )
            for ((id, start, end) in windows) {
                if (on[id] != true) continue
                if (start <= now) continue
                val mins = minutesOf(start)
                if (com.daftari.app.prayer.PrayerPlus.inQuiet(mins, prefs.quietFrom, prefs.quietTo)) continue
                val i = Intent(ctx, AdhanReceiver::class.java).apply {
                    putExtra(EXTRA_PRAYER, id); putExtra(EXTRA_KIND, KIND_NAHY)
                    putExtra(EXTRA_NAHY_START, start); putExtra(EXTRA_NAHY_END, end)
                }
                val pi = PendingIntent.getBroadcast(ctx, reqCodeNahy(id, dayOff), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                AlarmGuard.set(ctx, am, start, pi, "وقت نهي «$id»")
            }
        }
    }

    private fun minutesOf(ms: Long): Int {
        val c = java.util.Calendar.getInstance(); c.timeInMillis = ms
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
    }

    private fun reqCodeNahy(id: String, dayOff: Int): Int = 300_000 + id.hashCode().and(0xFF) * 10 + dayOff

    fun scheduleTodos(ctx: Context, am: AlarmManager = ctx.getSystemService(AlarmManager::class.java), now: Long = System.currentTimeMillis()) {
        com.daftari.app.data.TodoStore.all(ctx).forEach { t ->
            if (t.done || t.dueMin < 0 || t.dueDate.isEmpty()) return@forEach
            val at = com.daftari.app.data.TodoStore.dueMillis(t) ?: return@forEach
            if (at <= now) return@forEach
            val i = Intent(ctx, AdhanReceiver::class.java).apply {
                putExtra(EXTRA_PRAYER, t.title); putExtra(EXTRA_KIND, "todo")
            }
            val pi = PendingIntent.getBroadcast(ctx, 1_000_000 + (t.id.hashCode() and 0xFFFFF), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            AlarmGuard.set(ctx, am, at, pi, "مهمة")
        }
    }

    fun cancelTodo(ctx: Context, id: String) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 1_000_000 + (id.hashCode() and 0xFFFFF), Intent(ctx, AdhanReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
    }

    private fun scheduleAdhkarReminders(ctx: Context, prefs: Prefs, am: AlarmManager, now: Long) {
        listOf("morning" to prefs.morningRem, "evening" to prefs.eveningRem).forEach { (which, mins) ->
            if (mins < 0) return@forEach
            for (dayOff in 0..2) {
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, dayOff)
                cal.set(java.util.Calendar.HOUR_OF_DAY, mins / 60); cal.set(java.util.Calendar.MINUTE, mins % 60)
                cal.set(java.util.Calendar.SECOND, 0)
                if (cal.timeInMillis <= now) continue
                val i = Intent(ctx, AdhanReceiver::class.java).apply {
                    putExtra(EXTRA_PRAYER, if (which == "morning") "أذكار الصباح" else "أذكار المساء")
                    putExtra(EXTRA_KIND, "adhkar")
                }
                val pi = PendingIntent.getBroadcast(ctx, 900000 + dayOff * 2 + (if (which == "morning") 0 else 1), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                AlarmGuard.set(ctx, am, cal.timeInMillis, pi, "تذكير يومي")
            }
        }
    }

    /** تذكير ورد «الكنز» اليومي: وقت واحد يختاره المستخدم، ويتجدول ٣ أيام قدام ويتجدد مع كل إعادة جدولة. */
    private fun scheduleKanzReminder(ctx: Context, prefs: Prefs, am: AlarmManager, now: Long) {
        val mins = prefs.kanzReminderMin
        if (!com.daftari.app.tools.KanzReminder.valid(mins)) return
        for (dayOff in 0..2) {
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_YEAR, dayOff)
            cal.set(java.util.Calendar.HOUR_OF_DAY, mins / 60); cal.set(java.util.Calendar.MINUTE, mins % 60)
            cal.set(java.util.Calendar.SECOND, 0); cal.set(java.util.Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= now) continue
            val i = Intent(ctx, AdhanReceiver::class.java).apply {
                putExtra(EXTRA_PRAYER, "الكنز"); putExtra(EXTRA_KIND, "kanz")
            }
            val pi = PendingIntent.getBroadcast(ctx, 950000 + dayOff, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            AlarmGuard.set(ctx, am, cal.timeInMillis, pi, "تذكير يومي")
        }
    }

    /** تذكير التحفيظ اليومي: يُجدول ثلاثة أيام قادمة، بنفس أسلوب تذكير الكنز */
    private fun scheduleHifzReminder(ctx: Context, prefs: Prefs, am: AlarmManager, now: Long) {
        val mins = prefs.hifzRem
        if (mins < 0 || mins > 24 * 60) return
        for (dayOff in 0..2) {
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_YEAR, dayOff)
            cal.set(java.util.Calendar.HOUR_OF_DAY, mins / 60); cal.set(java.util.Calendar.MINUTE, mins % 60)
            cal.set(java.util.Calendar.SECOND, 0); cal.set(java.util.Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= now) continue
            val i = Intent(ctx, AdhanReceiver::class.java).apply { putExtra(EXTRA_PRAYER, "التحفيظ"); putExtra(EXTRA_KIND, "hifz") }
            val pi = PendingIntent.getBroadcast(ctx, 960000 + dayOff, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            AlarmGuard.set(ctx, am, cal.timeInMillis, pi, "تذكير يومي")
        }
    }

    /**
     * نهاية نافذة الصلاة = بداية الصلاة اللي بعدها.
     * الفجر→الشروق · الظهر→العصر · العصر→المغرب · المغرب→العشاء · العشاء→فجر الغد.
     */
    fun windowEnd(prefs: Prefs, date: java.time.LocalDate, p: String): Long {
        val next = when (p) {
            "الفجر" -> "الشروق"; "الظهر" -> "العصر"; "العصر" -> "المغرب"; "المغرب" -> "العشاء"
            "العشاء" -> "الفجر"; else -> return 0L
        }
        val d = if (p == "العشاء") date.plusDays(1) else date
        val t = PrayerEngine.timesFor(prefs, d)[next] ?: return 0L
        return PrayerEngine.dateWithOffset(prefs, next, t).time
    }

    private fun reqCodeExit(prayer: String, dayOff: Int): Int =
        400_000 + (prayer.hashCode() and 0xFFFF) * 10 + dayOff

    private fun reqCode(prayer: String, dayOff: Int, reminder: Boolean): Int {
        return (prayer.hashCode() and 0xFFFF) * 10 + dayOff * 2 + (if (reminder) 1 else 0)
    }

    // ------------------------------------------------------------------ الدواء

    /** صف جرعة واحدة. الهوية المخزّنة (`id`) هي اللي بتحدد رقم الطلب، مش نص الاسم. */
    data class MedRow(val id: String, val name: String, val time: String)

    /**
     * يقرا جرعات الدواء من مخزن P12 ويهاجر الصيغة القديمة.
     *
     * القديمة: `name|time` (بلا هوية) · الجديدة: `id|name|time`.
     * الترحيل بيحصل مرة واحدة عند أول قراءة، والصفوف القديمة بتاخد هوية مشتقة من نصها
     * (ثابتة، مش بتتغير بين قراءة وقراءة). مفيش صف بيضيع ومفيش ترتيب بيتغيّر.
     */
    fun meds(ctx: Context): MutableList<MedRow> {
        val store = com.daftari.app.blk2.pray.PStore(ctx)
        val out = ArrayList<MedRow>()
        var migrated = false
        for (raw in store.list("meds")) {
            val parts = raw.split("|")
            when {
                parts.size >= 3 -> {
                    val id = parts[0].ifBlank { legacyMedId(parts[1], parts[2]) }
                    if (parts[0].isBlank()) migrated = true
                    out.add(MedRow(id, parts[1], parts[2]))
                }
                parts.size == 2 -> { out.add(MedRow(legacyMedId(parts[0], parts[1]), parts[0], parts[1])); migrated = true }
                parts.size == 1 && parts[0].isNotBlank() -> { out.add(MedRow(legacyMedId(parts[0], ""), parts[0], "")); migrated = true }
            }
        }
        if (migrated) saveMeds(ctx, out)
        return out
    }

    fun saveMeds(ctx: Context, rows: List<MedRow>) {
        com.daftari.app.blk2.pray.PStore(ctx).saveList("meds", rows.map { it.id + "|" + it.name + "|" + it.time })
    }

    /** هوية جديدة لجرعة. مش hash للنص: جرعتين بنفس الاسم والوقت لازم يبقى لهم رقمين طلب مختلفين. */
    fun newMedId(): String = "m" + System.currentTimeMillis().toString(36) + "-" + (Math.random() * 100000).toInt()

    private fun legacyMedId(name: String, time: String): String =
        "m0-" + Integer.toHexString((name + "|" + time).hashCode())

    fun validMedTime(t: String): Boolean = try {
        val p = t.split(":")
        p.size == 2 && p[0].toInt() in 0..23 && p[1].toInt() in 0..59
    } catch (e: Throwable) { false }

    /**
     * يجدول تنبيه كل جرعة للأيام الثلاثة الجاية — نفس قالب scheduleTodos.
     * الوقت اللي فات النهارده بيتخطى (الجرعة بتبدأ بكره)، وده مقصود ومعلن في الشاشة.
     * الجدولة كلها بتمر بـAlarmGuard: دقيق لو الصلاحية ممنوحة، وتقريبي غير كده — مش صامت.
     */
    fun scheduleMeds(ctx: Context, am: AlarmManager? = ctx.getSystemService(AlarmManager::class.java), now: Long = System.currentTimeMillis()) {
        for (row in meds(ctx)) {
            if (!validMedTime(row.time)) continue
            val hh = row.time.substringBefore(":").toIntOrNull() ?: continue
            val mm = row.time.substringAfter(":").toIntOrNull() ?: continue
            for (dayOff in 0..2) {
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, dayOff)
                cal.set(java.util.Calendar.HOUR_OF_DAY, hh)
                cal.set(java.util.Calendar.MINUTE, mm)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                if (cal.timeInMillis <= now) continue
                val i = Intent(ctx, AdhanReceiver::class.java).apply {
                    putExtra(EXTRA_PRAYER, row.name); putExtra(EXTRA_KIND, KIND_MED)
                    putExtra(EXTRA_MED_ID, row.id); putExtra(EXTRA_MED_TIME, row.time)
                }
                val pi = PendingIntent.getBroadcast(ctx, reqCodeMed(row.id, dayOff), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                AlarmGuard.set(ctx, am, cal.timeInMillis, pi, "جرعة «" + row.name + "»")
            }
        }
    }

    /** يلغي منبّهات جرعة واحدة. FLAG_NO_CREATE: بيلغي الموجود، مش بيعمل واحد جديد عشان يلغيه. */
    fun cancelMed(ctx: Context, id: String) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val bare = Intent(ctx, AdhanReceiver::class.java)
        for (dayOff in 0..2) {
            val pi = PendingIntent.getBroadcast(ctx, reqCodeMed(id, dayOff), bare,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: continue
            try { am.cancel(pi) } catch (e: Throwable) { CrashGuard.log(e) }
        }
    }

    private fun reqCodeMed(id: String, dayOff: Int): Int =
        MED_REQ_BASE + (id.hashCode() and 0x3FFFF) * 4 + dayOff

}
