package com.daftari.app.prayer

import com.daftari.app.ui.design.AppColors
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.data.Prefs
import com.daftari.app.quran.QuranDb
import org.json.JSONObject
import java.util.Calendar
import java.util.Date

/**
 * إضافات الصلاة: تنبيه قبل الأذان (في AdhanScheduler)، عدّ تنازلي للإقامة ثم كتم اختياري، تذكير بالذكر في أوقات مسموحة،
 * شريط دائم بتقدّم أزرق نحو الصلاة التالية، تذكير الجمعة، وتذكير صيام الاثنين والخميس (مساء اليوم السابق).
 * كله محلي، بلا إنترنت وبلا أذونات خطرة؛ الكتم يحتاج «الوصول إلى سياسة الإشعارات» ويكون اختياريًا.
 */
object PrayerPlus {
    const val CH = "prayer_plus"; const val CH_BAR = "prayer_bar"
    const val K_IQAMA = "iqama"; const val K_RESTORE = "restore"; const val K_DHIKR = "dhikr"; const val K_JAMAAH = "jamaah"
    const val K_PHRASE = "phrase"; const val K_JUMUAH = "jumuah"; const val K_FAST = "fast"; const val K_BAR = "bar"
    const val NID_BAR = 6001; const val NID_PLUS = 6100

