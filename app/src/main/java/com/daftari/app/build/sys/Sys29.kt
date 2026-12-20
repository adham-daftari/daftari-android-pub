package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/** SYS-29 — تخصيص المسافات بين العناصر: مسافة واحدة تحكم الفراغ بين الكروت والنصوص. */
class Sys29 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val gap = SA.i(c, "s29_gap", 12)
        val inner = SA.i(c, "s29_inner", 14)
        val density = c.resources.displayMetrics.density

        val s = S.section(c, col, "المسافات", "بالـdp — بتتحوّل لبكسل وقت الرسم", "⇕")
        s.addView(SA.slider(c, "بين العناصر", 0, 24, gap) { v -> SA.setI(c, "s29_gap", v) })
        s.addView(SA.slider(c, "الحشو الداخلي", 4, 24, inner) { v -> SA.setI(c, "s29_inner", v) })
        S.kv(c, s, "المسافة بين العناصر", SA.d(c, gap.toString()) + " dp · " + SA.d(c, (gap * density).toInt().toString()) + " بكسل", bold = true)
        S.kv(c, s, "الحشو الداخلي", SA.d(c, inner.toString()) + " dp · " + SA.d(c, (inner * density).toInt().toString()) + " بكسل", bold = true)
        S.kv(c, s, "كثافة الشاشة", SA.d(c, String.format(java.util.Locale.US, "%.2f", density)) + "×", bold = true, color = B4.gold(c))

        val p = S.section(c, col, "معاينة", "نفس القيم المحفوظة", "◉")
        repeat(3) { n ->
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 18, B4.line(c))
                setPadding(B4.dp(c, inner), B4.dp(c, inner), B4.dp(c, inner), B4.dp(c, inner))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, gap) }
            }
            box.addView(B4.text(c, "عنصر " + SA.d(c, (n + 1).toString()), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            box.addView(B4.text(c, "سطر توضيحي جوه العنصر", 11.5f, B4.muted(c, B4.Pal.NEW)).apply {
                setPadding(0, B4.dp(c, 4), 0, 0)
            })
            p.addView(box)
        }
        S.note(c, p, "المسافات بتتقاس بالـdp، فالشكل ثابت على أي شاشة. القيم دي بقت محفوظة وتقراها شاشات الباب.")
        B4.footer(c, col, "مسافة كبيرة = تنفّس أكتر، ومسافة صغيرة = محتوى أكتر في الشاشة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المسافات", "SYS-29 · الفراغ بين العناصر")
        col = c0; reload(); return sv
    }
}
