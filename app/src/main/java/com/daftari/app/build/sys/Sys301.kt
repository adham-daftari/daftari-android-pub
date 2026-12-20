package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content
import org.json.JSONArray

/**
 * ITM-0301 — أخلاق المسلم.
 *
 * أسماء الأخلاق الثمانية ثابتة (أسماء، مش نصوص). النص الشرعي لكل خلق — آية وحديث وقصة —
 * بييجي من `library2/akhlaq.json` بمصدره، واللي مش موجود بيبان «مش متاح».
 * **تمرين الأسبوع** بيكتبه المستخدم بنفسه، وبيتسجّل محليًا.
 */
class Sys301 : Fragment() {
    private lateinit var col: LinearLayout
    private var sel = 0

    private val names = listOf("الصدق", "الأمانة", "الحياء", "الصبر", "الشكر", "التواضع", "العدل", "الإحسان")
    private val kinds = listOf("آية", "حديث", "قصة")

    private fun weekDays(): List<String> {
        val out = ArrayList<String>()
        val today = java.time.LocalDate.now()
        for (i in 6 downTo 0) out.add(today.minusDays(i.toLong()).toString())
        return out
    }

    private fun done(name: String): MutableSet<String> {
        val raw = S.prefs(requireContext()).get("s301_days_" + name, "")
        val set = HashSet<String>()
        if (raw.isNotBlank()) try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) set.add(a.optString(i))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return set
    }

    private fun saveDone(name: String, set: Set<String>) {
        val a = JSONArray()
        for (d in set) a.put(d)
        S.prefs(requireContext()).put("s301_days_" + name, a.toString())
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "أخلاق المسلم", "كل خلق: آية · حديث · قصة · تمرين أسبوع", "◈")
        S2.guardRow(c, s, "نصوص معتمدة وظاهرة", Content.audit(c, "akhlaq"))
        S.note(c, s, "الأسماء ثابتة، والنصوص من الملف بمصادرها. اللي بلا مصدر مش بيتعرض — مش بنخترع نص.")

        col.addView(S2.chips(c, names, sel) { i -> sel = i; reload() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val name = names[sel]
        val card = B4.card(c, col)
        B4.cardHead(c, card, name, "ما ينفعش يبقى كلام من غير دليل", "◆")
        for (k in kinds) {
            val items = Content.ofTag(c, "akhlaq", name).filter { it.tags.contains(k) }
            if (items.isEmpty()) {
                // 18 ديسمبر 2026: «TODO(مصدر)» كلام مبرمج على شاشة. الخانة اللي بلا
                // مصدر بتقول «مش متاح» زي ContentEngine، مش بتعلن عن TODO.
                S.kv(c, card, k, "مش متاح", bold = true, color = B4.muted(c, B4.Pal.NEW))
            } else for (e in items) {
                card.addView(B4.text(c, k + ": " + e.body, 13f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
                card.addView(B4.text(c, "المصدر: " + e.source, 10.5f, B4.muted(c, B4.Pal.NEW)))
            }
        }

        val ex = B4.card(c, col)
        B4.cardHead(c, ex, "تمرين الأسبوع", "تكتبه أنت — مش نص جاهز مني", "◇")
        val mine = S.prefs(c).get("s301_ex_" + name, "")
        S.kv(c, ex, "تمرينك", if (mine.isBlank()) "لسه ما كتبتش" else mine, bold = true)
        ex.addView(B4.button(c, "اكتب تمرين الأسبوع") {
            S.ask(requireContext(), "تمرين «" + name + "»", listOf("التمرين" to mine)) { v ->
                S.prefs(requireContext()).put("s301_ex_" + name, v[0]); reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val days = weekDays()
        val set = done(name)
        val row = B4.hrow(c)
        for (d in days) {
            val on = set.contains(d)
            val label = if (on) "✓" else com.daftari.app.U.weekdayShort(java.time.LocalDate.parse(d))
            val t = B4.chip(c, label, on)
            t.isClickable = true
            t.setOnClickListener {
                val now = done(name)
                if (now.contains(d)) now.remove(d) else now.add(d)
                saveDone(name, now)
                reload()
            }
            row.addView(t, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        ex.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        S.kv(c, ex, "أيام الأسبوع اللي عملت فيها", S2.n(set.size) + " من " + S2.n(days.size), bold = true)
        S.note(c, ex, "الأيام بتتحفظ على الجهاز. مفيش رسائل تأنيب — اللي فات مش بيتمسح، ولو رجعت بيكمّل من مكانه.")

        B4.footer(c, col, "أسماء الأخلاق من البند · النصوص من الملف بمصادرها")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أخلاق المسلم", "ITM-0301 · آية وحديث وقصة وتمرين")
        col = c0
        reload()
        return sv
    }
}
