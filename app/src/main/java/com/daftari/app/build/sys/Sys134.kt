package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-134 — شاشات قابلة للطي بمخطط المفصلة.
 *
 * الشاشة بتقيس النافذة الحقيقية (`WindowMetrics` على أندرويد ١١+)، وبتورّي معاينة
 * تقسيم بعمودين بمقدار مفصلة يحدده المستخدم — نفس المقاس اللي هيتطبّق على المصحف والتفسير.
 */
class Sys134 : Fragment() {
    private lateinit var col: LinearLayout

    private fun bounds(c: Context): Rect {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val wm = c.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
                return wm.currentWindowMetrics.bounds
            } catch (e: Throwable) { }
        }
        val dm = c.resources.displayMetrics
        return Rect(0, 0, dm.widthPixels, dm.heightPixels)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cfg = c.resources.configuration
        val b = bounds(c)
        val wDp = cfg.screenWidthDp
        val hDp = cfg.screenHeightDp
        val sw = cfg.smallestScreenWidthDp
        val hinge = SA.i(c, "s134_hinge", 6)
        val twoPane = SA.b(c, "s134_two", true)

        val s = S.section(c, col, "قياس الشاشة", "من النافذة الحالية", "▭")
        S.kv(c, s, "بالبكسل", SA.d(c, b.width().toString()) + " × " + SA.d(c, b.height().toString()), bold = true)
        S.kv(c, s, "بالـdp", SA.d(c, wDp.toString()) + " × " + SA.d(c, hDp.toString()), bold = true, color = B4.gold(c))
        S.kv(c, s, "أصغر عرض", SA.d(c, sw.toString()) + " dp")
        S.kv(c, s, "نسبة العرض للارتفاع", SA.d(c, String.format(java.util.Locale.US, "%.2f", wDp.toDouble() / hDp.coerceAtLeast(1))), bold = true)
        val wide = wDp >= 600
        S.kv(c, s, "التصنيف", if (wide) "شاشة كبيرة — تنفع عمودين" else "شاشة هاتف — عمود واحد",
            bold = true, color = if (wide) B4.ok(c) else B4.muted(c, B4.Pal.NEW))

        val h = S.section(c, col, "المفصلة", "المسافة اللي بتتقسّم عليها الشاشة", "◫")
        B4.row(c, h, "تخطيط بعمودين", "المصحف والتفسير جنب بعض", B4.toggle(c, twoPane)).also {
            h.getChildAt(h.childCount - 1).setOnClickListener { SA.setB(c, "s134_two", !twoPane); reload() }
        }
        h.addView(SA.slider(c, "عرض المفصلة", 0, 40, hinge) { v -> SA.setI(c, "s134_hinge", v) })
        S.kv(c, h, "عرض المفصلة", SA.d(c, hinge.toString()) + " dp", bold = true)
        S.kv(c, h, "عرض كل عمود", SA.d(c, ((wDp - hinge) / 2).coerceAtLeast(0).toString()) + " dp", bold = true)

        val p = S.section(c, col, "معاينة", "الشكل على الشاشة دي", "◉")
        val frame = B4.hrow(c).apply {
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 14)
            setPadding(B4.dp(c, 6), B4.dp(c, 6), B4.dp(c, 6), B4.dp(c, 6))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
        }
        if (twoPane) {
            val left = B4.text(c, "المصحف", 12f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                gravity = Gravity.CENTER
                background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 10)
                setPadding(0, B4.dp(c, 22), 0, B4.dp(c, 22))
            }
            val right = B4.text(c, "التفسير", 12f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                gravity = Gravity.CENTER
                background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 10)
                setPadding(0, B4.dp(c, 22), 0, B4.dp(c, 22))
            }
            frame.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
            if (hinge > 0) frame.addView(View(c).apply {
                setBackgroundColor(B4.navy(c, B4.Pal.NEW))
                layoutParams = LinearLayout.LayoutParams(B4.dp(c, hinge), B4.dp(c, 60))
            })
            frame.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        } else {
            frame.addView(B4.text(c, "عمود واحد — المصحف فوق والتفسير تحته", 12f, B4.ink(c, B4.Pal.NEW)).apply {
                gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 26), 0, B4.dp(c, 26))
            }, LinearLayout.LayoutParams(-1, -2))
        }
        p.addView(frame)
        S.note(c, p, "القياس من النافذة الحالية، والمعاينة بتحسب عرض كل عمود من عرض الشاشة الفعلي ناقص المفصلة. التخطيط ده بيتطبق على المصحف والتفسير لما يبقى الجهاز عريض.")
        B4.footer(c, col, "لو الجهاز مش قابل للطي، الشاشة بتفضل تقيس عادي وتقول إنه عمود واحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الشاشات القابلة للطي", "SYS-134 · المفصلة والعمودين")
        col = c0; reload(); return sv
    }
}
