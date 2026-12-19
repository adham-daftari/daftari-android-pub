package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/** SYS-27 — تخصيص ظهور الاختصارات: أي وحدات تظهر في شريط الاختصارات، وبأي ترتيب. */
class Sys27 : Fragment() {
    private lateinit var col: LinearLayout
    private val max = 6

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val chosen = SA.list(c, "s27_short")
        val labels = SysAHome.allLabels()

        val s = S.section(c, col, "شريط الاختصارات", "حتى " + SA.d(c, max.toString()) + " اختصارات", "◈")
        S.kv(c, s, "المختار", SA.d(c, chosen.size.toString()) + " من " + SA.d(c, max.toString()),
            bold = true, color = if (chosen.isEmpty()) B4.muted(c) else B4.gold(c))
        chosen.forEachIndexed { idx, l ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 5), 0, B4.dp(c, 5)) }
            row.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + l, 13f, B4.ink(c), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "✕", 14f, B4.bad(c), bold = true).apply {
                gravity = Gravity.CENTER; setPadding(B4.dp(c, 8), 0, B4.dp(c, 8), 0); isClickable = true
                setOnClickListener { val l2 = SA.list(c, "s27_short"); l2.remove(l); SA.setList(c, "s27_short", l2); reload() }
            })
            s.addView(row)
        }
        if (chosen.isEmpty()) S.empty(c, s, "مفيش اختصار مختار — الشريط مش هيظهر")

        val pick = S.section(c, col, "الوحدات المتاحة", "دوس عشان تضيف أو تشيل", "▦")
        labels.forEach { l ->
            val on = l in chosen
            val row = B4.hrow(c).apply {
                setPadding(0, B4.dp(c, 7), 0, B4.dp(c, 7)); isClickable = true
                setOnClickListener {
                    val cur = SA.list(c, "s27_short")
                    if (on) cur.remove(l) else if (cur.size < max) cur.add(l)
                    SA.setList(c, "s27_short", cur); reload()
                }
            }
            row.addView(B4.text(c, l, 13f, if (on) B4.ink(c) else B4.muted(c), bold = on),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.pill(c, if (on) "مضاف" else "إضافة", on = on, small = true))
            pick.addView(row)
            B4.hr(c, pick, 0, 0)
        }
        S.note(c, pick, "لما توصل للحد الأقصى، الاختيار الجديد ما بيتضافش — لازم تشيل واحد الأول.")
        B4.footer(c, col, "الشريط بيقرا الاختيار ده من الإعدادات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الاختصارات", "SYS-27 · اللي يظهر واللي يتشال")
        col = c0; reload(); return sv
    }
}
