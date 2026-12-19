package com.daftari.app.build.pray

import android.content.Context
import android.content.SharedPreferences
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/**
 * عدة باب الصلاة: مخزن مستقل + حساب نوافذ الصلاة من محرك التطبيق نفسه.
 *
 * **قاعدة المخزن:** ملف إعدادات خاص (`daftari_pray`) بمفاتيح بادئتها `p_`، فمافيش أي
 * تعديل على `Prefs` المشترك ولا على مخزن باب تاني. أي مفتاح هنا ليه كاتب وقارئ في نفس
 * الملف اللي بيستخدمه — مفيش مفتاح «محفوظ» ومفيش شاشة بتقراه.
 *
 * **قاعدة الأوقات:** كل وقت صلاة بيتحسب من `PrayerEngine` (نفس المحرك اللي بيشغّل الأذان)،
 * بفروق الأذان اللي المستخدم ظبّطها. مفيش وقت مكتوب في الكود.
 */
object PK {
    /**
     * مفاتيح الصلوات الخمس **من المصدر نفسه** (`PrayerEngine.FIVE`)، مش مكتوبة هنا.
     * أي خريطة بتتقرا بمفتاح نصي لازم مفتاحها ييجي من التعريف بتاعه — الغلط في حرف
     * ما بيطلعش في الكومبايل، بيطلع شاشة فاضية.
     */
    val FIVE: List<String> get() = com.daftari.app.prayer.PrayerEngine.FIVE

    /** «الشروق» مش من الصلوات الخمس، بس موجود في خريطة المواقيت — بناخده من نفس المصدر. */
    val SHURUQ: String get() = com.daftari.app.prayer.PrayerEngine.PRAYERS.getOrElse(1) { "الشروق" }
    val SUNAN = listOf(
        "سنة الفجر" to "الفجر", "سنة الظهر" to "الظهر", "سنة العصر" to "العصر",
        "سنة المغرب" to "المغرب", "سنة العشاء" to "العشاء"
    )

    private fun sp(c: Context): SharedPreferences = c.getSharedPreferences("daftari_pray", Context.MODE_PRIVATE)

    fun s(c: Context, k: String, d: String = ""): String = sp(c).getString("p_" + k, d) ?: d
    fun set(c: Context, k: String, v: String) { sp(c).edit().putString("p_" + k, v).apply() }
    fun i(c: Context, k: String, d: Int = 0): Int = sp(c).getInt("p_" + k, d)
    fun setI(c: Context, k: String, v: Int) { sp(c).edit().putInt("p_" + k, v).apply() }
    fun b(c: Context, k: String, d: Boolean = false): Boolean = sp(c).getBoolean("p_" + k, d)
    fun setB(c: Context, k: String, v: Boolean) { sp(c).edit().putBoolean("p_" + k, v).apply() }

