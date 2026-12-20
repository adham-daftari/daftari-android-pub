package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content

/**
 * ITM-0320 — ملخصات الرد على الإلحاد والشبهات الفكرية.
 *
 * كل مدخل: الدعوى · الملخص · الدليل العقلي · الدليل النقلي · المصدر · الاعتماد.
 * المحتوى من `library2/atheism.json`. **بدون سجال**: عرض الدعوى والرد بلا أسماء ولا تهكم.
 */
class Sys320 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var kind = "الكل"
    private var query = ""

    private fun kinds(): List<String> {
        val out = ArrayList<String>()
        out.add("الكل")
        for (e in Content.visible(requireContext(), "atheism")) for (t in e.tags) if (!out.contains(t)) out.add(t)
        return out
    }

    private fun fillList() {
        val c = requireContext()
        listHost.removeAllViews()
        var list = Content.visible(c, "atheism")
        if (kind != "الكل") list = list.filter { it.tags.contains(kind) }
        if (query.isNotBlank()) list = list.filter { com.daftari.app.library.SearchText.matches(it.title, query) || com.daftari.app.library.SearchText.matches(it.body, query) }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "النتائج", S2.n(list.size), bold = true)
        if (list.isEmpty()) {
            S2.empty(c, listHost, "الملخصات", "atheism")
            return
        }
        for (e in list) S2.entry(c, listHost, e)

        val rule = B4.card(c, listHost)
        B4.cardHead(c, rule, "أسلوب العرض", "قاعدة البند: بلا سجال", "◇")
        rule.addView(B4.text(c, "· الدعوى زي ما هي، بلا تحريف.", 12f, B4.ink(c, B4.Pal.NEW)))
        rule.addView(B4.text(c, "· الرد بدليله، وبمصدره لو نقلي.", 12f, B4.ink(c, B4.Pal.NEW)))
        rule.addView(B4.text(c, "· بلا أسماء أشخاص ولا تهكم ولا طول كلام.", 12f, B4.ink(c, B4.Pal.NEW)))
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "الرد على الإلحاد", "ملخصات منهجية موثّقة", "◈")
        S2.guardRow(c, s, "معتمد وظاهر", Content.audit(c, "atheism"))
        S.note(c, s, "الملخص اللي بلا مصدر ما بيظهرش. المصدر: ملف الردود المعتمدة.")

        val ks = kinds()
        col.addView(S2.chips(c, ks, ks.indexOf(kind).coerceAtLeast(0)) { i -> kind = ks[i]; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(S2.search(c, "دوّر في الملخصات", query) { q -> query = q; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2))
        fillList()
        B4.footer(c, col, "عرض بلا سجال · كل رد بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الرد على الإلحاد", "ITM-0320 · ملخصات موثّقة")
        col = c0
        reload()
        return sv
    }
}
