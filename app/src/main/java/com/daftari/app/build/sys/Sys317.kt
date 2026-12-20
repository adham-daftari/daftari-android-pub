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
 * ITM-0317 — بنك أسئلة وأجوبة.
 *
 * البنك بييجي من `library2/qna.json` (سؤال · جواب · مصدر · موضوع · اعتماد).
 * **أسئلتي** حاجة تانية: المستخدم بيكتب سؤاله بنفسه وبيتحفظ على جهازه — مفيش جواب مخترع.
 */
class Sys317 : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var listHost: LinearLayout
    private var topic = "الكل"
    private var query = ""

    private fun topics(): List<String> {
        val out = ArrayList<String>()
        out.add("الكل")
        for (e in Content.visible(requireContext(), "qna")) for (t in e.tags) if (!out.contains(t)) out.add(t)
        return out
    }

    private fun fillList() {
        val c = requireContext()
        listHost.removeAllViews()
        var list = Content.visible(c, "qna")
        if (topic != "الكل") list = list.filter { it.tags.contains(topic) }
        if (query.isNotBlank()) list = list.filter { com.daftari.app.library.SearchText.matches(it.title, query) || com.daftari.app.library.SearchText.matches(it.body, query) }

        val cnt = B4.card(c, listHost)
        S.kv(c, cnt, "النتائج", S2.n(list.size), bold = true)
        if (list.isEmpty()) {
            S2.empty(c, listHost, "الأسئلة والأجوبة", "qna")
            return
        }
        for (e in list) {
            val card = B4.card(c, listHost)
            card.addView(B4.text(c, "س: " + e.title, 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            card.addView(B4.text(c, e.body, 13f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 5), 0, 0) })
            card.addView(B4.text(c, "المصدر: " + e.source + (if (e.grade.isBlank()) "" else " · " + e.grade), 10.5f, B4.muted(c, B4.Pal.NEW)).apply {
                setPadding(0, B4.dp(c, 5), 0, 0)
            })
        }
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "الأسئلة والأجوبة", "بنك مصنّف وموثّق", "◈")
        S2.guardRow(c, s, "أسئلة معتمدة وظاهرة", Content.audit(c, "qna"))
        S.note(c, s, "السؤال بيظهر بجوابه ومصدره. سؤال بلا مصدر ما بيظهرش — الحارس في Content.visible.")

        val ts = topics()
        col.addView(S2.chips(c, ts, ts.indexOf(topic).coerceAtLeast(0)) { i -> topic = ts[i]; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(S2.search(c, "دوّر في البنك", query) { q -> query = q; fillList() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        listHost = LinearLayout(c)
        listHost.orientation = LinearLayout.VERTICAL
        listHost.layoutDirection = View.LAYOUT_DIRECTION_RTL
        col.addView(listHost, LinearLayout.LayoutParams(-1, -2))
        fillList()

        // أسئلتي — محلية، بلا جواب من عندي
        val mine = S.store(c, "s317_q").list()
        val card = B4.card(c, col)
        B4.cardHead(c, card, "أسئلتي", "بتكتبها وتتحفظ على جهازك — بلا جواب مخترع", "◇")
        S.kv(c, card, "عدد أسئلتي", S2.n(mine.size), bold = true)
        if (mine.isEmpty()) S.empty(c, card, "مفيش أسئلة محفوظة")
        for (o in mine) {
            val row = B4.hrow(c)
            row.addView(B4.text(c, o.optString("q"), 12.5f, B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
            val del = B4.button(c, "مسح", filled = false) {
                S.store(requireContext(), "s317_q").remove(o.optString("id")); reload()
            }
            row.addView(del, LinearLayout.LayoutParams(-2, -2))
            card.addView(row)
            B4.hr(c, card, 3, 3)
        }
        card.addView(B4.button(c, "أضف سؤالًا") {
            S.ask(requireContext(), "سؤالك", listOf("السؤال" to "")) { v ->
                if (v[0].isNotBlank()) {
                    val o = JSONObject()
                    o.put("q", v[0])
                    o.put("d", java.time.LocalDate.now().toString())
                    S.store(requireContext(), "s317_q").add(o)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        S.note(c, card, "أسئلتك محفوظة على الجهاز بس. اكتبها هنا وأسأل أهل العلم — التطبيق ما بيفتيش.")

        B4.footer(c, col, "البنك من ملف محلي · أسئلتك عندك")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أسئلة وأجوبة", "ITM-0317 · بنك موثّق")
        col = c0
        reload()
        return sv
    }
}
