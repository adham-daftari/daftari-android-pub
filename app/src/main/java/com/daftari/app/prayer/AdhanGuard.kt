package com.daftari.app.prayer

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.daftari.app.CrashGuard
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * PRAY-23 — حراسة الأذان.
 *
 * **المشكلة اللي بيحلها:** المنبّه بيضرب، و`AdhanReceiver` بيشتغل، والخدمة ممكن النظام يقتلها
 * أو الصوت يترفض — والمستخدم بيفتكر إن الأذان رنّ لأنه شاف إشعار، أو بيفوّته وهو مش داري.
 *
 * **اللي بيعمله:**
 *  - `markFired`: بيتنادى أول ما الريسيفر يستقبل الأذان — يعني «المنبّه ضرب فعلًا».
 *  - `markPlayed`: بيتنادى من `AdhanPlayService` **بعد** ما الصوت يبدأ فعلًا — يعني «الصوت اشتغل».
 *  - `late`: لو المنبّه ضرب بعد وقته بأكتر من النافذة (`WINDOW_MS` = ١٥ دقيقة) بيرجع عدد الدقايق
 *    المتأخرة، والريسيفر بيبعت **تنبيه بدل صوت متأخر** (أذان الفجر بعد ساعتين مش أذان).
 *  - `compensate`: بيتنادى مع كل `AdhanScheduler.reschedule` (إقلاع · فتح التطبيق · إعادة جدولة):
 *    لو أذان وقته عدّى في آخر ١٥ دقيقة ومفيش أثر إنه اشتغل ولا اتعلّم «تمت»، بيعوّضه **مرة واحدة**
 *    ويكتب «تعويض» بسببه.
 *  - `done`: «تمت» من الشاشة بيمنع أي تعويض لاحق لنفس الأذان.
 *
 * **قاعدة المحتوى:** مفيش نص شرعي هنا — أرقام وأوقات وحالات.
 */
object AdhanGuard {

    /** نافذة التعويض. بعدها مفيش صوت متأخر — تنبيه بس. */
    const val WINDOW_MS = 15 * 60_000L

    private const val SP = "adhan_guard"
    private const val KEY = "log_v1"

