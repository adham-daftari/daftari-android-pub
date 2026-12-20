package com.daftari.app.build.sys

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0087 — دليل المكوّنات وأرقام E.
 *
 * البحث حقيقي، والبيانات من `assets/sysa/additives.json` (قاعدة ثابتة بمصدر لكل مكوّن).
 * الحقول: `code` · `name` · `ruling` · `evidence`. مفيش حكم على مكوّن من عندي.
 */
class Itm0087 : Fragment() {
    private lateinit var col: LinearLayout
    private var query = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val arr = SA.json(c, "sysa/additives.json")

        val s = S.section(c, col, "دوّر", "بالكود أو بالاسم", "⌕")
        val box = EditText(c).apply {
            hint = "E120 · جيلاتين · ليثيسين"
            setText(query); textSize = 14f
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(a: CharSequence?, b: Int, cc: Int, d: Int) { }
                override fun onTextChanged(a: CharSequence?, b: Int, cc: Int, d: Int) { }
                override fun afterTextChanged(a: Editable?) { query = a?.toString() ?: ""; reload() }
            })
        }
        s.addView(box)

        if (arr == null || arr.length() == 0) {
            SA.missing(c, s, "sysa/additives.json", "code · name · ruling · evidence")
            S.note(c, s, "البحث شغال جاهز؛ اللي ناقص قاعدة المكوّنات وأدلّتها.")
            B4.footer(c, col, "مفيش حكم على أي مكوّن مكتوب من عندي")
            return
        }
        val q = query.trim().lowercase()
        val hits = ArrayList<org.json.JSONObject>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (q.isEmpty() || com.daftari.app.library.SearchText.matchesAny(query.trim(), o.optString("code"), o.optString("name"), o.optString("ruling"))
            ) hits.add(o)
        }
        val list = S.section(c, col, "النتايج", SA.d(c, hits.size.toString()) + " من " + SA.d(c, arr.length().toString()), "▦")
        if (hits.isEmpty()) S.empty(c, list, "مفيش مكوّن بالكود أو الاسم ده في القاعدة")
        hits.take(80).forEach { o ->
            val head = B4.hrow(c).apply { setPadding(0, B4.dp(c, 7), 0, 0) }
            head.addView(B4.text(c, o.optString("name"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.goldPill(c, o.optString("code")))
            list.addView(head)
            val ruling = o.optString("ruling")
            list.addView(B4.text(c, ruling, 12f,
                if (ruling.contains("حرام")) B4.bad(c) else if (ruling.contains("حلال")) B4.ok(c) else B4.muted(c, B4.Pal.NEW)))
            val ev = o.optString("evidence")
            list.addView(B4.text(c, if (ev.isBlank()) "بلا دليل في القاعدة" else "الدليل: " + ev,
                10.5f, if (ev.isBlank()) B4.bad(c) else B4.gold(c)))
            B4.hr(c, list, 6, 0)
        }
        S.note(c, list, "الحكم معروض بدليله من القاعدة. المكوّن اللي بلا دليل بيظهر عليه «بلا دليل» — مش بياخد حكم بالظن.")
        B4.footer(c, col, "القاعدة ثابتة في الحزمة — مفيش سحب من الإنترنت")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحلال والحرام", "ITM-0087 · المكوّنات وأرقام E")
        col = c0; reload(); return sv
    }
}
