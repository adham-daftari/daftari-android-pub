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
 * ITM-0455 — بحث بالجذر وبالوزن، وبحث عكسي بالمعنى.
 *
 * المحرك بيدوّر في جدول `library2/roots.json` (جذر · وزن · معنى · مصدر).
 * **البحث العكسي** (معنى → جذر) بيشتغل على نفس الجدول لما ينزل. الجدول فاضي دلوقتي،
 * والشاشة بتقول كده صريح بدل ما ترجّع نتائج مخترعة.
 */
class Sys455 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var rootQ = ""
    private var waznQ = ""
    private var meanQ = ""

    private fun fill() {
        val c = requireContext()
        listHost.removeAllViews()
        val all = S2.partial(c, "roots")
        var res = all
        if (rootQ.isNotBlank()) res = res.filter { com.daftari.app.library.SearchText.matches(it.title, rootQ) }
        if (waznQ.isNotBlank()) res = res.filter { e -> e.tags.any { com.daftari.app.library.SearchText.matches(it, waznQ) } }
        if (meanQ.isNotBlank()) res = res.filter { com.daftari.app.library.SearchText.matches(it.body, meanQ) }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "النتائج", S2.n(res.size), bold = true)
        S.kv(c, cnt, "حجم الجدول", S2.n(all.size), bold = true)
        if (res.isEmpty()) {
            S2.empty(c, listHost, "نتائج البحث", "roots")
            S.note(c, cnt, "الشاشة ما بتخترعش جذورًا ولا أوزانًا. الجدول بينزل من مصدره.")
            return
        }
        for (e in res) S2.entryBadged(c, listHost, e)
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "الجذر والوزن", "بحث مباشر وعكسي", "◈")
        S2.guardRow(c, s, "مدخلات معتمدة", Content.audit(c, "roots"))
        S.note(c, s, "البحث بالمعنى بيتحوّل لبحث في نص المعنى — مفيش تخمين.")

        col.addView(S2.search(c, "الجذر (مثال: ك ت ب)", rootQ) { q -> rootQ = q; fill() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(S2.search(c, "الوزن (مثال: فَعَلَ)", waznQ) { q -> waznQ = q; fill() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        col.addView(S2.search(c, "المعنى (بحث عكسي)", meanQ) { q -> meanQ = q; fill() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        fill()

        B4.footer(c, col, "بحث محلي في جدول بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الجذر والوزن", "ITM-0455 · بحث مباشر وعكسي")
        col = c0
        reload()
        return sv
    }
}
