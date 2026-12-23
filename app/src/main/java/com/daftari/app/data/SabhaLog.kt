package com.daftari.app.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/**
 * سجل السبحة اليومي: عدد التسبيحات في كل يوم، محفوظ على الجهاز فقط.
 * منه تُحسب: تسبيحة النهاردة، أطول سلسلة أيام، ومجموع الأسبوع.
 */
class SabhaLog(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("sabha_log", Context.MODE_PRIVATE)

    private fun read(): MutableMap<Long, Int> {
        val out = HashMap<Long, Int>()
        try {
            val raw = sp.getString("days", null) ?: return out
            val js = JSONObject(raw)
            for (k in js.keys()) out[k.toLong()] = js.optInt(k, 0)
        } catch (e: Throwable) { }
        return out
    }

    private fun write(m: Map<Long, Int>) {
        val js = JSONObject()
        // نحتفظ بآخر ٤٠٠ يوم فقط حتى لا يكبر الملف بلا داعٍ
        val cut = LocalDate.now().toEpochDay() - 400
        for ((k, v) in m) if (k >= cut && v > 0) js.put(k.toString(), v)
        sp.edit().putString("days", js.toString()).apply()
    }

    fun today(): Int = read()[LocalDate.now().toEpochDay()] ?: 0

    /** يضيف واحدة لليوم ويعيد المجموع الجديد لليوم */
    fun bump(): Int {
        val m = read()
        val k = LocalDate.now().toEpochDay()
        val v = (m[k] ?: 0) + 1
        m[k] = v
        write(m)
        return v
    }

    fun resetToday() {
        val m = read()
        m.remove(LocalDate.now().toEpochDay())
        write(m)
    }

    /** آخر ٧ أيام من الأقدم للأحدث: (اسم اليوم المختصر، العدد) */
    fun week(): List<Pair<String, Int>> {
        val m = read()
        // ٢٣ ديسمبر ٢٠٢٦ — **كل حرف كان بيشاور على يوم غلط.** الترتيب سبت→جمعة
        // (س ح ن ث ر خ ج)، و`DayOfWeek.value` بيبدأ من الاثنين = ١ … الأحد = ٧.
        // فـ`value % 7` كان بيطلع: السبت → «ج»، والأحد → «س»، والاثنين → «ح» — إزاحة
        // يوم كامل في الاتجاه الغلط، على شاشة بتعدّ عبادة. الصح: `(value + 1) % 7`.
        val names = arrayOf("س", "ح", "ن", "ث", "ر", "خ", "ج") // السبت … الجمعة
        val today = LocalDate.now()
        return (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            names[(d.dayOfWeek.value + 1) % 7] to (m[d.toEpochDay()] ?: 0)
        }
    }

    fun weekTotal(): Int = week().sumOf { it.second }

    /** أطول سلسلة أيام متتالية فيها تسبيح */
    fun longestStreak(): Int {
        val days = read().filter { it.value > 0 }.keys.sorted()
        var best = 0; var run = 0; var prev: Long? = null
        for (d in days) {
            run = if (prev != null && d == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = d
        }
        return best
    }
}
