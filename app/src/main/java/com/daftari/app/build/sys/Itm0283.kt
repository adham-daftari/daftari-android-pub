package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0283 — أركان الإيمان والأسماء والصفات واليوم الآخر والقدر.
 *
 * المحتوى من `assets/sysa/aqida.json` بحقول `section` · `title` · `text` · `source`.
 * **مفيش نص عقدي مكتوب من عندي**، والبند بيطلب «بنصوص صحيحة فقط» فالمصدر إجباري.
 */
class Itm0283 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val arr = SA.json(c, "sysa/aqida.json")

        if (arr == null || arr.length() == 0) {
            val s = S.section(c, col, "أركان الإيمان", "محتاج ملف محتوى موثّق", "▤")
            SA.missing(c, s, "sysa/aqida.json", "section · title · text · source")
            S.note(c, s, "المحرك جاهز: بيقسّم بالأبواب (أركان الإيمان · الأسماء والصفات · اليوم الآخر · القدر · التوحيد) وبيعرض المصدر تحت كل بند، وبيعلّم أي بند بلا مصدر.")
            S.note(c, s, "البند بيطلب نصوصًا صحيحة فقط — فالمصدر إجباري، ومفيش بند بيتعرض من غير مصدر.")
            B4.footer(c, col, "مفيش نص عقدي مكتوب من غير مصدر")
            return
        }
        val bySection = LinkedHashMap<String, MutableList<org.json.JSONObject>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            bySection.getOrPut(o.optString("section").ifBlank { "عام" }) { ArrayList() }.add(o)
        }
        bySection.forEach { (sec, list) ->
            val card = S.section(c, col, sec, SA.d(c, list.size.toString()) + " بند", "◉")
            list.forEach { o ->
                card.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                    setPadding(0, B4.dp(c, 6), 0, 0)
                })
                card.addView(B4.text(c, o.optString("text"), 12f, B4.muted(c, B4.Pal.NEW)))
                val src = o.optString("source")
                card.addView(B4.text(c, if (src.isBlank()) "بلا مصدر في الملف" else "المصدر: " + src, 10.5f,
                    if (src.isBlank()) B4.bad(c) else B4.gold(c)))
                B4.hr(c, card, 6, 0)
            }
        }
        S.note(c, col, "الأبواب والمصادر من الملف. البند اللي بلا مصدر بيظهر عليه «بلا مصدر».")
        B4.footer(c, col, "المحتوى ملف موثّق — التطبيق ما بيخترعش نصًا")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أركان الإيمان", "ITM-0283 · بالمصادر")
        col = c0; reload(); return sv
    }
}
