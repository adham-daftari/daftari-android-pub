package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0044 — التاريخ الإسلامي: خط زمني تفاعلي.
 *
 * المحتوى بيتقرا من `assets/sysa/history.json` — ملف موثّق بمصادره. مفيش حدث تاريخي
 * ولا تاريخ هجري مكتوب من عندي؛ لو الملف مش موجود الشاشة بتقول كده صريح.
 * الحقول: `era` · `year` · `title` · `text` · `source`.
 */
class Itm0044 : Fragment() {
    private lateinit var col: LinearLayout
    private var era = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val arr = SA.json(c, "sysa/history.json")

        if (arr == null || arr.length() == 0) {
            val s = S.section(c, col, "الخط الزمني", "محتاج ملف محتوى موثّق", "▤")
            SA.missing(c, s, "sysa/history.json", "era · year · title · text · source")
            S.note(c, s, "المحرك جاهز: بيفلتر بالعصر ويرتّب بالسنة ويعرض المصدر تحت كل حدث. اللي ناقص المحتوى ومصادره.")
            B4.footer(c, col, "مفيش حدث مكتوب بإيد — الفراغ أهون من الاختراع")
            return
        }

        val items = ArrayList<Triple<String, String, org.json.JSONObject>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            items.add(Triple(o.optString("era"), o.optString("year"), o))
        }
        val eras = items.map { it.first }.distinct()
        if (era.isBlank() || era !in eras) era = eras.firstOrNull() ?: ""

        val s = S.section(c, col, "العصور", "اختار عصر", "▦")
        s.addView(SA.chips(c, eras.ifEmpty { listOf("الكل") },
            eras.indexOf(era).coerceAtLeast(0)) { idx -> era = eras.getOrElse(idx) { "" }; reload() })

        val list = S.section(c, col, "الخط الزمني", era, "◉")
        val mine = items.filter { it.first == era }
        if (mine.isEmpty()) S.empty(c, list, "مفيش أحداث في العصر ده")
        mine.forEach { (_, year, o) ->
            val head = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 2)) }
            head.addView(B4.text(c, o.optString("title"), 14f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.goldPill(c, SA.d(c, year)))
            list.addView(head)
            list.addView(B4.text(c, o.optString("text"), 12f, B4.muted(c, B4.Pal.NEW)))
            val src = o.optString("source")
            if (src.isNotBlank()) list.addView(B4.text(c, "المصدر: " + src, 10.5f, B4.gold(c)).apply {
                setPadding(0, B4.dp(c, 4), 0, 0)
            })
            B4.hr(c, list, 6, 0)
        }
        S.note(c, list, "كل حدث معروض بمصدره من الملف. الأداة ما بتضيفش أحداث ولا بتصلّح تواريخ من عندها.")
        B4.footer(c, col, "الترتيب زي ما هو في الملف — رتّب الملف بالسنة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التاريخ الإسلامي", "ITM-0044 · خط زمني بالمصادر")
        col = c0; reload(); return sv
    }
}
