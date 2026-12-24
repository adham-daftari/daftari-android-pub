package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0541 — الاقتصاد في الماء.
 *
 * المستخدم بيسجّل كمية ماء الوضوء (لتر أو أكواب) والشاشة بتحسب اليوم والأسبوع،
 * وبتقارن بمعدل هو نفسه حدده. **الأدلة على الاقتصاد** بتتحمّل من `library2/water.json`
 * بمصدرها — مش مكتوبة من الذاكرة.
 */
class Sys541 : Fragment() {
    private lateinit var col: LinearLayout

    private fun todayRows() = S.store(requireContext(), "s541").list().filter {
        it.optString("d") == java.time.LocalDate.now().toString()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val all = S.store(c, "s541").list()
        val today = todayRows()
        var sumToday = 0.0
        for (o in today) sumToday += o.optDouble("l", 0.0)
        val target = S.prefs(c).get("s541_target", "1.0").toDoubleOrNull() ?: 1.0

        val s = S.section(c, col, "الاقتصاد في الماء", "سجّل وضوءك · بلا أوامر", "◈")
        S.kv(c, s, "ماء اليوم", if (sumToday <= 0.0) "لا شيء" else S.fmt(c, "%.1f", sumToday) + " لتر", bold = true)
        // ٢٤ ديسمبر ٢٠٢٦ — **«معدلك اليومي 1.0 لتر» مع صفر تسجيل = رقم شكله مقيس وهو مش مقيس.**
        // `target` إعداد بافتراضي 1.0 مكتوب في الكود، مش متوسط محسوب من سجلات. فالاسم
        // بقى «هدفك» — ده اللي هو فعلًا، مش معدل اتقاس.
        S.kv(c, s, "هدفك اليومي", S.fmt(c, "%.1f", target) + " لتر", bold = true)
        S.kv(c, s, "عدد الوضوءات النهارده", S2.n(today.size), bold = true)
        S.kv(c, s, "إجمالي المسجّل", S2.n(all.size) + " وضوء", bold = true)
        S.note(c, s, "الشاشة بتسجّل وبتقارن. ما بتقولش «إسراف» ولا «تقصير» — الرقم ليك.")

        val defs = S2.partial(c, "water")
        val before = col.childCount
        if (defs.isEmpty()) S2.empty(c, col, "أدلة الاقتصاد في الماء", "water")
        else for (e in defs) S2.entryBadged(c, col, e)
        S2.drawnRow(c, s, "أدلة على الشاشة", col.childCount - before, defs.size)

        val card = B4.card(c, col)
        B4.cardHead(c, card, "تسجيل", "كمية الوضوء الواحد", "◇")
        card.addView(B4.button(c, "سجّل وضوءًا") {
            S.ask(requireContext(), "كمية الماء (لتر)", listOf("لتر" to "0.5"), setOf(0)) { v ->
                val o = JSONObject()
                o.put("l", S.num(v[0]))
                o.put("d", java.time.LocalDate.now().toString())
                S.store(requireContext(), "s541").add(o)
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(B4.button(c, "عدّل معدلك اليومي", filled = false) {
            S.ask(requireContext(), "المعدل اليومي (لتر)", listOf("لتر" to target.toString()), setOf(0)) { v ->
                S.prefs(requireContext()).put("s541_target", S.num(v[0]).toString())
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val hist = B4.card(c, col)
        B4.cardHead(c, hist, "آخر التسجيلات", "بالتاريخ", "◇")
        if (all.isEmpty()) S.empty(c, hist, "مفيش تسجيل")
        for (o in all.reversed().take(10)) S.kv(c, hist, o.optString("d"), S.fmt(c, "%.1f", o.optDouble("l", 0.0)) + " لتر")

        col.addView(B4.button(c, "افتح شاشة الوضوء", filled = false) {
            S2.go(com.daftari.app.build.pray.PrayWater())
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "تسجيل محلي · الأدلة من ملف بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الاقتصاد في الماء", "ITM-0541 · تسجيل ومقارنة")
        col = c0
        reload()
        return sv
    }
}
