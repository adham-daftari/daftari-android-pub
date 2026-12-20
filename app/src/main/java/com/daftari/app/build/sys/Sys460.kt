package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content
import org.json.JSONObject

/**
 * ITM-0460 — البحث عن راوٍ وأحاديثه.
 *
 * **اللي شغال فعلًا:** بحث في المصادر الموجودة على الجهاز — أذكار بمصادرها (كتاب · باب · رقم)
 * ونصها، من `library2/adhkar.json`. النتيجة بتوريك الكتاب والباب والرقم.
 * **البحث بالراوي نفسه** محتاج جدول `library2/narrators.json` (سند لكل حديث) — قالب فاضي بمصدره،
 * والشاشة بتقول ده صريح بدل ما تدّعي معرفة إسناد.
 */
class Sys460 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var query = ""

    private class Row(val text: String, val book: String, val bab: String, val num: Int)

    private fun loadRows(): List<Row> {
        val out = ArrayList<Row>()
        try {
            val js = JSONObject(requireContext().assets.open("library2/adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val groups = js.optJSONArray("groups") ?: return out
            for (i in 0 until groups.length()) {
                val g = groups.optJSONObject(i) ?: continue
                val entries = g.optJSONArray("entries") ?: continue
                for (k in 0 until entries.length()) {
                    val e = entries.optJSONObject(k) ?: continue
                    val src = e.optJSONObject("source")
                    out.add(Row(
                        e.optString("text"),
                        src?.optString("book") ?: "",
                        (src?.optString("kitab") ?: "") + " · " + (src?.optString("bab") ?: ""),
                        src?.optInt("number", 0) ?: 0
                    ))
                }
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return out
    }

    private fun fill() {
        val c = requireContext()
        listHost.removeAllViews()
        val all = loadRows()
        val res = if (query.isBlank()) emptyList() else all.filter {
            com.daftari.app.library.SearchText.matchesAny(query, it.text, it.book, it.bab)
        }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "مدخلات المصادر على الجهاز", S2.n(all.size), bold = true)
        S.kv(c, cnt, "نتائج البحث", S2.n(res.size), bold = true)
        if (query.isBlank()) S.note(c, cnt, "اكتب اسم كتاب أو باب أو كلمة من النص.")
        if (query.isNotBlank() && res.isEmpty()) S2.empty(c, listHost, "نتائج البحث", "narrators")
        for (r in res.take(25)) {
            val card = B4.card(c, listHost)
            card.addView(B4.text(c, r.text.take(180), 12.5f, B4.ink(c, B4.Pal.NEW)))
            card.addView(B4.text(c, "المصدر: " + r.book + " · " + r.bab + (if (r.num > 0) " · " + S2.n(r.num) else ""),
                10.5f, B4.muted(c, B4.Pal.NEW)))
        }
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "بحث عن راوٍ", "المصادر الموجودة · ثم السند", "◈")
        S2.guardRow(c, s, "سندات معتمدة", Content.audit(c, "narrators"))
        S.note(c, s, "البحث بالراوي نفسه محتاج جدول سند لكل حديث. اللي شغال: بحث في الكتاب والباب والنص.")

        col.addView(S2.search(c, "اسم كتاب أو باب أو كلمة", query) { q -> query = q; fill() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        fill()

        B4.footer(c, col, "بحث محلي · بلا إنترنت")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "بحث عن راوٍ", "ITM-0460 · مصدر وسند")
        col = c0
        reload()
        return sv
    }
}
