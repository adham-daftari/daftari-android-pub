package com.daftari.app.library

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/**
 * سهم صف بيشاور شمال، مرسوم بالمسار مش بحرف، عشان اتجاهه ما يتعكسش في RTL.
 */
class ChevronLeft(ctx: Context, color: Int, private val sizeDp: Int = 20, private val pointRight: Boolean = false) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }
    private val path = Path()
    private fun px(v: Float) = v * resources.displayMetrics.density
    override fun onMeasure(w: Int, h: Int) {
        val s = px(sizeDp.toFloat()).toInt()
        setMeasuredDimension(s, s)
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val inset = w * 0.32f
        path.reset()
        if (pointRight) {
            path.moveTo(inset, h * 0.20f); path.lineTo(w - inset, h * 0.50f); path.lineTo(inset, h * 0.80f)
        } else {
            path.moveTo(w - inset, h * 0.20f); path.lineTo(inset, h * 0.50f); path.lineTo(w - inset, h * 0.80f)
        }
        canvas.drawPath(path, paint)
    }
}
