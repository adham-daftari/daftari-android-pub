package com.daftari.app.build.sys

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.build.blk4.B4

/**
 * SYS-24 — تخصيص نوع الخط.
 *
 * القايمة مش مكتوبة بإيد: هي عائلات `res/font` الموجودة فعلًا، وكل واحدة بتتحقق
 * بتحميلها؛ اللي ما بتحمّلش بتظهر «مش متاح» بدل ما تدّعي إنها شغالة.
 */
class Sys24 : Fragment() {
    private lateinit var col: LinearLayout

    private fun loaded(c: android.content.Context, key: String): Boolean = try {
        val id = when (key) {
            "amiri" -> R.font.amiri
            "hafs" -> R.font.kfgqpc_hafs
            "meem" -> R.font.daftari_meem
            "cairo_bold" -> R.font.cairo_bold
            "amiri_bold" -> R.font.amiri_bold
            else -> R.font.cairo
        }
        c.resources.getFont(id); true
    } catch (e: Throwable) { false }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = SA.s(c, "s24_font", "cairo")
        val tf: Typeface = SA.typeface(c, cur)

        val s = S.section(c, col, "نوع الخط", "العائلات اللي في التطبيق فعلًا", "✎")
        SA.chips(c, SA.FONTS.map { it.second }, SA.FONTS.indexOfFirst { it.first == cur }.coerceAtLeast(0)) { idx ->
            SA.setS(c, "s24_font", SA.FONTS[idx].first); SysAFont.invalidate(); reload()
        }.also { s.addView(it) }
        S.kv(c, s, "الخط الحالي", SA.label(c, cur), bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "الحالة", if (loaded(c, cur)) "محمَّل من ملفات التطبيق" else "مش متاح على الجهاز ده",
            bold = true, color = if (loaded(c, cur)) B4.ok(c) else B4.bad(c))

        val avail = S.section(c, col, "الملفات", "تحقق فعلي بتحميل كل ملف", "▤")
        SA.FONTS.forEach { (key, name) ->
            val ok = loaded(c, key)
            S.kv(c, avail, name, if (ok) "موجود" else "مفقود", color = if (ok) B4.ok(c) else B4.bad(c))
        }

        val p = S.section(c, col, "معاينة", "بنفس الخط المختار", "◉")
        listOf(22f, 17f, 13f).forEach { size ->
            p.addView(SA.sample(c, size, tf))
        }
        S.note(c, p, "المعاينة بنفس ملف الخط اللي هيتطبّق. الأرقام في الشاشة بتتحوّل بمنسّق التطبيق زي باقي الشاشات.")
        B4.footer(c, col, "الاختيار محفوظ على جهازك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "نوع الخط", "SYS-24 · اختيار عائلة الخط")
        col = c0; reload(); return sv
    }
}
