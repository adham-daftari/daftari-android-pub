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
 * ITM-0284 — ردود مختصرة على الشبهات الشائعة.
 *
 * المحتوى مش في الكود: كل رد في `library2/shubuhat.json` بمصدره وحقل اعتماد.
 * الحارس `Content.visible` بيمنع أي رد بلا مصدر أو غير معتمد من الظهور.
 */
class Sys284 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var topic = "الكل"
    private var query = ""

    private fun topics(): List<String> {
        val out = ArrayList<String>()
        out.add("الكل")
        for (e in Content.visible(requireContext(), "shubuhat")) for (t in e.tags) if (!out.contains(t)) out.add(t)
        return out
    }

    private fun fillList() {
        val c = requireContext()
        listHost.removeAllViews()
        var list = Content.visible(c, "shubuhat")
        if (topic != "الكل") list = list.filter { it.tags.contains(topic) }
        if (query.isNotBlank()) list = list.filter { com.daftari.app.library.SearchText.matches(it.title, query) || com.daftari.app.library.SearchText.matches(it.body, query) }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "النتائج", S2.n(list.size), bold = true)
        if (list.isEmpty()) {
            S2.empty(c, listHost, "الردود", "shubuhat")
            return
        }
        for (e in list) S2.entry(c, listHost, e)

        val how = B4.card(c, listHost)
        B4.cardHead(c, how, "بطاقة «كيف أجيب»", "إرشاد تواصل، مش حكم شرعي", "◇")
        how.addView(B4.text(c, "1 · اسمع الشبهة كاملة قبل ما ترد.", 12f, B4.ink(c, B4.Pal.NEW)))
        how.addView(B4.text(c, "2 · اطلب الدليل اللي بنى عليه كلامه.", 12f, B4.ink(c, B4.Pal.NEW)))
        how.addView(B4.text(c, "3 · اعرض الرد بمصدره زي ما هو مكتوب، من غير زيادة.", 12f, B4.ink(c, B4.Pal.NEW)))
        how.addView(B4.text(c, "4 · لو مش متأكد قول «مش متأكد، أسأل وأرد عليك» — أقوى من اختراع رد.", 12f, B4.ink(c, B4.Pal.NEW)))
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "ردود مختصرة على الشبهات", "أدلة بمصادرها · تصنيف بالموضوع", "◈")
        S2.guardRow(c, s, "معتمد وظاهر", Content.audit(c, "shubuhat"))
        S.note(c, s, "الحارس في مكان واحد: الرد اللي بلا مصدر أو غير معتمد ما بيظهرش خالص.")

        val ts = topics()
        col.addView(S2.chips(c, ts, ts.indexOf(topic).coerceAtLeast(0)) { i -> topic = ts[i]; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(S2.search(c, "دوّر في الشبهات", query) { q -> query = q; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2))
        fillList()
        B4.footer(c, col, "الردود من ملف محلي — مفيش اتصال ولا إرسال")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ردود الشبهات", "ITM-0284 · أدلة ومصادر")
        col = c0
        reload()
        return sv
    }
}
