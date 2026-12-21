package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.ui.design.UnitGrid

/**
 * SYS-32 — لوحة رئيسية بوحدات قابلة للإضافة والترتيب.
 *
 * الوحدات نفسها من `Modules.ALL` (مفيش قايمة تانية)، والترتيب والإخفاء بيتحفظوا في
 * `SysAHome` اللي الرئيسية بتقراه. المعاينة بتستخدم `UnitGrid` — نفس شبكة الرئيسية.
 */
class Sys32 : Fragment() {
    private lateinit var col: LinearLayout

    private fun shown(c: android.content.Context): MutableList<String> =
        SysAHome.apply(SA.list(c, SysAHome.KEY_ORDER), SA.list(c, SysAHome.KEY_HIDDEN), SysAHome.allLabels())
            .toMutableList()

    private fun hidden(c: android.content.Context): MutableList<String> = SA.list(c, SysAHome.KEY_HIDDEN)

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val list = shown(c)
        val hid = hidden(c)

        val head = S.section(c, col, "لوحة الوحدات", "الظاهر: " + SA.d(c, list.size.toString()) +
            " · المخفي: " + SA.d(c, hid.size.toString()), "▦")
        S.kv(c, head, "كل الوحدات في التطبيق", SA.d(c, SysAHome.allLabels().size.toString()), bold = true)
        head.addView(B4.button(c, "معاينة الشبكة زي الرئيسية", filled = false) {
            SA.push(this, Sys32Preview())
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } })

        val order = S.section(c, col, "الترتيب", "طلع أو نزّل الوحدة", "⇅")
        list.forEachIndexed { idx, label ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            row.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + label, 13f, B4.ink(c), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            fun act(glyph: String, on: Boolean, delta: Int, color: Int) = B4.text(c, glyph, 15f, if (on) color else B4.fgOn(c, B4.navy(c), B4.line(c)), bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(B4.dp(c, 9), B4.dp(c, 2), B4.dp(c, 9), B4.dp(c, 2))
                isClickable = on
                if (on) setOnClickListener {
                    val l = shown(c); val i = l.indexOf(label); val j = i + delta
                    if (j in l.indices) { val t = l[i]; l[i] = l[j]; l[j] = t; SA.setList(c, SysAHome.KEY_ORDER, l); reload() }
                }
            }
            row.addView(act("▲", idx > 0, -1, B4.blue(c)))
            row.addView(act("▼", idx < list.size - 1, 1, B4.blue(c)))
            row.addView(act("✕", true, 0, B4.bad(c)).apply {
                setOnClickListener {
                    val h = hidden(c); if (label !in h) h.add(label); SA.setList(c, SysAHome.KEY_HIDDEN, h); reload()
                }
            })
            order.addView(row)
            B4.hr(c, order, 0, 0)
        }

        val add = S.section(c, col, "المخفي", "دوس عشان ترجّعه", "＋")
        if (hid.isEmpty()) S.empty(c, add, "مفيش وحدة مخفية — كل الوحدات ظاهرة")
        hid.toList().forEach { label ->
            val row = B4.hrow(c).apply {
                setPadding(0, B4.dp(c, 7), 0, B4.dp(c, 7)); isClickable = true
                setOnClickListener {
                    val h = hidden(c); h.remove(label); SA.setList(c, SysAHome.KEY_HIDDEN, h); reload()
                }
            }
            row.addView(B4.text(c, label, 13f, B4.muted(c)), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.pill(c, "إرجاع", small = true))
            add.addView(row)
            B4.hr(c, add, 0, 0)
        }
        add.addView(B4.button(c, "إظهار الكل وترتيب الأصل", filled = false) {
            SA.setList(c, SysAHome.KEY_HIDDEN, emptyList())
            SA.setList(c, SysAHome.KEY_ORDER, SysAHome.allLabels()); reload()
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })
        B4.footer(c, col, "الرئيسية بتقرا نفس الترتيب ده — مفيش قايمة وحدات تانية")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "لوحة الوحدات", "SYS-32 · إضافة وترتيب")
        col = c0; reload(); return sv
    }
}

/** معاينة حقيقية للشبكة اللي هتظهر في الرئيسية — نفس المكوّن ونفس الترتيب. */
class Sys32Preview : Fragment() {
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, col) = B4.screen(c, "شبكة الرئيسية", "SYS-32 · معاينة الترتيب المحفوظ")
        val card = B4.card(c, col)
        B4.cardHead(c, card, "الوحدات", SA.d(c, SysAHome.units(c).size.toString()) + " وحدة", "▦")
        val units = SysAHome.units(c).map { UnitGrid.Unit(it.label, it.icon, it.make) }
        if (units.isEmpty()) S.empty(c, card, "مفيش وحدة ظاهرة — ارجع للوحة الوحدات")
        else card.addView(UnitGrid.build(c, units, 3) { f -> SA.push(this, f) })
        B4.footer(c, col, "أي وحدة هنا بتفتح شاشتها الحقيقية")
        return sv
    }
}
