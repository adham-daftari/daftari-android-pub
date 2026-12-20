package com.daftari.app.build.sys

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate

/**
 * ITM-0180 — خريطة حرارية للقراءة على نمط تقويم السنة.
 *
 * السجل بيتجمع هنا (`s180_log`: تاريخ → صفحات) لأن قارئ المصحف مش بيسجّل صفحات لسه؛
 * ربطه بالسجل ده باتش في القارئ، ومكتوب في مؤجَّل. الخريطة بترسم آخر ٢٦ أسبوع.
 */
class Itm0180 : Fragment() {
    private lateinit var col: LinearLayout

    private fun log(c: android.content.Context): Map<String, Int> {
        val m = HashMap<String, Int>()
        S.store(c, "s180_log").list().forEach { o ->
            val d = o.optString("date"); if (d.isNotBlank()) m[d] = (m[d] ?: 0) + o.optInt("pages", 0)
        }
        return m
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val data = log(c)
        val today = LocalDate.now()
        val start = today.minusWeeks(26).with(java.time.DayOfWeek.SATURDAY)
        val max = (data.values.maxOrNull() ?: 0).coerceAtLeast(1)
        var streak = 0
        var d = today
        while ((data[d.toString()] ?: 0) > 0) { streak++; d = d.minusDays(1) }

        val s = S.section(c, col, "حصيلة السنة", "من السجل المحفوظ", "▤")
        S.kv(c, s, "أيام فيها قراءة", SA.d(c, data.size.toString()), bold = true, color = B4.gold(c))
        S.kv(c, s, "إجمالي الصفحات", SA.d(c, data.values.sum().toString()), bold = true)
        S.kv(c, s, "أطول سلسلة متصلة", SA.d(c, streak.toString()) + " يوم", bold = true, color = B4.ok(c))
        val best = data.entries.maxByOrNull { it.value }
        S.kv(c, s, "أفضل يوم", if (best == null) "لا شيء" else SA.d(c, best.value.toString()) + " صفحة · " + best.key, bold = true)

        val g = S.section(c, col, "الخريطة", "كل مربع يوم — الغامق قراءة أكتر", "▦")
        val weeks = ArrayList<LinearLayout>()
        val row = B4.hrow(c)
        var cur = start
        var week: LinearLayout? = null
        for (i in 0..(26 * 7)) {
            if (i % 7 == 0) {
                week = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
                row.addView(week)
                weeks.add(week!!)
            }
            val pages = data[cur.toString()] ?: 0
            val ratio = pages.toDouble() / max
            val cell = View(c).apply {
                background = GradientDrawable().apply {
                    cornerRadius = B4.dp(c, 2).toFloat()
                    setColor(if (pages == 0) B4.soft(c, B4.Pal.NEW) else blend(c, ratio))
                }
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 12)).apply { topMargin = B4.dp(c, 2); marginStart = B4.dp(c, 2) }
            }
            week?.addView(cell)
            cur = cur.plusDays(1)
            if (cur.isAfter(today.plusDays(6))) break
        }
        g.addView(row)
        S.note(c, g, "المربعات من اليسار لليمين بترتيب الأسابيع. الخريطة بتقرا نفس السجل اللي بتكتبه تحت.")

        val add = S.section(c, col, "تسجيل قراءة", "النهارده أو أي يوم فات", "＋")
        add.addView(B4.button(c, "سجّل صفحات اليوم") {
            S.ask(c, "عدد الصفحات", listOf("الصفحات" to ""), setOf(0)) { v ->
                val n = S.num(v.getOrElse(0) { "0" }).toInt()
                if (n <= 0) { S.info(c, "الصفحات", "اكتب عدد أكبر من صفر."); return@ask }
                val o = JSONObject(); o.put("date", S.today().toString()); o.put("pages", n)
                S.store(c, "s180_log").add(o); reload()
            }
        })
        S.note(c, add, "القراءة بتتسجل تلقائيًا من المصحف لما موضعك يتغيّر — والتسجيل اليدوي ده للصفحات اللي بتقراها برّه التطبيق.")
        B4.footer(c, col, "الخريطة للأرقام اللي في السجل — مفيش تقدير")
    }

    /** تدرّج من الرملي للذهبي حسب نسبة اليوم من أعلى يوم. */
    private fun blend(c: android.content.Context, ratio: Double): Int {
        val a = B4.soft(c, B4.Pal.NEW); val b = B4.gold(c)
        val t = ratio.coerceIn(0.0, 1.0)
        fun mix(x: Int, y: Int) = ((x * (1 - t)) + (y * t)).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(
            255,
            mix(android.graphics.Color.red(a), android.graphics.Color.red(b)),
            mix(android.graphics.Color.green(a), android.graphics.Color.green(b)),
            mix(android.graphics.Color.blue(a), android.graphics.Color.blue(b))
        )
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "خريطة القراءة", "ITM-0180 · كل يوم مربع")
        col = c0; reload(); return sv
    }
}
