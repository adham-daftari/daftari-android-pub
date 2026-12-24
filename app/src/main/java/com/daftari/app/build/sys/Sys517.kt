package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0517 — مخطط توزيع الزكاة على المصارف.
 *
 * المصارف الثمانية بأسمائها القرآنية من سورة التوبة:60 (الآية نفسها مرجع الأسماء)،
 * والتعريف التفصيلي لكل مصرف **بيتحمّل من `library2/masarif.json` بمصدره** — مش من ذاكرتي.
 * المخطط: تدخل المبلغ والنسب، الشاشة تتحقق إن المجموع 100٪، وتسجّل اللي خرج ولمين (أسماء رمزية).
 */
class Sys517 : Fragment() {
    private lateinit var col: LinearLayout

    private val masarif = listOf(
        "الفقراء", "المساكين", "العاملون عليها", "المؤلفة قلوبهم",
        "في الرقاب", "الغارمون", "في سبيل الله", "ابن السبيل"
    )

    private fun pctOf(o: JSONObject, m: String): Int = o.optInt("p_" + m, 0)

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val plan = S.store(c, "s517").list().firstOrNull()
        val amount = plan?.optInt("amount", 0) ?: 0
        var total = 0
        if (plan != null) for (m in masarif) total += pctOf(plan, m)

        val s = S.section(c, col, "مخطط توزيع الزكاة", "ثمانية مصارف · نسب منك", "◈")
        S.kv(c, s, "المبلغ", if (amount == 0) "لا شيء" else S.fmt(c, "%.0f", amount.toDouble()), bold = true)
        S.kv(c, s, "مجموع النسب", S.fmt(c, "%.0f", total.toDouble()) + "%", bold = true,
            color = if (total == 100) B4.ok(c) else B4.bad(c))
        S.kv(c, s, "أسماء المصارف", "سورة التوبة:60", bold = true)
        S.note(c, s, "التعريف التفصيلي لكل مصرف من ملف بمصدره (ملف المصارف) — مفيش تعريف مكتوب من الذاكرة هنا.")

        val defs = S2.partial(c, "masarif")
        val before = col.childCount
        if (defs.isEmpty()) S2.empty(c, col, "تعريفات المصارف", "masarif")
        else for (e in defs) S2.entryBadged(c, col, e)
        S2.drawnRow(c, s, "تعريفات على الشاشة", col.childCount - before, defs.size)

        val card = B4.card(c, col)
        B4.cardHead(c, card, "النسب", "المجموع لازم 100٪", "◇")
        for (m in masarif) {
            val row = B4.hrow(c)
            val p = if (plan == null) 0 else pctOf(plan, m)
            row.addView(B4.text(c, m + " · " + S2.n(p) + "%", 12.5f, B4.ink(c)), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.button(c, "عدّل", filled = false) {
                S.ask(requireContext(), m, listOf("النسبة %" to p.toString()), setOf(0)) { v ->
                    val st = S.store(requireContext(), "s517")
                    val id = plan?.optString("id") ?: ""
                    if (id.isBlank()) {
                        val o = JSONObject()
                        o.put("amount", amount)
                        o.put("p_" + m, S.num(v[0]).toInt())
                        st.add(o)
                    } else st.update(id) { it.put("p_" + m, S.num(v[0]).toInt()) }
                    reload()
                }
            }, LinearLayout.LayoutParams(-2, -2))
            card.addView(row)
            B4.hr(c, card, 2, 2)
        }
        card.addView(B4.button(c, "حدّد المبلغ") {
            S.ask(requireContext(), "المبلغ", listOf("المبلغ" to amount.toString()), setOf(0)) { v ->
                val st = S.store(requireContext(), "s517")
                val id = plan?.optString("id") ?: ""
                if (id.isBlank()) {
                    val o = JSONObject()
                    o.put("amount", S.num(v[0]).toInt())
                    st.add(o)
                } else st.update(id) { it.put("amount", S.num(v[0]).toInt()) }
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val out = B4.card(c, col)
        B4.cardHead(c, out, "اللي خرج", "سجل بلا أسماء حقيقية", "◇")
        val log = S.store(c, "s517_log").list()
        if (log.isEmpty()) S.empty(c, out, "مفيش إخراج مسجّل")
        for (o in log.reversed().take(12)) {
            S.kv(c, out, o.optString("d"), o.optString("m") + " · " + o.optString("who") + " · " + S.fmt(c, "%.0f", o.optInt("amt", 0).toDouble()))
        }
        out.addView(B4.button(c, "سجّل إخراج") {
            S.ask(requireContext(), "إخراج",
                listOf("المصرف" to masarif[0], "المبلغ" to "", "اسم رمزي (اختياري)" to ""), setOf(1)) { v ->
                val o = JSONObject()
                o.put("m", v[0])
                o.put("amt", S.num(v[1]).toInt())
                o.put("who", if (v[2].isBlank()) "بلا اسم" else v[2])
                o.put("d", java.time.LocalDate.now().toString())
                S.store(requireContext(), "s517_log").add(o)
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        B4.footer(c, col, "نسبك أنت · التعريفات من ملف بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "توزيع الزكاة", "ITM-0517 · ثمانية مصارف")
        col = c0
        reload()
        return sv
    }
}
