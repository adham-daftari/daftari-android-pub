package com.daftari.app.hifz

import android.content.Context
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class HifzPlan(val id: String, val title: String, val suraStart: Int, val ayahStart: Int,
                    val suraEnd: Int, val ayahEnd: Int, val dailyAyahs: Int,
                    val startDate: String, var doneAyahs: Int, var active: Boolean = true)
data class ReviewItem(val id: String, val sura: Int, val ayahFrom: Int, val ayahTo: Int,
                      var stage: Int, var nextDue: String)
data class MistakeEntry(val sura: Int, val ayah: Int, var count: Int, var lastDate: String)
data class Khatma(val id: String, val name: String, val days: Int, val startDate: String, var donePages: Int)

object HifzStore {
    val REVIEW_STAGES = listOf(1, 3, 7, 14, 30) // أيام التكرار المتباعد

    private fun sp(ctx: Context) = ctx.getSharedPreferences("daftari_hifz", Context.MODE_PRIVATE)

    // ---------- خطط الحفظ ----------
    fun plans(ctx: Context): MutableList<HifzPlan> {
        val arr = JSONArray(sp(ctx).getString("plans", "[]"))
        val out = mutableListOf<HifzPlan>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(HifzPlan(o.getString("id"), o.getString("title"), o.getInt("suraStart"), o.getInt("ayahStart"),
                o.getInt("suraEnd"), o.getInt("ayahEnd"), o.getInt("dailyAyahs"), o.getString("startDate"),
                o.getInt("doneAyahs"), o.optBoolean("active", true)))
        }
        return out
    }
    fun savePlans(ctx: Context, plans: List<HifzPlan>) {
        val arr = JSONArray()
        plans.forEach { p -> arr.put(JSONObject().apply {
            put("id", p.id); put("title", p.title); put("suraStart", p.suraStart); put("ayahStart", p.ayahStart)
            put("suraEnd", p.suraEnd); put("ayahEnd", p.ayahEnd); put("dailyAyahs", p.dailyAyahs)
            put("startDate", p.startDate); put("doneAyahs", p.doneAyahs); put("active", p.active)
        }) }
        sp(ctx).edit().putString("plans", arr.toString()).apply()
    }
    /** إجمالي آيات الخطة (تقريبي عبر عدّ الآيات من قاعدة المصحف) */
    fun planTotal(ctx: Context, p: HifzPlan): Int {
        var total = 0
        for (s in p.suraStart..p.suraEnd) {
            val cnt = com.daftari.app.quran.QuranDb.ayahCount(ctx, s)
            val from = if (s == p.suraStart) p.ayahStart else 1
            val to = if (s == p.suraEnd) p.ayahEnd else cnt
            total += (to - from + 1).coerceAtLeast(0)
        }
        return total
    }

    // ---------- المراجعة ----------
    fun reviews(ctx: Context): MutableList<ReviewItem> {
        val arr = JSONArray(sp(ctx).getString("reviews", "[]"))
        val out = mutableListOf<ReviewItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(ReviewItem(o.getString("id"), o.getInt("sura"), o.getInt("from"), o.getInt("to"),
                o.getInt("stage"), o.getString("nextDue")))
        }
        return out
    }
    fun saveReviews(ctx: Context, items: List<ReviewItem>) {
        val arr = JSONArray()
        items.forEach { r -> arr.put(JSONObject().apply {
            put("id", r.id); put("sura", r.sura); put("from", r.ayahFrom); put("to", r.ayahTo)
            put("stage", r.stage); put("nextDue", r.nextDue)
        }) }
        sp(ctx).edit().putString("reviews", arr.toString()).apply()
    }
    fun dueReviews(ctx: Context, today: LocalDate): List<ReviewItem> =
        reviews(ctx).filter { !LocalDate.parse(it.nextDue).isAfter(today) }
    fun markReviewed(ctx: Context, item: ReviewItem, ok: Boolean, today: LocalDate) {
        val items = reviews(ctx)
        val it = items.find { x -> x.id == item.id } ?: return
        it.stage = if (ok) (it.stage + 1).coerceAtMost(REVIEW_STAGES.size - 1) else 0
        it.nextDue = today.plusDays(REVIEW_STAGES[it.stage].toLong()).toString()
        saveReviews(ctx, items)
    }
    fun addReview(ctx: Context, sura: Int, from: Int, to: Int, today: LocalDate) {
        val items = reviews(ctx)
        items.add(ReviewItem("r" + System.currentTimeMillis(), sura, from, to, 0,
            today.plusDays(REVIEW_STAGES[0].toLong()).toString()))
        saveReviews(ctx, items)
    }

    // ---------- الأخطاء ----------
    fun mistakes(ctx: Context): MutableList<MistakeEntry> {
        val arr = JSONArray(sp(ctx).getString("mistakes", "[]"))
        val out = mutableListOf<MistakeEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(MistakeEntry(o.getInt("sura"), o.getInt("ayah"), o.getInt("count"), o.getString("lastDate")))
        }
        return out
    }
    fun addMistake(ctx: Context, sura: Int, ayah: Int, today: LocalDate) {
        val list = mistakes(ctx)
        val e = list.find { it.sura == sura && it.ayah == ayah }
        if (e != null) { e.count += 1; e.lastDate = today.toString() }
        else list.add(MistakeEntry(sura, ayah, 1, today.toString()))
        val arr = JSONArray()
        list.forEach { m -> arr.put(JSONObject().apply {
            put("sura", m.sura); put("ayah", m.ayah); put("count", m.count); put("lastDate", m.lastDate)
        }) }
        sp(ctx).edit().putString("mistakes", arr.toString()).apply()
    }

    // ---------- الختمات ----------
    fun khatmas(ctx: Context): MutableList<Khatma> {
        val arr = JSONArray(sp(ctx).getString("khatmas", "[]"))
        val out = mutableListOf<Khatma>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Khatma(o.getString("id"), o.getString("name"), o.getInt("days"), o.getString("startDate"), o.getInt("donePages")))
        }
        return out
    }
    fun saveKhatmas(ctx: Context, ks: List<Khatma>) {
        val arr = JSONArray()
        ks.forEach { k -> arr.put(JSONObject().apply {
            put("id", k.id); put("name", k.name); put("days", k.days); put("startDate", k.startDate); put("donePages", k.donePages)
        }) }
        sp(ctx).edit().putString("khatmas", arr.toString()).apply()
    }
    /** ترحيل ختمة الإصدار الأول من Prefs لو موجودة */
    fun migrateLegacyKhatma(ctx: Context, prefs: Prefs) {
        if (sp(ctx).getBoolean("legacyMigrated", false)) return
        if (prefs.khatmaDays > 0) {
            val ks = khatmas(ctx)
            ks.add(Khatma("k1", "ختمة " + prefs.khatmaDays + " يوم", prefs.khatmaDays, (prefs.khatmaStart ?: "").ifBlank { com.daftari.app.U.today() }, prefs.khatmaDone))
            saveKhatmas(ctx, ks)
            prefs.khatmaDays = 0
        }
        sp(ctx).edit().putBoolean("legacyMigrated", true).apply()
    }
}
