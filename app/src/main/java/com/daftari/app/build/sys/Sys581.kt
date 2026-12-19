package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0581 — وضعان: «مبسّط» و«كامل».
 *
 * المفتاح بيتحفظ في التفضيلات، والشاشات اللي بتقراه (شاشات المسار ده) بتخفي الزيادة في
 * الوضع المبسّط. **التبديل ما بيحذفش بيانات** — بيغيّر العرض بس، وده مكتوب على الشاشة.
 */
class Sys581 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val simple = p.getBool("s581_simple", false)
        val s = S.section(c, col, "وضع العرض", "مبسّط أو كامل", "◈")
        S.kv(c, s, "الوضع الحالي", if (simple) "مبسّط" else "كامل", bold = true, color = B4.gold(c))
        S.kv(c, s, "البيانات", "زي ما هي — التبديل ما بيمسحش حاجة", bold = true, color = B4.ok(c))
        S.note(c, s, "الوضع المبسّط بيخفي التفاصيل الزيادة من العرض. الشاشات اللي لسه ما بتقراش المفتاح بتفضل زي ما هي.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "اختر", "بيتحفظ على الجهاز", "◇")
        val row = B4.hrow(c)
        for ((i, label) in listOf("مبسّط", "كامل").withIndex()) {
            val on = (i == 0) == simple
            val t = B4.chip(c, label, on)
            t.isClickable = true
            t.setOnClickListener {
                p.putBool("s581_simple", i == 0)
                reload()
            }
            row.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        card.addView(row)

        val diff = B4.card(c, col)
        B4.cardHead(c, diff, "الفرق", "إيه اللي بيتخفي", "◇")
        B4.tableHead(c, diff, listOf("العنصر", "مبسّط", "كامل"))
        B4.tableRow(c, diff, listOf("الأساسيات", "ظاهر", "ظاهر"))
        B4.tableRow(c, diff, listOf("الإحصاءات والعدادات", "مخفي", "ظاهر"))
        B4.tableRow(c, diff, listOf("السجلات والتفاصيل", "مخفي", "ظاهر"))
        B4.tableRow(c, diff, listOf("البيانات", "محفوظة", "محفوظة"))

        B4.footer(c, col, "تبديل عرض · بلا حذف")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "وضع العرض", "ITM-0581 · مبسّط وكامل")
        col = c0
        reload()
        return sv
    }
}
