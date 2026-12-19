package com.daftari.app.ui.misc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.daftari.app.R

/**
 * قرص القبلة: **القرص بيلف مع البوصلة** (الشمال بيفضل في مكانه الحقيقي على الشاشة)،
 * و**السهم مثبت على اتجاه القبلة**. من غير دوران القرص، السهم بيلف لوحده والمستخدم
 * مش عارف هو بيلف التليفون ولا السهم بيغلط.
 */
class CompassView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    var qiblaAngle = 0f
        set(v) { field = v; invalidate() }
    var heading = 0f
        set(v) { field = v; invalidate() }

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.navy); style = Paint.Style.STROKE; strokeWidth = 5f
    }
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.muted); style = Paint.Style.STROKE; strokeWidth = 2.5f
    }
    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(c, R.color.gold); style = Paint.Style.FILL }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.muted); textSize = 34f; textAlign = Paint.Align.CENTER
    }
    private val north = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.navy); textSize = 34f; textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) / 2f - 16f
        canvas.drawCircle(cx, cy, r, ring)

        // القرص بيلف عكس دوران الجهاز
        canvas.save()
        canvas.rotate(-heading, cx, cy)
        var deg = 0
        while (deg < 360) {
            val long = deg % 45 == 0
            val len = if (long) r * 0.10f else r * 0.05f
            val rad = Math.toRadians(deg.toDouble())
            val sx = cx + (r * sin(rad)).toFloat(); val sy = cy - (r * cos(rad)).toFloat()
            val ex = cx + ((r - len) * sin(rad)).toFloat(); val ey = cy - ((r - len) * cos(rad)).toFloat()
            canvas.drawLine(sx, sy, ex, ey, if (long) ring else tick)
            deg += 15
        }
        for ((d, t) in listOf(0 to "ش", 90 to "ق", 180 to "ج", 270 to "غ")) {
            val rad = Math.toRadians(d.toDouble())
            val lx = cx + ((r - r * 0.22f) * sin(rad)).toFloat()
            val ly = cy - ((r - r * 0.22f) * cos(rad)).toFloat() + 12f
            canvas.drawText(t, lx, ly, if (d == 0) north else label)
        }
        canvas.restore()

        // السهم ثابت على اتجاه القبلة
        val angle = Math.toRadians((qiblaAngle - heading).toDouble())
        val ax = (cx + r * 0.72f * sin(angle)).toFloat()
        val ay = (cy - r * 0.72f * cos(angle)).toFloat()
        canvas.drawLine(cx, cy, ax, ay, ring)
        canvas.drawCircle(ax, ay, 18f, gold)
        canvas.drawCircle(cx, cy, 8f, gold)
    }

    private fun sin(d: Double) = Math.sin(d)
    private fun cos(d: Double) = Math.cos(d)
}
