package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0279 — أحاديث تُنسب كثيرًا وهي ضعيفة أو موضوعة: قسم تحذيري موثّق.
 *
 * المحتوى من `assets/sysa/weak_hadith.json` بحقول `text` · `grade` · `source` · `note`.
 * **مفيش حديث مكتوب من عندي، ومفيش رقم من ملفات التطبيق** — أي رقم مسلم بييجي من
 * خريطة التصحيح اللي المدقق بيبنيها، مش من هنا.
 */
class Itm0279 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val arr = SA.json(c, "sysa/weak_hadith.json")

        val s = S.section(c, col, "قسم تحذيري", "كل حديث بدرجته ومصدر الحكم", "⚠")
        if (arr == null || arr.length() == 0) {
            SA.missing(c, s, "sysa/weak_hadith.json", "text · grade · source · note")
            S.note(c, s, "المحرك جاهز: بيعرض النص ودرجته ومصدر الحكم، وبيعلّم اللي بلا مصدر. المحتوى لازم ييجي من ملف موثّق.")
            S.note(c, s, "قاعدة صاحب التطبيق: الفراغ أهون من الاختراع. ودرجة الحديث مش رأي — لازم مصدر حكم صريح.")
            B4.footer(c, col, "مفيش نص حديث مكتوب هنا")
            return
        }
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val card = B4.card(c, col, goldBorder = true)
            card.addView(B4.text(c, o.optString("text"), 13.5f, B4.ink(c, B4.Pal.NEW), amiri = true))
            val grade = o.optString("grade")
            card.addView(B4.text(c, "الدرجة: " + if (grade.isBlank()) "غير محددة" else grade, 12f,
                if (grade.isBlank()) B4.bad(c) else B4.gold(c), bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            val src = o.optString("source")
            card.addView(B4.text(c, if (src.isBlank()) "بلا مصدر حكم" else "مصدر الحكم: " + src, 11f,
                if (src.isBlank()) B4.bad(c) else B4.muted(c, B4.Pal.NEW)))
            val note = o.optString("note")
            if (note.isNotBlank()) card.addView(B4.text(c, note, 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        }
        S.note(c, col, "الدرجة والمصدر من الملف. أي حديث بلا مصدر حكم بيظهر عليه «بلا مصدر» بدل ما يتنشر.")
        B4.footer(c, col, "الغرض تنبيه — مش إصدار حكم على أحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أحاديث مشهورة لا تصح", "ITM-0279 · بدرجتها ومصدرها")
        col = c0; reload(); return sv
    }
}
