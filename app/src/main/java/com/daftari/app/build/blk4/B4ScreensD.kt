package com.daftari.app.build.blk4

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment

/** شاشات ٩٤–٩٨: التقويم الهجري · المؤقتات · الحاسبة · السبحة · القبلة */

/** بوصلة القبلة: دايرة ذهبية + علامات + سهم عند الزاوية. */
class B4Compass(c: Context, private var deg: Float) : View(c) {
    fun setDeg(v: Float) { deg = v }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    override fun onMeasure(w: Int, h: Int) {
        val ww = MeasureSpec.getSize(w); val hh = MeasureSpec.getSize(h)
        val side = if (ww > 0 && hh > 0) minOf(ww, hh) else if (ww > 0) ww else B4.dp(context, 300)
        setMeasuredDimension(side, side)
    }
    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val rad = (minOf(width, height) / 2f) - B4.dp(context, 6)
        p.style = Paint.Style.STROKE; p.strokeWidth = B4.dp(context, 1).toFloat(); p.color = B4.goldFill(context)
        canvas.drawCircle(cx, cy, rad, p)
        t.textSize = B4.dp(context, 11).toFloat(); t.color = B4.muted(context, B4.Pal.NEW)
        canvas.drawText("شمال", cx, cy - rad - B4.dp(context, 4), t)
        canvas.drawText("جنوب", cx, cy + rad + B4.dp(context, 14), t)
        canvas.drawText("شرق", cx + rad + B4.dp(context, 14), cy + B4.dp(context, 4), t)
        canvas.drawText("غرب", cx - rad - B4.dp(context, 14), cy + B4.dp(context, 4), t)
        p.style = Paint.Style.FILL; p.color = B4.goldFill(context)
        for (i in 0 until 24) {
            val a = Math.toRadians(i * 15.0)
            val r1 = rad - B4.dp(context, if (i % 6 == 0) 12 else 6)
            val r2 = rad - B4.dp(context, 1)
            canvas.drawLine(cx + (Math.cos(a) * r1).toFloat(), cy + (Math.sin(a) * r1).toFloat(),
                cx + (Math.cos(a) * r2).toFloat(), cy + (Math.sin(a) * r2).toFloat(), p)
        }
        val needle = Path().apply {
            val a = Math.toRadians((deg - 90).toDouble())
            val dx = Math.cos(a).toFloat(); val dy = Math.sin(a).toFloat()
            val px = -dy; val py = dx
            moveTo(cx + dx * rad * 0.72f, cy + dy * rad * 0.72f)
            lineTo(cx + px * B4.dp(context, 10), cy + py * B4.dp(context, 10))
            lineTo(cx - dx * rad * 0.30f, cy - dy * rad * 0.30f)
            lineTo(cx - px * B4.dp(context, 10), cy - py * B4.dp(context, 10))
            close()
        }
        canvas.drawPath(needle, p)
        p.color = B4.ink(context, B4.Pal.NEW); canvas.drawCircle(cx, cy, B4.dp(context, 4).toFloat(), p)
    }
}