    /** سجل اليوم: مفتاح `yyyy-MM-dd|الصلاة` → `{exp, fired, played, done, comp, reason}`. */
    private fun load(ctx: Context): org.json.JSONObject = try {
        org.json.JSONObject(ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
    } catch (e: Throwable) { org.json.JSONObject() }

    private fun save(ctx: Context, o: org.json.JSONObject) {
        try { ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply() } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun rowKey(date: LocalDate, prayer: String) = date.toString() + "|" + prayer

    private fun row(o: org.json.JSONObject, date: LocalDate, prayer: String): org.json.JSONObject =
        o.optJSONObject(rowKey(date, prayer)) ?: org.json.JSONObject().also { o.put(rowKey(date, prayer), it) }

    /** وقت الأذان المتوقع لهذا اليوم من محرك المواقيت + تعديل المستخدم. */
    fun expectedMs(ctx: Context, prayer: String, date: LocalDate = LocalDate.now()): Long? {
        // ٢٤ ديسمبر ٢٠٢٦ — `return` جوه جسم تعبير مش مسموح في Kotlin (خطأ بناء من باتش
        // PRAY-23). اتحوّل لجسم بلوك بنفس المنطق بالحرف: مفيش وقت للصلاة → null، وأي
        // استثناء → null. **مفيش تغيير في السلوك.**
        return try {
            val prefs = Prefs(ctx)
            val d = PrayerEngine.timesFor(prefs, date)[prayer] ?: return null
            PrayerEngine.dateWithOffset(prefs, prayer, d).time
        } catch (e: Throwable) { null }
    }

    /**
     * «المنبّه ضرب». بيرجّع عدد الدقايق المتأخرة لو التأخير عدّى النافذة، وإلا null.
     */
    fun markFired(ctx: Context, prayer: String, now: Long): Long? {
        return try {
            val date = LocalDate.now()
            val exp = expectedMs(ctx, prayer, date)
            val o = load(ctx)
            val r = row(o, date, prayer)
            if (!r.has("exp") && exp != null) r.put("exp", exp)
            r.put("fired", now)
            save(ctx, o)
            if (exp == null) null else {
                val late = now - exp
                if (late > WINDOW_MS) late / 60_000L else null
            }
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    /** «الصوت اشتغل فعلًا» — بيتنادى من الخدمة بعد `start()`. العنوان جاي «صلاة الفجر». */
    fun markPlayed(ctx: Context, title: String) {
        try {
            val prayer = PrayerEngine.FIVE.firstOrNull { title.contains(it) } ?: return
            val o = load(ctx)
            row(o, LocalDate.now(), prayer).put("played", System.currentTimeMillis())
            save(ctx, o)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun markDone(ctx: Context, prayer: String, date: LocalDate = LocalDate.now()) {
        try {
            val o = load(ctx)
            row(o, date, prayer).put("done", System.currentTimeMillis())
            save(ctx, o)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun row(ctx: Context, prayer: String, date: LocalDate = LocalDate.now()): org.json.JSONObject? =
        try { load(ctx).optJSONObject(rowKey(date, prayer)) } catch (e: Throwable) { null }

    /** تنبيه «فات الأذان» — إشعار بلا صوت. */
    fun alertLate(ctx: Context, prayer: String, minutesLate: Long) {
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            val open = PendingIntent.getActivity(ctx, 21, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(ctx, DaftariApp.CH_REMINDER)
                .setContentTitle("فات أذان " + prayer)
                .setContentText("المنبّه ضرب متأخر " + U.digits(minutesLate.toString()) + " دقيقة — مفيش صوت متأخر بعد " + U.digits((WINDOW_MS / 60_000L).toString()) + " دقيقة. الأذان نفسه مافيش تعويض ليه.")
                .setSmallIcon(R.drawable.ic_prayer).setContentIntent(open).setAutoCancel(true)
            nm.notify(920000 + prayer.hashCode(), b.build())
            com.daftari.app.tools.T.logEvent(ctx, "adhan_late", prayer + " +" + minutesLate + "m")
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * التعويض: أذان وقته عدّى في آخر النافذة، ومفيش `played` ولا `done` ولا تعويض سابق.
     * بيعيد نفس مسار الريسيفر (صوت/إشعار/صامت زي إعداداته) — مش بيخترع صوت بديل.
     * بيرجّع عدد اللي اتعوّضوا.
     */
    fun compensate(ctx: Context): Int {
        var n = 0
        try {
            val prefs = Prefs(ctx)
            if (!prefs.locationSet) return 0
            val now = System.currentTimeMillis()
            val today = LocalDate.now()
            val o = load(ctx)
            for (prayer in PrayerEngine.FIVE) {
                val exp = expectedMs(ctx, prayer, today) ?: continue
                if (now < exp) continue                     // لسه مجاش
                if (now - exp > WINDOW_MS) continue         // فات النافذة — مفيش تعويض
                val r = o.optJSONObject(rowKey(today, prayer)) ?: org.json.JSONObject()
                if (r.has("played") || r.has("done") || r.has("comp")) continue
                r.put("comp", now)
                r.put("reason", "المنبّه ضرب والنظام قتل الخدمة أو الصوت ماشتغلش — تعويض داخل النافذة")
                o.put(rowKey(today, prayer), r)
                save(ctx, o)
                try {
                    ctx.sendBroadcast(Intent(ctx, AdhanReceiver::class.java)
                        .putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
                        .putExtra(AdhanScheduler.EXTRA_KIND, "adhan"))
                    com.daftari.app.tools.T.logEvent(ctx, "adhan_compensated", prayer)
                    n++
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return n
    }
}
