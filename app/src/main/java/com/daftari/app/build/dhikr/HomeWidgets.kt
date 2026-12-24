package com.daftari.app.build.dhikr

import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.FastLog
import com.daftari.app.data.Prefs
import com.daftari.app.data.SabhaLog
import com.daftari.app.prayer.PrayerEngine
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * DHIKR-01 — نظام Widgets داخلي بأحجام وترتيب.
 *
 * **اللي بيعمله:** وحدات صغيرة جوه التطبيق (مش ودجتس أندرويد — الودجت النظامي الوحيد
 * الموجود هو `NextPrayerWidget`)، لكل وحدة **حجم** (عمود أو عمودين) و**ترتيب**، والمستخدم
 * بيضيف ويشيل ويكبّر ويحرّك. الترتيب والأحجام بيتحفظوا، والشاشة بتعرضهم شبكة حقيقية.
 *
 * **قاعدة الأرقام:** كل قيمة معروضة بتتقرا من مصدرها وقت الرسم —
 * `PrayerEngine.nextPrayer` · `SabhaLog.today` · `FastLog.has`. مفيش رقم مكتوب في الكود
 * ومفيش وحدة بتعرض «—» من غير ما تقول السبب.
 *
 * **المخزن:** `SharedPreferences("daftari_home_widgets")` → `list_v1` = مصفوفة
 * `[{id, span}]` بالترتيب.
 */
object HomeWidgets {

    private const val SP = "daftari_home_widgets"
    private const val KEY = "list_v1"

    /** نوع وحدة: مُعرِّف، اسم للمستخدم، والأحجام المسموحة (عدد الأعمدة). */
    data class Type(val id: String, val label: String, val spans: List<Int>)

    val TYPES = listOf(
        Type("prayer", "الصلاة الجاية", listOf(1, 2)),
        Type("sabha", "تسبيح النهاردة", listOf(1, 2)),
        Type("fast", "صيام النهاردة", listOf(1, 2))
    )

    fun typeOf(id: String): Type? = TYPES.firstOrNull { it.id == id }

    fun load(ctx: Context): MutableList<JSONObject> {
        val out = ArrayList<JSONObject>()
        try {
            val a = JSONArray(ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]")
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(it) }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
    }

    fun save(ctx: Context, list: List<JSONObject>) {
        try {
            val a = JSONArray()
            list.forEach { a.put(it) }
            ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** بيضيف وحدة مرة واحدة بس — التكرار بيلخبط الترتيب من غير فايدة. */
    fun add(ctx: Context, id: String): Boolean {
        if (typeOf(id) == null) return false
        val l = load(ctx)
        if (l.any { it.optString("id") == id }) return false
        l.add(JSONObject().put("id", id).put("span", 1))
        save(ctx, l)
        return true
    }

    fun removeAt(ctx: Context, index: Int) {
        val l = load(ctx)
        if (index !in l.indices) return
        l.removeAt(index)
        save(ctx, l)
    }

    /** [delta] = -1 لفوق، +1 لتحت. بيرجّع false لو الحركة مش ممكنة. */
    fun move(ctx: Context, index: Int, delta: Int): Boolean {
        val l = load(ctx)
        val to = index + delta
        if (index !in l.indices || to !in l.indices) return false
        val item = l.removeAt(index)
        l.add(to, item)
        save(ctx, l)
        return true
    }

    fun setSpan(ctx: Context, index: Int, span: Int): Boolean {
        val l = load(ctx)
        if (index !in l.indices) return false
        val t = typeOf(l[index].optString("id")) ?: return false
        if (span !in t.spans) return false
        l[index].put("span", span)
        save(ctx, l)
        return true
    }

    /** عنوان الوحدة — من السجل مش من الشاشة. */
    fun title(id: String): String = typeOf(id)?.label ?: "وحدة"

    /** القيمة الحقيقية دلوقتي. */
    fun value(ctx: Context, id: String): String = try {
        when (id) {
            "prayer" -> {
                val n = PrayerEngine.nextPrayer(Prefs(ctx))
                if (n == null) "—" else n.first + " " + PrayerEngine.fmt(Prefs(ctx), n.first, n.second)
            }
            "sabha" -> U.digits(SabhaLog(ctx).today().toString())
            "fast" -> if (FastLog.has(ctx, LocalDate.now().toString())) "مسجّل" else "مش مسجّل"
            else -> "—"
        }
    } catch (e: Throwable) { CrashGuard.log(e); "—" }

    /** سطر توضيحي تحت القيمة — بيقول السبب لما القيمة مش متاحة. */
    fun sub(ctx: Context, id: String): String = try {
        when (id) {
            "prayer" -> {
                val p = Prefs(ctx)
                if (!p.locationSet) "حدّد مدينتك من شاشة المواقيت"
                else if (PrayerEngine.nextPrayer(p) == null) "مفيش وقت محسوب النهاردة"
                else "الصلاة الجاية · " + PrayerEngine.cityLabel(p)
            }
            "sabha" -> "تسبيحة النهاردة"
            "fast" -> "صيام النهاردة — من سجل الصيام"
            else -> ""
        }
    } catch (e: Throwable) { CrashGuard.log(e); "" }
}
