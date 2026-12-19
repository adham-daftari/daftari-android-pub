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
 * ITM-0318 — المرجع السريع: خمسة فهارس في شاشة واحدة.
 *
 * الفهارس: مصطلحات · أعلام · بلدان وأماكن · أيام وأحداث · آيات وأحاديث.
 * كل مدخل في `library2/reference.json` وحقل `tags` بيحدد الفهرس اللي بينتمي له.
 */
class Sys318 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var sel = 0
    private var query = ""

    private val kinds = listOf("مصطلحات", "أعلام", "بلدان وأماكن", "أيام وأحداث", "آيات وأحاديث")

    private fun countOf(k: String): Int = Content.ofTag(requireContext(), "reference", k).size

    private fun fillList() {
        val c = requireContext()
        listHost.removeAllViews()
        var list = Content.ofTag(c, "reference", kinds[sel])
        if (query.isNotBlank()) list = list.filter { com.daftari.app.library.SearchText.matches(it.title, query) || com.daftari.app.library.SearchText.matches(it.body, query) }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "مدخلات " + kinds[sel], S2.n(list.size), bold = true)
        if (list.isEmpty()) {
            S2.empty(c, listHost, "فهرس " + kinds[sel], "reference")
            return
        }
        for (e in list) S2.entry(c, listHost, e)
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "المرجع السريع", "قاموس ومفهرس بأربع زوايا", "◈")
        S2.guardRow(c, s, "مدخلات معتمدة وظاهرة", Content.audit(c, "reference"))
        for (k in kinds) S.kv(c, s, k, S2.n(countOf(k)))

        col.addView(S2.chips(c, kinds, sel) { i -> sel = i; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(S2.search(c, "دوّر في الفهرس", query) { q -> query = q; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2))
        fillList()
        B4.footer(c, col, "كل مدخل بمصدره · الفهارس محلية")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المرجع السريع", "ITM-0318 · خمسة فهارس")
        col = c0
        reload()
        return sv
    }
}