    fun rows(c: Context, k: String): MutableList<JSONObject> {
        val out = ArrayList<JSONObject>()
        try {
            val a = JSONArray(sp(c).getString("p_" + k, "[]"))
            for (n in 0 until a.length()) a.optJSONObject(n)?.let { out.add(it) }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
    }

    fun saveRows(c: Context, k: String, l: List<JSONObject>) {
        val a = JSONArray()
        l.forEach { a.put(it) }
        sp(c).edit().putString("p_" + k, a.toString()).apply()
    }

    fun addRow(c: Context, k: String, o: JSONObject): JSONObject {
        if (!o.has("id")) o.put("id", "r" + System.currentTimeMillis().toString(36) + (Math.random() * 1000).toInt())
        val l = rows(c, k)
        l.add(o)
        saveRows(c, k, l)
        return o
    }

    fun updateRow(c: Context, k: String, id: String, f: (JSONObject) -> Unit) {
        val l = rows(c, k)
        l.firstOrNull { it.optString("id") == id }?.let(f)
        saveRows(c, k, l)
    }

    fun dropRow(c: Context, k: String, id: String) {
        saveRows(c, k, rows(c, k).filter { it.optString("id") != id })
    }

    fun ar(c: Context): Boolean = Prefs(c).arabicDigits
    /** رقم بواجهة المستخدم: الافتراضي غربي، والهندي لو المستخدم اختاره. */
    fun n(c: Context, v: Int): String = U.digits(v.toString(), ar(c))
    fun ns(c: Context, s: String): String = U.digits(s, ar(c))

    /** نافذة الصلاة: (بداية، نهاية) بالميلي ثانية. النهاية = وقت الصلاة اللي بعدها. */
    fun window(c: Context, p: String, date: LocalDate): Pair<Long, Long>? {
        val prefs = Prefs(c)
        val t = PrayerEngine.timesFor(prefs, date)
        val startD = t[p] ?: return null
        val start = PrayerEngine.dateWithOffset(prefs, p, startD).time
        // النهاية = الصلاة اللي بعدها. الفجر بينتهي بالشروق، والعشاء بفجر الغد.
        val fajr = PrayerEngine.FIVE[0]; val dhuhr = PrayerEngine.FIVE[1]; val asr = PrayerEngine.FIVE[2]
        val maghrib = PrayerEngine.FIVE[3]; val isha = PrayerEngine.FIVE[4]
        val nextName = when (p) {
            fajr -> SHURUQ
            dhuhr -> asr
            asr -> maghrib
            maghrib -> isha
            else -> fajr
        }
        val nextDate = if (p == isha) date.plusDays(1) else date
        val endD = PrayerEngine.timesFor(prefs, nextDate)[nextName] ?: return null
        val end = PrayerEngine.dateWithOffset(prefs, nextName, endD).time
        return start to end
    }

    fun time(c: Context, ms: Long): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(PrayerEngine.zoneOf(Prefs(c))))
        cal.timeInMillis = ms
        return U.digits(String.format(Locale.ROOT, "%02d:%02d",
            cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE)), ar(c))
    }

    fun minutes(c: Context, ms: Long): Int {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(PrayerEngine.zoneOf(Prefs(c))))
        cal.timeInMillis = ms
        return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    }

    /** «٣ س ٢٠ د» — مدة مقروءة، بلا سالب. */
    fun dur(c: Context, mins: Int): String {
        val m = Math.abs(mins)
        val h = m / 60
        val r = m % 60
        return when {
            h == 0 -> n(c, r) + " دقيقة"
            r == 0 -> n(c, h) + " ساعة"
            else -> n(c, h) + " س " + n(c, r) + " د"
        }
    }

    /**
     * حالة صلاة في يوم من سجل المستخدم:
     * time = سجّلها جوّه وقتها · late = سجّلها بعد خروج الوقت · missed = خرج الوقت وما سجّلهاش
     * · open = وقتها لسه ما خرجش · paused = يوم موقوف (عذر مسجّل) فما بتتحسبش.
     */
    fun statusOf(c: Context, p: String, date: LocalDate, log: List<JSONObject>): String {
        if (paused(c, date)) return "paused"
        val row = log.firstOrNull { it.optString("d") == date.toString() && it.optString("p") == p }
        val w = window(c, p, date)
        if (row != null) {
            val at = row.optLong("t", 0L)
            val end = w?.second ?: 0L
            return if (end > 0L && at > end) "late" else "time"
        }
        val end = w?.second ?: return "open"
        return if (System.currentTimeMillis() > end) "missed" else "open"
    }

    /** أيام موقوفة (مرض · عذر · وضع خاص): مش بتتحسب فائتة ولا بتكسر السلسلة. */
    fun paused(c: Context, date: LocalDate): Boolean = rows(c, "pausedays").any {
        val from = it.optString("from")
        val to = it.optString("to").ifBlank { from }
        try {
            val d = date.toString()
            d >= from && d <= to
        } catch (e: Throwable) { false }
    }

    // ---- مكوّنات تخطيط مشتركة ----
    // B2 فيه كروت وصفوف وأزرار، بس مافيهوش صف أفقي ولا فاصل ولا جدول؛ الحاجات دي
    // بتتبني هنا بنفس ألوان B2، فمافيش كود تصميم جديد ولا كيت تاني.

    fun hrow(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

    fun addW(parent: LinearLayout, v: View, weight: Float, gap: Int = 8) {
        parent.addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
            marginStart = B2.dp(parent.context, gap)
        })
    }

    fun hr(c: Context, card: LinearLayout, top: Int = 6, bottom: Int = 6) {
        card.addView(View(c).apply {
            setBackgroundColor(B2.CARD_EDGE)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, B2.dp(c, 1)).apply {
                topMargin = B2.dp(c, top)
                bottomMargin = B2.dp(c, bottom)
            }
        })
    }

    fun tableHead(c: Context, card: LinearLayout, cols: List<String>) {
        val r = hrow(c).apply { setPadding(0, B2.dp(c, 8), 0, B2.dp(c, 6)) }
        cols.forEachIndexed { i, s ->
            r.addView(B2.t(c, s, 11f, B2.MUTED, bold = true, center = i != 0), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (i == 0) 1.6f else 1f))
        }
        card.addView(r)
        hr(c, card, 0, 4)
    }

    fun tableRow(c: Context, card: LinearLayout, cells: List<String>, bold: Boolean = false) {
        val r = hrow(c).apply { setPadding(0, B2.dp(c, 7), 0, B2.dp(c, 7)) }
        cells.forEachIndexed { i, s ->
            r.addView(B2.t(c, s, if (i == 0) 13f else 12.5f, B2.INK, bold = bold || i == 0, center = i != 0),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (i == 0) 1.6f else 1f))
        }
        card.addView(r)
        hr(c, card, 0, 0)
    }
}
