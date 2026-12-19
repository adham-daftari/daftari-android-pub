package com.daftari.app.quran

import android.content.Context
import com.daftari.app.data.Prefs
import org.json.JSONArray

/** علامات مراجعة على آيات (محلية على الجهاز، تدخل في النسخ الاحتياطي). */
object AyahMarks {
    fun list(ctx: Context): List<Pair<Int, Int>> = try {
        val a = JSONArray(Prefs(ctx).ayahMarksJson)
        (0 until a.length()).map { val r = a.getJSONArray(it); r.getInt(0) to r.getInt(1) }
    } catch (e: Exception) { emptyList() }
    fun has(ctx: Context, s: Int, a: Int) = list(ctx).contains(s to a)
    private fun save(ctx: Context, l: List<Pair<Int, Int>>) {
        val arr = JSONArray(); l.forEach { arr.put(JSONArray().put(it.first).put(it.second)) }
        Prefs(ctx).ayahMarksJson = arr.toString()
    }
    /** يقلب الحالة ويرجع الحالة الجديدة (true = معلَّمة) */
    fun toggle(ctx: Context, s: Int, a: Int): Boolean {
        val l = list(ctx)
        return if (l.contains(s to a)) { save(ctx, l - (s to a)); false } else { save(ctx, l + (s to a)); true }
    }
}
