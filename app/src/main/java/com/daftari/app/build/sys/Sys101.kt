package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-101 — قشرة زخرفية لكل باب من الأبواب الثمانية.
 *
 * اللي كان: `DoorIcons` بيرسم أيقونة لكل باب وبس. اللي هنا: **قشرة** كاملة —
 * إطار مزدوج + أربع وريدات في الأركان + زاوية مشطوفة، والأيقونة جواها. القشرة
 * بتتغير مع الباب في الزخرفة المركزية، والهيكل واحد عشان الثمانية يبقوا عائلة.
 *
 * كلها مرسومة بالكود: مفيش صور، فبتكبر على أي شاشة من غير ما تتقطّع.
 */
object SysBShells {

    /** الأبواب الثمانية — نفس معرّفات DoorIcons. */
    val ids: List<String> = listOf("worship", "quran", "knowledge", "dhikr", "seasons", "money", "family", "life")

    fun label(id: String): String = when (id) {
        "worship" -> "العبادة"
        "quran" -> "القرآن"
        "knowledge" -> "العلم"
        "dhikr" -> "الأذكار"
        "seasons" -> "المواسم"
        "money" -> "المال"
        "family" -> "الأسرة"
        "life" -> "الحياة"
        else -> id
    }

    /** قشرة واحدة: إطار + أركان + أيقونة الباب في النص. */
    fun draw(cv: Canvas, id: String, l: Float, t: Float, w: Float, h: Float, color: Int, p: Paint) {
        p.style = Paint.Style.STROKE
        p.color = color
        p.strokeWidth = w * 0.012f
        val r = w * 0.12f
        cv.drawRoundRect(l, t, l + w, t + h, r, r, p)
        p.strokeWidth = w * 0.006f
        val i = w * 0.055f
        cv.drawRoundRect(l + i, t + i, l + w - i, t + h - i, r * 0.8f, r * 0.8f, p)

        // وريدات الأركان الأربعة
        p.style = Paint.Style.FILL
        val d = w * 0.035f
        val corners = arrayOf(floatArrayOf(l + i, t + i), floatArrayOf(l + w - i, t + i), floatArrayOf(l + i, t + h - i), floatArrayOf(l + w - i, t + h - i))
        for (k in corners) {
            val path = Path()
            path.moveTo(k[0], k[1] - d)
            path.lineTo(k[0] + d, k[1])
            path.lineTo(k[0], k[1] + d)
            path.lineTo(k[0] - d, k[1])
            path.close()
            cv.drawPath(path, p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = w * 0.012f
        SysBIcons.draw(cv, id, l + w / 2f, t + h / 2f, (if (w < h) w else h) * 0.26f, p)
    }
}

/** عرض قشرة باب واحد. */
class SysBShellView(c: Context, private val id: String, private val color: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val pad = B4.dp(context, 2).toFloat()
        SysBShells.draw(canvas, id, pad, pad, width - pad * 2, height - pad * 2, color, p)
    }
}

class Sys101 : Fragment() {

    private lateinit var col: LinearLayout

    private fun cell(c: Context, id: String): View {
        val v = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = B4.dp(c, 10) }
        }
        v.addView(SysBShellView(c, id, B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(-1, B4.dp(c, 108)))
        v.addView(B4.text(c, SysBShells.label(id), 10.5f, B4.muted(c, B4.Pal.NEW)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 4), 0, 0)
        })
        return v
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val sub = SB.n(c, SysBShells.ids.size.toLong()) + " قشرة على هيكل واحد"
        SB.banner(c, col, sub, B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "القشور", "إطار مزدوج · أربع وريدات · أيقونة الباب", "◧")
        var row = B4.hrow(c)
        var i = 0
        SysBShells.ids.forEach { id ->
            row.addView(cell(c, id)); i++
            if (i % 2 == 0) { s.addView(row); row = B4.hrow(c) }
        }
        if (i % 2 != 0) s.addView(row)

        val w = S.section(c, col, "المقاس", "نفس القشرة على عرضين", "▦")
        val wide = SysBShellView(c, "quran", B4.ink(c, B4.Pal.NEW))
        w.addView(wide, LinearLayout.LayoutParams(-1, B4.dp(c, 150)))
        val narrow = SysBShellView(c, "quran", B4.ink(c, B4.Pal.NEW))
        w.addView(narrow, LinearLayout.LayoutParams(B4.dp(c, 140), B4.dp(c, 100)).apply { topMargin = B4.dp(c, 10) })
        S.note(c, w, "القشرة بتتحسب من العرض والارتفاع وقت الرسم (strokeWidth نسبة من العرض)، فمفيش سماكة بتغلظ على الشاشات الكبيرة.")

        val r = S.section(c, col, "الحد", "اللي مش في الباب", "⚑")
        S.note(c, r, "القشرة دي إطار للعرض. ربطها ببطاقات الأبواب في الرئيسية لسه مش موصول — والربط ده في شاشة الرئيسية مش هنا.")
        B4.footer(c, col, "8 قشور · هيكل واحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قشور الأبواب", "قشرة زخرفية لكل باب من الثمانية")
        col = c0; reload(); return sv
    }
}
