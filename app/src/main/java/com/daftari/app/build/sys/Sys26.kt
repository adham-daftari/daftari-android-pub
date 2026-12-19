package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-26 — تخصيص ترتيب الصفحة الرئيسية.
 *
 * الأقسام دي هي أقسام الرئيسية الفعلية بترتيبها في `HomeFragment.draw`: الرأس والمواقيت،
 * آية وحديث اليوم، شريط إنجاز اليوم، شبكة الوحدات. الترتيب بيتحفظ ويقراه الباتش اللي
 * في مؤجَّل.
 */
class Sys26 : Fragment() {
    private lateinit var col: LinearLayout

    private val sections = listOf(
        "prayer" to "المواقيت والأذان",
        "texts" to "آية وحديث اليوم",
        "progress" to "شريط إنجاز اليوم",
        "units" to "شبكة الوحدات"
    )

    private fun order(c: android.content.Context): MutableList<String> {
        val saved = SA.list(c, "s26_sections")
        val keys = sections.map { it.first }
        val head = saved.filter { it in keys }.distinct()
        return (head + keys.filter { it !in head }).toMutableList()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = order(c)

        val s = S.section(c, col, "ترتيب الأقسام", "من فوق لتحت زي ما هيظهر في الرئيسية", "▤")
        cur.forEachIndexed { idx, key ->
            val name = sections.firstOrNull { it.first == key }?.second ?: key
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            row.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + name, 13f, B4.ink(c), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            fun arrow(glyph: String, on: Boolean, delta: Int) = B4.text(c, glyph, 15f, if (on) B4.blue(c) else B4.line(c), bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(B4.dp(c, 10), B4.dp(c, 2), B4.dp(c, 10), B4.dp(c, 2))
                isClickable = on
                if (on) setOnClickListener {
                    val l = order(c); val i = l.indexOf(key); val j = i + delta
                    if (j in l.indices) { val t = l[i]; l[i] = l[j]; l[j] = t; SA.setList(c, "s26_sections", l); reload() }
                }
            }
            row.addView(arrow("▲", idx > 0, -1))
            row.addView(arrow("▼", idx < cur.size - 1, 1))
            s.addView(row)
            B4.hr(c, s, 0, 0)
        }

        val p = S.section(c, col, "معاينة الترتيب", "اللي هيتطبّق على الرئيسية", "◉")
        cur.forEach { key ->
            val name = sections.firstOrNull { it.first == key }?.second ?: key
            p.addView(B4.text(c, name, 13f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
        }
        p.addView(B4.button(c, "إعادة الترتيب الأصلي", filled = false) {
            SA.setList(c, "s26_sections", sections.map { it.first }); reload()
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } })
        S.note(c, p, "الترتيب محفوظ على جهازك بالكامل. أول قسم هو اللي بيظهر فوق الشاشة مباشرة.")
        B4.footer(c, col, "الرأس والمواقيت بيفضلوا أول حاجة لو مش مختار غير كده")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ترتيب الرئيسية", "SYS-26 · ترتيب الأقسام")
        col = c0; reload(); return sv
    }
}
