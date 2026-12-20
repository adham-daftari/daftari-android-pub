package com.daftari.app.build.sys

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/** SYS-25 — تخصيص شكل البطاقات: استدارة الحواف، الحدّ الذهبي، ولون الورق. */
class Sys25 : Fragment() {
    private lateinit var col: LinearLayout

    private fun fillOf(c: android.content.Context, key: String): Int = when (key) {
        "cream" -> B4.cream(c, B4.Pal.NEW)
        "soft" -> B4.soft(c, B4.Pal.NEW)
        "navy" -> B4.navy(c, B4.Pal.NEW)
        else -> B4.cream(c, B4.Pal.NEW)
    }

    private fun inkOf(c: android.content.Context, key: String): Int = if (key == "navy") B4.cream(c, B4.Pal.NEW) else B4.ink(c, B4.Pal.NEW)

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val r = SA.i(c, "s25_r", 22)
        val border = SA.b(c, "s25_border", true)
        val fill = SA.s(c, "s25_fill", "cream")
        val lift = SA.b(c, "s25_lift", true)

        val s = S.section(c, col, "شكل البطاقة", "تغيير واحد بيسري على كل الكروت", "▤")
        s.addView(SA.slider(c, "استدارة الحواف", 0, 32, r) { v -> SA.setI(c, "s25_r", v) })
        B4.row(c, s, "حدّ ذهبي", "خط رفيع حوالين البطاقة", B4.toggle(c, border)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { SA.setB(c, "s25_border", !border); reload() }
        }
        B4.row(c, s, "ظل خفيف", "رفع البطاقة عن الخلفية", B4.toggle(c, lift)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { SA.setB(c, "s25_lift", !lift); reload() }
        }
        val fills = listOf("cream" to "كريمي", "soft" to "رملي", "navy" to "كحلي")
        s.addView(SA.chips(c, fills.map { it.second }, fills.indexOfFirst { it.first == fill }.coerceAtLeast(0)) { idx ->
            SA.setS(c, "s25_fill", fills[idx].first); reload()
        })

        val p = S.section(c, col, "معاينة", "بنفس القيم المحفوظة", "◉")
        repeat(2) { n ->
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = GradientDrawable().apply {
                    setColor(fillOf(c, fill)); cornerRadius = B4.dp(c, r).toFloat()
                    if (border) setStroke(B4.dp(c, 1), B4.goldFill(c))
                }
                setPadding(B4.dp(c, 16), B4.dp(c, 12), B4.dp(c, 16), B4.dp(c, 12))
                if (lift) elevation = B4.dp(c, 4).toFloat()
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) }
            }
            box.addView(B4.text(c, if (n == 0) "بطاقة تجريبية" else "بطاقة تانية", 15f, inkOf(c, fill), bold = true))
            box.addView(B4.text(c, "الشكل ده هو اللي هيتطبق على كروت الشاشات.", 11.5f,
                if (fill == "navy") B4.onNavySoft(c) else B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            p.addView(box)
        }
        S.kv(c, p, "الاستدارة بالبكسل", SA.d(c, B4.dp(c, r).toString()) + " بكسل", bold = true)
        S.note(c, p, "الحواف بتتقاس بالـdp وبتتحوّل لبكسل، فالشكل واحد على أي شاشة.")
        B4.footer(c, col, "الإعداد محفوظ على جهازك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "شكل البطاقات", "SYS-25 · الحواف والحدّ والورق")
        col = c0; reload(); return sv
    }
}
