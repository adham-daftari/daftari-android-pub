package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0090 — أرقام الطوارئ ودليل إسعافات أولية.
 *
 * أرقام الطوارئ بتختلف بالبلد وبتتغيّر، فمفيش رقم مكتوب من عندي: الملف
 * `assets/sysa/emergency.json` هو المصدر، والحقول `country` · `police` · `ambulance` ·
 * `civil` · `note`، والإسعافات في `assets/sysa/firstaid.json` بحقول `title` · `steps` · `source`.
 */
class Itm0090 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val nums = SA.json(c, "sysa/emergency.json")
        val aid = SA.json(c, "sysa/firstaid.json")

        val s = S.section(c, col, "أرقام الطوارئ", "حسب البلد", "☎")
        if (nums == null || nums.length() == 0) {
            SA.missing(c, s, "sysa/emergency.json", "country · police · ambulance · civil · note")
            S.note(c, s, "أرقام الطوارئ ما بتتكتبش من الذاكرة: بتتغيّر وبتختلف بالبلد، والغلط فيها خطر.")
        } else {
            for (i in 0 until nums.length()) {
                val o = nums.getJSONObject(i)
                B4.row(c, s, o.optString("country"), "", null)
                val unified = o.optString("unified")
                if (unified.isNotBlank()) S.kv(c, s, "الرقم الموحد", SA.d(c, unified), bold = true, color = B4.gold(c))
                val amb = o.optString("ambulance")
                if (amb.isNotBlank()) S.kv(c, s, "الإسعاف", SA.d(c, amb), bold = true)
                val pol = o.optString("police")
                if (pol.isNotBlank()) S.kv(c, s, "الشرطة", SA.d(c, pol), bold = true)
                val civil = o.optString("civil")
                if (civil.isNotBlank()) S.kv(c, s, "الدفاع المدني", SA.d(c, civil))
                val note = o.optString("note")
                if (note.isNotBlank()) S.note(c, s, note)
                val src = o.optString("source")
                val checked = o.optString("checked")
                if (src.isNotBlank()) S.note(c, s, "المصدر: " + src + (if (checked.isBlank()) "" else " · آخر تحقق: " + SA.d(c, checked)))
                B4.hr(c, s, 6, 0)
            }
            S.note(c, s, "الأرقام من صفحات رسمية، وتاريخ التحقق مكتوب جنب كل بلد. الأرقام بتتغيّر — راجعها من المصدر لو الشاشة قديمة عندك.")
        }

        val a = S.section(c, col, "إسعافات أولية", "إرشادات عامة موثّقة", "✚")
        if (aid == null || aid.length() == 0) {
            SA.missing(c, a, "sysa/firstaid.json", "title · steps · source")
        } else {
            for (i in 0 until aid.length()) {
                val o = aid.getJSONObject(i)
                a.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                    setPadding(0, B4.dp(c, 8), 0, 0)
                })
                o.optString("steps").split("\n").filter { it.isNotBlank() }.forEachIndexed { idx, line ->
                    a.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + line, 12f, B4.muted(c, B4.Pal.NEW)))
                }
                val src = o.optString("source")
                a.addView(B4.text(c, if (src.isBlank()) "بلا مصدر" else "المصدر: " + src, 10.5f,
                    if (src.isBlank()) B4.bad(c) else B4.gold(c)))
                B4.hr(c, a, 6, 0)
            }
        }
        S.note(c, a, "الدليل إرشادات عامة مش بديل عن الطبيب ولا عن الاتصال بالطوارئ. في الحالة الحرجة: اتصل بالطوارئ الأول.")
        B4.footer(c, col, "الأرقام من ملف البلد — راجعها قبل ما تعتمد عليها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الطوارئ والإسعاف", "ITM-0090 · أرقام وإرشادات")
        col = c0; reload(); return sv
    }
}
