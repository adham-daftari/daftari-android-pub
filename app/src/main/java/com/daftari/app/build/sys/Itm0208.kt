package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.time.LocalDate

/**
 * ITM-0208 — الحديقة الإيمانية: لكل عبادة نبتتها.
 *
 * نفس بيانات ITM-0209 (`s209_days` + `s180_log`)، بس مقسومة بالعبادة. النمو استمرار،
 * والذبول رفق، ومفيش نقاط ولا مقارنة.
 */
class Itm0208 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val byDeed = LinkedHashMap<String, MutableSet<String>>()
        listOf("صلاة", "ذكر", "قراءة", "صيام", "صدقة").forEach { byDeed[it] = HashSet() }
        S.store(c, "s209_days").list().forEach { o ->
            val d = o.optString("date"); val deed = o.optString("deed")
            if (d.isNotBlank() && deed.isNotBlank()) byDeed.getOrPut(deed) { HashSet() }.add(d)
        }
        S.store(c, "s180_log").list().forEach { o ->
            val d = o.optString("date"); if (d.isNotBlank()) byDeed.getOrPut("قراءة") { HashSet() }.add(d)
        }
        val today = LocalDate.now()

        val s = S.section(c, col, "نبتاتك", "كل عبادة ولها نبتتها", "❀")
        if (byDeed.values.all { it.isEmpty() }) {
            S.empty(c, s, "الحديقة فاضية — أول عبادة بتزرع أول نبتة")
        }
        byDeed.forEach { (deed, set) ->
            var streak = 0
            var d = if (set.contains(today.toString())) today else today.minusDays(1)
            while (set.contains(d.toString())) { streak++; d = d.minusDays(1) }
            val last = set.maxOrNull()
            val gap = if (last == null) -1 else java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(last), today).toInt()
            val state = when {
                set.isEmpty() -> "متزرعتش"
                streak >= 7 -> "مزدهرة"
                streak >= 1 -> "بتنمو"
                gap in 0..6 -> "بترتاح"
                else -> "نائمة — ترجع بالرجوع"
            }
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 7), 0, B4.dp(c, 7)) }
            row.addView(B4.text(c, deed, 13.5f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.pill(c, state, on = streak >= 1, small = true))
            s.addView(row)
            s.addView(B4.bar(c, (streak / 30f).coerceIn(0f, 1f), 5).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 5)).apply { bottomMargin = B4.dp(c, 4) }
            })
            S.kv(c, s, "أيام متصلة", SA.d(c, streak.toString()), color = if (streak > 0) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
            B4.hr(c, s, 0, 0)
        }
        s.addView(B4.button(c, "افتح الحديقة", filled = false) { SA.push(this, Itm0209()) }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } })

        val n = S.section(c, col, "قاعدة الحديقة", "زي ما البند بيقول", "◉")
        S.note(c, n, "النمو بالاستمرار مش بالسباق. كل عبادة بتسقي نبتتها، والانقطاع بيذبل برفق والرجوع بيرجّعها. مفيش نقاط عامة ولا مقارنة مع حد.")
        S.note(c, n, "الرسم زخرفة هندسية — مفيش كائن حي ولا صورة.")
        B4.footer(c, col, "كل اللي هنا من أيامك المسجّلة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحديقة الإيمانية", "ITM-0208 · نبتة لكل عبادة")
        col = c0; reload(); return sv
    }
}
