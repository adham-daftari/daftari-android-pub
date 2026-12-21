package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-13 — مؤشرات تقدم جذابة.
 *
 * اللي كان: `ProgressBar` الافتراضي في تلات شاشات، و«جذابة» حكم مش مقياس.
 * اللي هنا: أربع أدوات تقدم على نفس الهوية (حلقة · شريط · نقاط · مراحل)، كلها
 * بترسم بالكود وبتاخد ألوان الشاشة. الأرقام اللي في المعاينة معلَّمة «معاينة»،
 * وفي نفس الشاشة أرقام حقيقية من التطبيق نفسه (مسارات وأقسام).
 */
class SysBRing(c: Context, private var ratio: Float, private val arc: Int, private val track: Int, private var label: String) : View(c) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    fun set(v: Float, text: String) { ratio = v; label = text; invalidate() }

    override fun onMeasure(w: Int, h: Int) {
        val side = if (w > 0) w else B4.dp(context, 118)
        setMeasuredDimension(side, side)
    }

    override fun onDraw(canvas: Canvas) {
        val sw = B4.dp(context, 9).toFloat()
        p.strokeWidth = sw
        val pad = sw / 2f + B4.dp(context, 2)
        val box = RectF(pad, pad, width - pad, height - pad)
        p.color = track
        canvas.drawArc(box, 0f, 360f, false, p)
        p.color = arc
        canvas.drawArc(box, -90f, 360f * ratio.coerceIn(0f, 1f), false, p)
        t.color = arc
        t.textSize = B4.dp(context, 15).toFloat()
        t.isFakeBoldText = true
        val y = height / 2f - (t.descent() + t.ascent()) / 2f
        canvas.drawText(label, width / 2f, y, t)
    }
}

class Sys13 : Fragment() {

    private lateinit var col: LinearLayout
    private var demo = 65

    private fun dots(c: Context, total: Int, done: Int): View {
        val row = B4.hrow(c)
        for (i in 0 until total) {
            val v = View(c).apply {
                background = B4.rounded(c, if (i < done) B4.goldFill(c) else B4.line(c), 6)
            }
            row.addView(v, LinearLayout.LayoutParams(0, B4.dp(c, 10), 1f).apply { marginStart = B4.dp(c, 3) })
        }
        return row
    }

    private fun steps(c: Context, labels: List<String>, at: Int): View {
        val wrap = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val row = B4.hrow(c)
        labels.forEachIndexed { i, s ->
            val on = i <= at
            val cell = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            cell.addView(B4.text(c, if (on) "●" else "○", 14f, if (on) B4.gold(c) else B4.muted(c, B4.Pal.NEW)).apply { gravity = Gravity.CENTER })
            cell.addView(B4.text(c, s, 9.5f, if (on) B4.ink(c, B4.Pal.NEW) else B4.muted(c, B4.Pal.NEW)).apply { gravity = Gravity.CENTER })
            row.addView(cell)
        }
        wrap.addView(row)
        return wrap
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val ratio = demo / 100f

        val s = S.section(c, col, "الحلقة", "معاينة — حرّك القيمة وشوف الرسم", "◉")
        val ringRow = B4.hrow(c).apply { gravity = Gravity.CENTER }
        val ring = SysBRing(c, ratio, B4.gold(c), B4.line(c), SB.n(c, demo.toLong()) + "٪")
        ringRow.addView(ring, LinearLayout.LayoutParams(B4.dp(c, 118), B4.dp(c, 118)))
        s.addView(ringRow)
        val picks = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        listOf(0, 25, 50, 65, 100).forEach { v ->
            picks.addView(B4.text(c, SB.n(c, v.toLong()) + "٪", 11f, if (v == demo) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.muted(c, B4.Pal.NEW), bold = true).apply {
                gravity = Gravity.CENTER
                background = if (v == demo) B4.rounded(c, B4.blue(c, B4.Pal.NEW), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
                setPadding(B4.dp(c, 8), B4.dp(c, 6), B4.dp(c, 8), B4.dp(c, 6))
                isClickable = true
                setOnClickListener { demo = v; reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        s.addView(picks)
        S.note(c, s, "الحلقة بتتقاس من قيمة واحدة (0..1)؛ النص جواها بيتحسب من نفس القيمة، مش مكتوب.")

        val bars = S.section(c, col, "الشريط والنقاط", "نفس القيمة بأشكال مختلفة", "▤")
        bars.addView(B4.text(c, "شريط", 11f, B4.muted(c, B4.Pal.NEW)))
        bars.addView(B4.bar(c, ratio, 8))
        bars.addView(B4.text(c, "نقاط (12 خانة)", 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        bars.addView(dots(c, 12, Math.round(12 * ratio)))
        bars.addView(B4.text(c, "مراحل", 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        bars.addView(steps(c, listOf("بداية", "ربع", "نص", "تلات أرباع", "تم"), Math.min(4, Math.round(ratio * 4f))))

        val real = S.section(c, col, "أرقام حقيقية من التطبيق", "مش معاينة", "▦")
        val routes = try { com.daftari.app.ui.doors.Routes.labels.size } catch (e: Throwable) { 0 }
        val doors = SB.doors(c).size
        val off = SysBQuiet.offSet(c).size
        SB.kv(c, real, "شاشات مسجّلة في المسارات", SB.n(c, routes.toLong()))
        SB.kv(c, real, "أبواب في خريطة التموضع", SB.n(c, doors.toLong()))
        SB.kv(c, real, "أقسام موقوفة الآن", SB.n(c, off.toLong()) + " من " + SB.n(c, doors.toLong()), if (off > 0) B4.bad(c) else B4.ok(c))
        S.note(c, real, "الثلاثة دول مقروءين وقت فتح الشاشة: جدول المسارات وخريطة الأبواب وسياسة الإيقاف. لو واحد منهم اتغيّر، الرقم بيتغيّر معاه.")
        B4.footer(c, col, "أربع أدوات تقدم على نفس الهوية")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مؤشرات التقدم", "حلقة · شريط · نقاط · مراحل")
        col = c0; reload(); return sv
    }
}
