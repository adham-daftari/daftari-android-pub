package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-08 — بطاقات ثلاثية الأبعاد خفيفة.
 *
 * العمق الحقيقي: `View.cameraDistance` (بالبكسل) + `rotationX/rotationY` بسيطة على الكارت.
 * القيمة المحفوظة بالـdp وبتتحوّل لبكسل وقت الرسم، عشان تفضل زي ما هي على أي كثافة شاشة.
 */
class Sys08 : Fragment() {
    private lateinit var col: LinearLayout

    private fun card(c: android.content.Context, title: String, body: String, deg: Int, depthDp: Int): View {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 20, B4.goldFill(c))
            setPadding(B4.dp(c, 14), B4.dp(c, 12), B4.dp(c, 14), B4.dp(c, 12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) }
            // النقطة الأساسية: الكاميرا بعيدة، فالميل يبان خفيف وما بيلخبطش النص.
            cameraDistance = B4.dp(c, depthDp).toFloat()
            rotationX = -deg.toFloat()
            rotationY = (deg / 2).toFloat()
            elevation = B4.dp(c, 3).toFloat()
        }
        box.addView(B4.text(c, title, 15f, B4.ink(c, B4.Pal.NEW), bold = true))
        box.addView(B4.text(c, body, 11.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        return box
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val on = SA.b(c, "s08_on", true)
        val deg = SA.i(c, "s08_deg", 4)
        val depth = SA.i(c, "s08_depth", 900)

        val s = S.section(c, col, "ميل الكروت", "قيمة واحدة تحكم الميل والعمق", "▦")
        B4.row(c, s, "تشغيل العمق", if (on) "مفعّل" else "مقفول", B4.toggle(c, on)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { SA.setB(c, "s08_on", !on); reload() }
        }
        s.addView(SA.slider(c, "زاوية الميل", 0, 12, deg) { v -> SA.setI(c, "s08_deg", v) })
        s.addView(SA.slider(c, "بُعد الكاميرا (dp)", 400, 2400, depth) { v -> SA.setI(c, "s08_depth", v) })
        S.kv(c, s, "الميل المطبَّق", if (on) SA.d(c, "−$deg° حول X · ${deg / 2}° حول Y") else "لا شيء", bold = true, color = if (on) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "بُعد الكاميرا بالبكسل", SA.d(c, B4.dp(c, depth).toString()) + " بكسل", bold = true)

        val p = S.section(c, col, "معاينة حية", "الكروت دي بترسم بنفس القيم", "◉")
        if (on) {
            p.addView(card(c, "الفجر", SA.d(c, "5:09 ص · بعد 42 دقيقة"), deg, depth))
            p.addView(card(c, "ورد اليوم", SA.d(c, "الجزء الأول · 4 صفحات"), deg, depth))
            p.addView(card(c, "أذكار الصباح", SA.d(c, "7 أذكار متبقية"), deg, depth))
        } else {
            p.addView(B4.text(c, "العمق مقفول — الكروت مستوية زي باقي الشاشات.", 12f, B4.muted(c, B4.Pal.NEW)))
        }
        S.note(c, p, "القيم دي محفوظة على جهازك. الميل بيفضل خفيف عن قصد، عشان النص ما يبقاش مايل للقراية.")
        B4.footer(c, col, "العمق بيتطبق على كروت الشاشة، ومش بيلمس مقاسات الخط")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "بطاقات ثلاثية الأبعاد", "SYS-08 · عمق وميل خفيف")
        col = c0; reload(); return sv
    }
}
