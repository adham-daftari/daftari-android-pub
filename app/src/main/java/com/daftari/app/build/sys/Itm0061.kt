package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0061 — الأضحية والعقيقة: الأحكام والشروط والتوزيع.
 *
 * المحتوى من `assets/sysa/udhiya.json` بمصدره. مفيش حكم شرعي مكتوب من عندي.
 * الحقول: `section` · `title` · `text` · `source`.
 */
class Itm0061 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val arr = SA.json(c, "sysa/udhiya.json")

        if (arr == null || arr.length() == 0) {
            val s = S.section(c, col, "الأضحية والعقيقة", "محتاج ملف محتوى موثّق", "▤")
            SA.missing(c, s, "sysa/udhiya.json", "section · title · text · source")
            S.note(c, s, "المحرك جاهز: بيجمّع بالأبواب (الأحكام · الشروط · التوزيع · العقيقة) وبيعرض المصدر تحت كل بند.")
            B4.footer(c, col, "مفيش حكم مكتوب من غير مصدر — ده شرط صاحب التطبيق")
            return
        }
        val bySection = LinkedHashMap<String, MutableList<org.json.JSONObject>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val k = o.optString("section").ifBlank { "عام" }
            bySection.getOrPut(k) { ArrayList() }.add(o)
        }
        bySection.forEach { (sec, list) ->
            val card = S.section(c, col, sec, SA.d(c, list.size.toString()) + " بند", "◉")
            list.forEach { o ->
                card.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                    setPadding(0, B4.dp(c, 6), 0, 0)
                })
                card.addView(B4.text(c, o.optString("text"), 12f, B4.muted(c, B4.Pal.NEW)))
                val src = o.optString("source")
                card.addView(B4.text(c, if (src.isBlank()) "البند ده بلا مصدر في الملف" else "المصدر: " + src,
                    10.5f, if (src.isBlank()) B4.bad(c) else B4.gold(c)))
                B4.hr(c, card, 6, 0)
            }
        }
        S.note(c, col, "الأبواب والمصادر من الملف. أي بند بلا مصدر بيظهر عليه «بلا مصدر» بدل ما يعدّي.")
        B4.footer(c, col, "المحتوى ملف — التطبيق ما بيفتيش ولا بيخترع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الأضحية والعقيقة", "ITM-0061 · أحكام وشروط وتوزيع")
        col = c0; reload(); return sv
    }
}