    // ---------- منطق صرف (قابل للاختبار) ----------
    /** هل الدقيقة m (من منتصف الليل) داخل ساعات الهدوء؟ تعمل عبر منتصف الليل */
    fun inQuiet(m: Int, from: Int, to: Int): Boolean = if (from == to) false else if (from < to) m in from until to else (m >= from || m < to)
    /** وقت الإقامة */
    fun iqamaAt(adhan: Long, gapMin: Int) = adhan + gapMin * 60_000L
    /** وقت الذكر التالي بعد now كل interval دقيقة، مع تخطّي ساعات الهدوء */
    fun nextDhikr(now: Long, intervalMin: Int, from: Int, to: Int): Long {
        var t = now + intervalMin.coerceAtLeast(5) * 60_000L
        var guard = 0
        while (guard++ < 400) {
            val c = Calendar.getInstance().apply { timeInMillis = t }
            val m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
            if (!inQuiet(m, from, to)) return t
            t += 5 * 60_000L
        }
        return t
    }
    /** الجمعة القادمة عند الدقيقة atMin بعد now */
    fun nextFriday(now: Long, atMin: Int): Long {
        val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, atMin / 60); set(Calendar.MINUTE, atMin % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        var n = 0
        while ((c.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY || c.timeInMillis <= now) && n++ < 8) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }
    /** مساء الأحد أو الأربعاء (قبل الاثنين والخميس) القادم عند atMin. يرجع (الوقت، اسم اليوم التالي) */
    fun nextFastEve(now: Long, atMin: Int): Pair<Long, String> {
        val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, atMin / 60); set(Calendar.MINUTE, atMin % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        var n = 0
        while (n++ < 8) {
            val d = c.get(Calendar.DAY_OF_WEEK)
            if ((d == Calendar.SUNDAY || d == Calendar.WEDNESDAY) && c.timeInMillis > now) break
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis to (if (c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) "الاثنين" else "الخميس")
    }
    /** نسبة المتبقي (٠..١٠٠٠) بين الصلاة السابقة prev والتالية next */
    fun remainingPermille(prev: Long, next: Long, now: Long): Int {
        if (next <= prev) return 0
        return (((next - now).coerceIn(0, next - prev)) * 1000 / (next - prev)).toInt()
    }

    // ---------- بنية الإشعارات ----------
    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "تذكيرات الصلاة والذكر", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "الإقامة، الذكر، الجمعة، صيام الاثنين والخميس" })
        nm.createNotificationChannel(NotificationChannel(ReminderSound.CH_Q, "تذكيرات بصوت ملفك", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); description = "نفس التذكيرات بلا نغمة الإشعار لأن ملفًا صوتيًا اخترته يعمل بدلها" })
        nm.createNotificationChannel(NotificationChannel(CH_BAR, "الوقت المتبقي للصلاة", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); setShowBadge(false) })
    }
    private fun pi(ctx: Context, kind: String, prayer: String, req: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, req, Intent(ctx, AdhanReceiver::class.java).putExtra(AdhanScheduler.EXTRA_PRAYER, prayer).putExtra(AdhanScheduler.EXTRA_KIND, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun setAlarm(ctx: Context, at: Long, p: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        AlarmGuard.set(ctx, am, at, p, "إقامة/تذكير")
    }
    private fun openPi(ctx: Context) = PendingIntent.getActivity(ctx, 61, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** يُستدعى من AdhanScheduler.reschedule: يجدول الإقامة والجمعة والصيام والذكر والشريط */
    fun schedule(ctx: Context, prefs: Prefs, now: Long) {
        try {
            channels(ctx)
            // ١٤ ديسمبر ٢٠٢٦ — نفس حارس `AdhanScheduler.reschedule`: الإقامة والجماعة بيتحسبوا من
            // المواقيت، والمواقيت من `prefs.lat/lon` اللي افتراضهم القاهرة. بلا مدينة مفيش جدولة،
            // وإلا المستخدم بره القاهرة ياخد ٢٠ منبّه إقامة وجماعة في أوقات غلط.
            if (prefs.locationSet) for (dayOff in 0..1) {
                val date = java.time.LocalDate.now().plusDays(dayOff.toLong())
                val times = PrayerEngine.timesFor(prefs, date)
                for ((pi, p) in PrayerEngine.FIVE.withIndex()) {
                    val d = times[p] ?: continue
                    val at = PrayerEngine.dateWithOffset(prefs, p, d).time
                    val iq = iqamaAt(at, prefs.iqamaGapMin)
                    if (prefs.iqamaOn && iq > now) setAlarm(ctx, iq, pi(ctx, K_IQAMA, p, 7000 + dayOff * 10 + pi))
                    val jm = iq - prefs.jamaahBeforeMin * 60_000L
                    if (prefs.jamaahOn && prefs.iqamaOn && jm > now) setAlarm(ctx, jm, pi(ctx, K_JAMAAH, p, 7200 + dayOff * 10 + pi))
                }
            }
            if (prefs.jumuahOn) setAlarm(ctx, nextFriday(now, prefs.jumuahAt), pi(ctx, K_JUMUAH, "الجمعة", 7100))
            if (prefs.fastOn) { val (t, day) = nextFastEve(now, prefs.fastAt); setAlarm(ctx, t, pi(ctx, K_FAST, day, 7101)) }
            if (prefs.dhikrOn) scheduleDhikr(ctx, prefs, now) else cancel(ctx, K_DHIKR, "ذكر", 7102)
            ReminderSound.phrases(ctx).forEachIndexed { i, ph ->
                if (ReminderSound.phraseOn(prefs, ph.id)) setAlarm(ctx, nextDhikr(now, ReminderSound.phraseInterval(prefs, ph.id), prefs.quietFrom, prefs.quietTo), pi(ctx, K_PHRASE, ph.id, 7300 + i))
                else cancel(ctx, K_PHRASE, ph.id, 7300 + i)
            }
            if (ReminderSound.phraseOn(prefs, ReminderSound.SALAWAT) && ReminderSound.alafasyOn(prefs)) ReminderSound.fetchAlafasy(ctx)
            if (prefs.barOn) updateBar(ctx) else try { ctx.getSystemService(NotificationManager::class.java).cancel(NID_BAR) } catch (e: Throwable) {}
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    private fun cancel(ctx: Context, kind: String, p: String, req: Int) { try { ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, kind, p, req)) } catch (e: Throwable) {} }
    fun scheduleDhikr(ctx: Context, prefs: Prefs, now: Long) {
        setAlarm(ctx, nextDhikr(now, prefs.dhikrIntervalMin, prefs.quietFrom, prefs.quietTo), pi(ctx, K_DHIKR, "ذكر", 7102))
    }

    /** معاينة إشعار بلا أي كتم ولا جدولة (للتجربة من الإعدادات) */
    fun preview(ctx: Context, which: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java); channels(ctx); val prefs = Prefs(ctx)
        when (which) {
            "iqama" -> post(ctx, nm, NID_PLUS + 11, "قامت الصلاة (تجربة)", "هذه معاينة فقط. لم يتغيّر وضع الصوت.")
            "dhikr" -> { val d = pickDhikr(ctx, prefs); post(ctx, nm, NID_PLUS + 12, "ذكر (تجربة)", d.first, d.second) }
            "jumuah" -> post(ctx, nm, NID_PLUS + 13, "يوم الجمعة (تجربة)", "تذكير: سورة الكهف، والإكثار من الصلاة على النبي ﷺ، والاغتسال والتبكير إلى الصلاة.")
            "fast" -> post(ctx, nm, NID_PLUS + 14, "غدًا يوم الاثنين (تجربة)", "تذكير بنيّة صيام يوم الاثنين إن أردت.")
        }
    }

    // ---------- المعالجات (تُستدعى من AdhanReceiver) ----------
    fun handle(ctx: Context, kind: String, label: String, prefs: Prefs): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        channels(ctx)
        com.daftari.app.tools.T.logEvent(ctx, "alarm", kind + ":" + label)
        when (kind) {
            K_IQAMA -> {
                val own = ReminderSound.play(ctx, "iqama")
                post(ctx, nm, NID_PLUS + 1, "قامت الصلاة: " + label, "حان وقت الإقامة. الهاتف " + (if (prefs.silenceOn && canSilence(ctx)) "سيصمت أثناء الصلاة ثم يعود لوضعه." else "على وضعه."), null, own)
                if (prefs.silenceOn) silence(ctx, prefs)
                updateBar(ctx); return true
            }
            K_RESTORE -> { restore(ctx, prefs); return true }
            K_DHIKR -> {
                if (prefs.dhikrOn) { val m = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
                    if (!inQuiet(m, prefs.quietFrom, prefs.quietTo)) { val d = pickDhikr(ctx, prefs); val own = ReminderSound.play(ctx, "dhikr"); post(ctx, nm, NID_PLUS + 2, "ذكر", d.first, d.second, own, "tasbih") }
                    scheduleDhikr(ctx, prefs, System.currentTimeMillis()) }
                return true
            }
            K_JAMAAH -> { if (prefs.jamaahOn) { val own = ReminderSound.play(ctx, "iqama"); post(ctx, nm, NID_PLUS + 6, "تجهّز لصلاة الجماعة: " + label, "الإقامة بعد نحو " + com.daftari.app.ArCount.count(prefs.jamaahBeforeMin.toLong(), "دقيقة واحدة", "دقيقتين", "دقائق", "دقيقة") + " بحساب التطبيق.", null, own) }; return true }
            K_JUMUAH -> { if (prefs.jumuahOn) { val own = ReminderSound.play(ctx, "jumuah"); post(ctx, nm, NID_PLUS + 3, "يوم الجمعة", "تذكير: سورة الكهف، والإكثار من الصلاة على النبي ﷺ، والاغتسال والتبكير إلى الصلاة. (الحديث في الغسل والتبكير: البخاري 881 في شاشة الإعدادات)", null, own, "done") }; schedule(ctx, prefs, System.currentTimeMillis()); return true }
            K_FAST -> { if (prefs.fastOn) { val own = ReminderSound.play(ctx, "fast"); post(ctx, nm, NID_PLUS + 4, "غدًا يوم " + label, "تذكير بنيّة صيام يوم " + label + " إن أردت.", null, own, "done") }; schedule(ctx, prefs, System.currentTimeMillis()); return true }
            K_PHRASE -> { handlePhrase(ctx, nm, label, prefs); return true }
            K_BAR -> { updateBar(ctx); return true }
        }
        return false
    }
    /** تذكير عبارة ذكر واحدة (label = معرّفها): نصها من القائمة الموثّقة، وللصلاة على النبي نص الآية من Tanzil */
    private fun handlePhrase(ctx: Context, nm: NotificationManager, id: String, prefs: Prefs) {
        val list = ReminderSound.phrases(ctx); val i = list.indexOfFirst { it.id == id }; if (i < 0) return
        val ph = list[i]
        if (ReminderSound.phraseOn(prefs, id)) {
            if (!ReminderSound.inQuietNow(prefs)) {
                val own = ReminderSound.play(ctx, id)
                if (ph.q != null) {
                    val t = try { QuranDb.ayahs(ctx, ph.q.first).first { it.first == ph.q.second }.second } catch (e: Throwable) { "" }
                    post(ctx, nm, NID_PLUS + 20 + i, "الصلاة على النبي ﷺ", (if (t.isNotBlank()) "﴿" + t + "﴾" else ph.text), "الأحزاب 56  •  " + ph.text + " (" + ph.ref + ")", own, "tasbih")
                } else post(ctx, nm, NID_PLUS + 20 + i, "ذكر", ph.text, ph.ref, own, "tasbih")
            }
            setAlarm(ctx, nextDhikr(System.currentTimeMillis(), ReminderSound.phraseInterval(prefs, id), prefs.quietFrom, prefs.quietTo), pi(ctx, K_PHRASE, id, 7300 + i))
        }
    }
    private fun post(ctx: Context, nm: NotificationManager, id: Int, title: String, text: String, sub: String? = null, quiet: Boolean = false, act: String? = null) {
        val ch = if (quiet) ReminderSound.CH_Q else CH
        val b = NotificationCompat.Builder(ctx, ch).setSmallIcon(R.drawable.ic_prayer).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text).also { if (sub != null) it.setSummaryText(sub) }).setContentIntent(openPi(ctx)).setAutoCancel(true)
        if (act != null) try { com.daftari.app.tools.NotifActions.add(ctx, b, id, title, (if (sub != null) text + "\n" + sub else text), act, com.daftari.app.tools.ActionReceiver.labelFor(act), ch) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try { nm.notify(id, b.build()) } catch (e: SecurityException) {}
    }
    /** نص الذكر التالي ومصدره، كلها من بيانات مضمّنة موثّقة */
    fun pickDhikr(ctx: Context, prefs: Prefs): Pair<String, String> {
        return try {
            val js = JSONObject(ctx.assets.open("dhikr.json").bufferedReader(Charsets.UTF_8).use { it.readText() }).getJSONArray("items")
            val i = prefs.dhikrIdx.mod(js.length()); prefs.dhikrIdx = i + 1
            val o = js.getJSONObject(i)
            if (o.getString("kind") == "quran") {
                var t = QuranDb.ayahs(ctx, o.getInt("s")).first { it.first == o.getInt("a") }.second
                if (o.has("from")) { val k = t.indexOf(o.getString("from")); if (k >= 0) t = t.substring(k) }
                "﴿" + t + "﴾" to o.getString("ref")
            } else o.getString("t") to o.getString("ref")
        } catch (e: Throwable) { CrashGuard.log(e); "سبحان الله وبحمده" to "" }
    }

    // ---------- الكتم ----------
    fun canSilence(ctx: Context): Boolean = try { ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted } catch (e: Throwable) { false }
    private fun silence(ctx: Context, prefs: Prefs) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!canSilence(ctx)) return
        val cur = nm.currentInterruptionFilter
        if (cur == NotificationManager.INTERRUPTION_FILTER_ALARMS || cur == NotificationManager.INTERRUPTION_FILTER_NONE) return  // المستخدم بنفسه في وضع كتم
        prefs.prevFilter = cur
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        setAlarm(ctx, System.currentTimeMillis() + prefs.silenceMin * 60_000L, pi(ctx, K_RESTORE, "استعادة", 7103))
    }
    /** يعيد الوضع السابق فقط لو كان الوضع الحالي هو الذي وضعناه (لا نمسّ تغييرًا يدويًا) */
    fun restore(ctx: Context, prefs: Prefs) {
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            val prev = prefs.prevFilter
            if (prev >= 0 && canSilence(ctx) && nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS) nm.setInterruptionFilter(prev)
            prefs.prevFilter = -1
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    // ---------- شريط الوقت المتبقي ----------
    /** (اسم الحدث، وقته، بداية الفترة) للشريط: الإقامة لو في فجوة الإقامة، وإلا الصلاة التالية */
    fun barTarget(prefs: Prefs, now: Long): Triple<String, Long, Long>? {
        val all = ArrayList<Pair<String, Long>>()
        for (dayOff in -1..1) {
            val date = java.time.LocalDate.now().plusDays(dayOff.toLong())
            val times = PrayerEngine.timesFor(prefs, date)
            for (p in PrayerEngine.FIVE) { val d = times[p] ?: continue; all.add(p to PrayerEngine.dateWithOffset(prefs, p, d).time) }
        }
        all.sortBy { it.second }
        if (prefs.iqamaOn) for ((p, t) in all) { val iq = iqamaAt(t, prefs.iqamaGapMin); if (now in t until iq) return Triple("الإقامة (" + p + ")", iq, t) }
        val next = all.firstOrNull { it.second > now } ?: return null
        val prev = all.lastOrNull { it.second <= now }?.second ?: (next.second - 6 * 3600_000L)
        return Triple("صلاة " + next.first, next.second, prev)
    }
    fun updateBar(ctx: Context) {
        try {
            val prefs = Prefs(ctx); val nm = ctx.getSystemService(NotificationManager::class.java)
            if (!prefs.barOn) { nm.cancel(NID_BAR); return }
            channels(ctx)
            val now = System.currentTimeMillis()
            val t = barTarget(prefs, now) ?: return
            val left = (t.second - now).coerceAtLeast(0)
            val min = (left / 60_000).toInt()
            val txt = (t.first + " بعد " + com.daftari.app.U.digits("${min / 60}") + " ساعة و" + com.daftari.app.U.digits("${min % 60}") + " دقيقة").replace("0 ساعة و", "").replace("0 ساعة و", "")
            // سطر الوقت المتبقي بصيغة المرجع: «9 دقيقة» تحت الساعة، والتاريخ الهجري كسطر ثانوي
            val minTxt = if (min < 60) com.daftari.app.U.digits("$min") + " دقيقة" else txt
            val hijri = com.daftari.app.U.hijri(java.time.LocalDate.now(), true)
            val at = java.util.Calendar.getInstance().apply { timeInMillis = t.second }
            val atTxt = com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", at.get(java.util.Calendar.HOUR_OF_DAY), at.get(java.util.Calendar.MINUTE)))
            val b = NotificationCompat.Builder(ctx, CH_BAR).setSmallIcon(R.drawable.ic_prayer).setContentTitle(t.first + " " + atTxt).setContentText(minTxt + " — " + txt)
                .setSubText(hijri)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(true).setWhen(t.second).setUsesChronometer(true).setChronometerCountDown(true)
                .setColor(AppColors.c_1e6fd9).setColorized(false).setProgress(1000, remainingPermille(t.third, t.second, now), false)
                .setContentIntent(openPi(ctx)).setCategory(NotificationCompat.CATEGORY_STATUS).setPriority(NotificationCompat.PRIORITY_LOW)
            try { nm.notify(NID_BAR, b.build()) } catch (e: SecurityException) {}
            // تحديث كل ٥ دقائق (العدّاد نفسه يتحرك وحده بلا إيقاظ)
            setAlarm(ctx, now + 5 * 60_000L, pi(ctx, K_BAR, "شريط", 7104))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
