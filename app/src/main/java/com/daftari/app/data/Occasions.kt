package com.daftari.app.data

import android.content.Context
import com.daftari.app.U
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * ITM-0212 — مناسبات شخصية بالتاريخ الهجري.
 *
 * المستخدم بيسجّل مناسبة بتاريخها الهجري (يوم/شهر) وبتتكرر كل سنة هجرية، والتحويل
 * للتاريخ الميلادي بيتم بالحساب نفسه اللي التطبيق بيستخدمه في كل مكان
 * (`U.hijriFields`، ومعاه تصحيح الهلال اللي المستخدم بيختاره).
 *
 * المناسبات الثابتة اللي في شاشة الهجري مالهاش علاقة بالملف ده: دي بتفضل زي ما هي،
 * ومناسبات المستخدم بتتضاف فوقها.
 */
object Occasions {

    data class Occasion(val id: String, val name: String, val hDay: Int, val hMonth: Int)

    private const val SP = "daftari_occasions"
    private const val KEY = "items"

    /** يوم ١..٣٠ وشهر ١..١٢. الشهور الهجرية ٢٩ أو ٣٠، فـ٣٠ مسموح كإدخال والباقي بيتحسب. */
    fun valid(hDay: Int, hMonth: Int): Boolean = hDay in 1..30 && hMonth in 1..12

    fun list(ctx: Context): List<Occasion> {
        return try {
            val raw = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(KEY, null)
            if (raw == null) return emptyList()
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                Occasion(id, o.optString("name"), o.optInt("day"), o.optInt("month"))
            }
        } catch (e: Throwable) { emptyList() }
    }

    private fun save(ctx: Context, items: List<Occasion>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("day", it.hDay).put("month", it.hMonth)) }
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
    }

    /** يضيف مناسبة. بيرجع null لو الاسم فاضي أو التاريخ بره الحدود — مش بيسجّل نص ناقص. */
    fun add(ctx: Context, name: String, hDay: Int, hMonth: Int): Occasion? {
        val n = name.trim()
        if (n.isEmpty() || !valid(hDay, hMonth)) return null
        val o = Occasion(UUID.randomUUID().toString(), n, hDay, hMonth)
        save(ctx, list(ctx) + o)
        return o
    }

    fun remove(ctx: Context, id: String) { save(ctx, list(ctx).filterNot { it.id == id }) }

    /**
     * أول يوم ميلادي جاي بيوافق (يوم/شهر) هجري معيّن.
     * بحث يوم بيوم لحد ٤٠٠ يوم (سنة هجرية ٣٥٤ يوم، فـ٤٠٠ سقف آمن)، وبيرجع null لو
     * التاريخ مش موجود أصلًا (زي ٣٠ في شهر بيبقى ٢٩ دايمًا).
     */
    fun nextDate(o: Occasion, from: LocalDate = LocalDate.now()): LocalDate? {
        if (!valid(o.hDay, o.hMonth)) return null
        var d = from
        var i = 0
        while (i <= 400) {
            val f = U.hijriFields(d)
            if (f.second == o.hMonth && f.third == o.hDay) return d
            d = d.plusDays(1); i++
        }
        return null
    }

    /** كام يوم باقي على المناسبة (٠ لو النهارده). */
    fun daysUntil(o: Occasion, from: LocalDate = LocalDate.now()): Long? =
        nextDate(o, from)?.let { java.time.temporal.ChronoUnit.DAYS.between(from, it) }
}
