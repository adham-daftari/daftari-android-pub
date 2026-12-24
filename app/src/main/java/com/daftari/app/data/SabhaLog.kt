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

    /**
     * آخر ٧ أيام من الأقدم للأحدث: (اسم اليوم، العدد).
     *
     * ٢٤ ديسمبر ٢٠٢٦ — **حرف واحد مش اسم يوم.** الصف كان بيعرض «س · ح · ن · ث · ر · خ · ج»
     * والمراجع وقف عنده وما فهمهوش، وده اختبار المستخدم الحقيقي: لو صاحب التطبيق ما
     * فهمش الصف، المستخدم مش هيفهمه. وكمان «ح» للأحد اختصار مخترع. بقى الاسم المختصر
     * المتعارف عليه: سبت · أحد · اثنين · ثلاثاء · أربعاء · خميس · جمعة.
     * (ترتيب `DayOfWeek.value` اتظبط قبل كده: ١ = الاثنين، فالفهرس `(value + 1) % 7`
     * على ترتيب سبت→جمعة — مش بنلمسه.)
     */
    fun week(): List<Pair<String, Int>> {
        val m = read()
        val names = arrayOf("سبت", "أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة")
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
