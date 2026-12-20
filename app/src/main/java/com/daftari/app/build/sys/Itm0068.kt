package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0068 — محاسبة شخصية بسيطة: دخل ومصروف وتبرعات.
 *
 * محلية بالكامل، بلا أي ربط بحسابات بنكية (وده شرط البند). التخزين في نفس مخزن الباب.
 */
class Itm0068 : Fragment() {
    private lateinit var col: LinearLayout
    private val kinds = listOf("دخل", "مصروف", "تبرع")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s68_entries")
        val all = st.list()
        var income = 0.0; var spend = 0.0; var give = 0.0
        all.forEach { o ->
            val v = o.optDouble("amount", 0.0)
            when (o.optString("kind")) {
                "دخل" -> income += v
                "مصروف" -> spend += v
                "تبرع" -> give += v
            }
        }

        val s = S.section(c, col, "الملخص", "من السجلات المحفوظة", "▤")
        S.kv(c, s, "الدخل", S.fmt(c, "%.2f", income), bold = true, color = B4.ok(c))
        S.kv(c, s, "المصروف", S.fmt(c, "%.2f", spend), bold = true, color = B4.bad(c))
        S.kv(c, s, "التبرعات", S.fmt(c, "%.2f", give), bold = true, color = B4.gold(c))
        val net = income - spend - give
        S.kv(c, s, "الصافي", S.fmt(c, "%.2f", net), bold = true, color = if (net >= 0) B4.ok(c) else B4.bad(c))
        val ratio = if (income > 0) ((spend + give) / income).coerceIn(0.0, 1.0) else 0.0
        s.addView(B4.bar(c, ratio.toFloat(), 6).apply { layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 8) } })
        S.kv(c, s, "نسبة اللي خرج من الدخل", S.pct(c, ratio * 100.0), bold = true)

        val add = S.section(c, col, "إضافة سجل", "المبلغ بالعملة اللي تكتبها", "＋")
        kinds.forEach { k ->
            add.addView(B4.button(c, "إضافة " + k, filled = false) {
                S.ask(c, "إضافة " + k, listOf("المبلغ" to "", "ملاحظة (اختياري)" to ""), setOf(0)) { v ->
                    val amount = S.num(v.getOrElse(0) { "0" })
                    if (amount <= 0.0) { S.info(c, "المبلغ", "اكتب مبلغ أكبر من صفر."); return@ask }
                    val o = JSONObject()
                    o.put("kind", k); o.put("amount", amount)
                    o.put("note", v.getOrElse(1) { "" })
                    o.put("date", S.today().toString())
                    st.add(o); reload()
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })
        }

        val list = S.section(c, col, "السجلات", SA.d(c, all.size.toString()) + " سجل", "▦")
        if (all.isEmpty()) S.empty(c, list, "مفيش سجلات لسه — ابدأ بإضافة دخل أو مصروف")
        all.reversed().take(40).forEach { o ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            val kind = o.optString("kind")
            row.addView(B4.text(c, kind + " · " + S.fmt(c, "%.2f", o.optDouble("amount", 0.0)), 13f,
                if (kind == "دخل") B4.ok(c) else if (kind == "مصروف") B4.bad(c) else B4.gold(c), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "✕", 13f, B4.muted(c, B4.Pal.NEW)).apply {
                gravity = Gravity.CENTER; setPadding(B4.dp(c, 8), 0, B4.dp(c, 8), 0); isClickable = true
                setOnClickListener {
                    S.confirm(c, "تحذف السجل ده؟") { st.remove(o.optString("id")); reload() }
                }
            })
            list.addView(row)
            val note = o.optString("note")
            if (note.isNotBlank()) list.addView(B4.text(c, note + " · " + o.optString("date"), 10.5f, B4.muted(c, B4.Pal.NEW)))
            B4.hr(c, list, 0, 0)
        }
        S.note(c, list, "مفيش أي اتصال ببنك ولا حساب. الأرقام دي اللي إنت كتبتها بس، وبتتخزّن على جهازك.")
        B4.footer(c, col, "التبرعات منفصلة عن المصروف عشان تقدر تشوف الاتنين لوحدهم")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "محاسبتي", "ITM-0068 · دخل ومصروف وتبرع")
        col = c0; reload(); return sv
    }
}
