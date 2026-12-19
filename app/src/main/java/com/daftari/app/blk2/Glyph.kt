package com.daftari.app.blk2

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** أيقونات الشاشات ٤١–٦٠: خطوط رفيعة مرسومة بالمسار، عشان ما نضيفش أصول جديدة للمشروع. */
enum class GlyphKind {
    PIN, MOON, CLOCK, BELL, SPEAKER, PALETTE, FONT, DOWNLOAD, SHIELD, INFO, BOOK, MIC, USER,
    COPY, SHARE, BOOKMARK, CHECK, PLUS, TARGET, REFRESH, VIBRATE, FILE, LOCK, GLOBE, LINES,
    BOOK_OPEN, HANDS, STAR
}

class Glyph(ctx: Context, private val kind: GlyphKind, color: Int) : View(ctx) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val oval = RectF()

    private fun s(v: Float): Float = v * width / 24f

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        path.moveTo(s(x1), s(y1)); path.lineTo(s(x2), s(y2))
    }

    private fun circle(cx: Float, cy: Float, r: Float, solid: Boolean = false) {
        if (solid) canvas.drawCircle(s(cx), s(cy), s(r), fill) else canvas.drawCircle(s(cx), s(cy), s(r), p)
    }

    private var canvas: Canvas = Canvas()

    override fun onDraw(c: Canvas) {
        canvas = c
        path.reset()
        when (kind) {
            GlyphKind.PIN -> {
                path.addCircle(s(12f), s(10f), s(6.2f), Path.Direction.CW)
                c.drawPath(path, p)
                circle(12f, 10f, 2.2f)
                path.reset(); line(12f, 16.2f, 12f, 21.5f); c.drawPath(path, p)
            }
            GlyphKind.MOON -> {
                oval.set(s(5f), s(4f), s(20f), s(20f))
                path.addArc(oval, 300f, 250f)
                c.drawPath(path, p)
                oval.set(s(9f), s(7f), s(19f), s(18f))
                path.reset(); path.addArc(oval, 130f, 190f); c.drawPath(path, p)
            }
            GlyphKind.CLOCK -> {
                circle(12f, 12f, 7.6f)
                path.reset(); line(12f, 7.6f, 12f, 12.4f); line(12f, 12.4f, 15.4f, 14.2f); c.drawPath(path, p)
            }
            GlyphKind.BELL -> {
                oval.set(s(6.4f), s(4.6f), s(17.6f), s(18.6f))
                path.addArc(oval, 200f, 140f)
                line(5.4f, 17f, 18.6f, 17f)
                c.drawPath(path, p)
                path.reset(); line(10.2f, 19.4f, 13.8f, 19.4f); c.drawPath(path, p)
            }
            GlyphKind.SPEAKER -> {
                path.reset()
                path.moveTo(s(4f), s(9f)); path.lineTo(s(8f), s(9f)); path.lineTo(s(13f), s(4.6f))
                path.lineTo(s(13f), s(19.4f)); path.lineTo(s(8f), s(15f)); path.lineTo(s(4f), s(15f)); path.close()
                c.drawPath(path, p)
                oval.set(s(12f), s(6f), s(20f), s(18f))
                path.reset(); path.addArc(oval, -55f, 110f); c.drawPath(path, p)
            }
            GlyphKind.PALETTE -> {
                circle(12f, 12f, 7.6f)
                circle(9f, 9.4f, 1.3f, true)
                circle(14.6f, 9f, 1.3f, true)
                circle(15.4f, 14.4f, 1.3f, true)
                circle(9.4f, 14.8f, 1.3f, true)
            }
            GlyphKind.FONT -> {
                path.reset(); line(6f, 19f, 12f, 5f); line(12f, 5f, 18f, 19f); line(8.4f, 14.4f, 15.6f, 14.4f)
                c.drawPath(path, p)
            }
            GlyphKind.DOWNLOAD -> {
                path.reset(); line(12f, 4.6f, 12f, 15f); line(8f, 11.2f, 12f, 15.2f); line(16f, 11.2f, 12f, 15.2f)
                line(5f, 19.4f, 19f, 19.4f); c.drawPath(path, p)
            }
            GlyphKind.SHIELD -> {
                path.reset()
                path.moveTo(s(12f), s(3.6f)); path.lineTo(s(19f), s(6.4f)); path.lineTo(s(19f), s(12f))
                path.quadTo(s(19f), s(18f), s(12f), s(20.6f))
                path.quadTo(s(5f), s(18f), s(5f), s(12f)); path.lineTo(s(5f), s(6.4f)); path.close()
                c.drawPath(path, p)
            }
            GlyphKind.INFO -> {
                circle(12f, 12f, 7.6f)
                circle(12f, 8.6f, 0.9f, true)
                path.reset(); line(12f, 11.4f, 12f, 16f); c.drawPath(path, p)
            }
            GlyphKind.BOOK, GlyphKind.BOOK_OPEN -> {
                path.reset()
                path.moveTo(s(12f), s(6.6f)); path.quadTo(s(8.6f), s(4.6f), s(4.4f), s(5.4f))
                path.lineTo(s(4.4f), s(18.4f)); path.quadTo(s(8.6f), s(17.6f), s(12f), s(19.4f))
                path.quadTo(s(15.4f), s(17.6f), s(19.6f), s(18.4f)); path.lineTo(s(19.6f), s(5.4f))
                path.quadTo(s(15.4f), s(4.6f), s(12f), s(6.6f)); path.close()
                c.drawPath(path, p)
                path.reset(); line(12f, 6.8f, 12f, 19.2f); c.drawPath(path, p)
            }
            GlyphKind.MIC -> {
                oval.set(s(9.2f), s(3.6f), s(14.8f), s(14.4f))
                path.reset(); path.addRoundRect(oval, s(3f), s(3f), Path.Direction.CW); c.drawPath(path, p)
                oval.set(s(6f), s(9f), s(18f), s(18f))
                path.reset(); path.addArc(oval, 0f, 180f); c.drawPath(path, p)
                path.reset(); line(12f, 18f, 12f, 21f); c.drawPath(path, p)
            }
            GlyphKind.USER -> {
                circle(12f, 8.6f, 3.8f)
                oval.set(s(4.6f), s(13.6f), s(19.4f), s(24f))
                path.reset(); path.addArc(oval, 180f, 180f); c.drawPath(path, p)
            }
            GlyphKind.COPY -> {
                oval.set(s(8f), s(4.4f), s(19.6f), s(16f))
                path.reset(); path.addRoundRect(oval, s(2f), s(2f), Path.Direction.CW); c.drawPath(path, p)
                oval.set(s(4.4f), s(8f), s(16f), s(19.6f))
                path.reset(); path.addRoundRect(oval, s(2f), s(2f), Path.Direction.CW); c.drawPath(path, p)
            }
            GlyphKind.SHARE -> {
                circle(17.4f, 6.4f, 2.4f)
                circle(6.6f, 12f, 2.4f)
                circle(17.4f, 17.6f, 2.4f)
                path.reset(); line(8.8f, 10.8f, 15.2f, 7.6f); line(8.8f, 13.2f, 15.2f, 16.4f); c.drawPath(path, p)
            }
            GlyphKind.BOOKMARK -> {
                path.reset()
                path.moveTo(s(7f), s(4.4f)); path.lineTo(s(17f), s(4.4f)); path.lineTo(s(17f), s(20f))
                path.lineTo(s(12f), s(15.6f)); path.lineTo(s(7f), s(20f)); path.close()
                c.drawPath(path, p)
            }
            GlyphKind.CHECK -> {
                path.reset(); line(5.6f, 12.6f, 10f, 17f); line(10f, 17f, 18.4f, 7.4f); c.drawPath(path, p)
            }
            GlyphKind.PLUS -> {
                path.reset(); line(12f, 5.4f, 12f, 18.6f); line(5.4f, 12f, 18.6f, 12f); c.drawPath(path, p)
            }
            GlyphKind.TARGET -> {
                circle(12f, 12f, 7.6f)
                circle(12f, 12f, 4f)
                circle(12f, 12f, 1f, true)
            }
            GlyphKind.REFRESH -> {
                oval.set(s(4.8f), s(4.8f), s(19.2f), s(19.2f))
                path.reset(); path.addArc(oval, 40f, 260f); c.drawPath(path, p)
                path.reset(); line(18.6f, 4.6f, 18.6f, 9f); line(18.6f, 9f, 14.2f, 9f); c.drawPath(path, p)
            }
            GlyphKind.VIBRATE -> {
                oval.set(s(8.4f), s(4.6f), s(15.6f), s(19.4f))
                path.reset(); path.addRoundRect(oval, s(1.6f), s(1.6f), Path.Direction.CW); c.drawPath(path, p)
                path.reset(); line(5f, 9f, 5f, 15f); line(19f, 9f, 19f, 15f); c.drawPath(path, p)
            }
            GlyphKind.FILE -> {
                path.reset()
                path.moveTo(s(6.4f), s(3.8f)); path.lineTo(s(14f), s(3.8f)); path.lineTo(s(18f), s(7.8f))
                path.lineTo(s(18f), s(20.2f)); path.lineTo(s(6.4f), s(20.2f)); path.close()
                c.drawPath(path, p)
                path.reset(); line(14f, 3.8f, 14f, 8f); line(14f, 8f, 18f, 8f); c.drawPath(path, p)
            }
            GlyphKind.LOCK -> {
                oval.set(s(7.4f), s(10.4f), s(16.6f), s(20.4f))
                path.reset(); path.addRoundRect(oval, s(1.8f), s(1.8f), Path.Direction.CW); c.drawPath(path, p)
                oval.set(s(9f), s(4.4f), s(15f), s(12f))
                path.reset(); path.addArc(oval, 180f, 180f); c.drawPath(path, p)
            }
            GlyphKind.GLOBE -> {
                circle(12f, 12f, 7.6f)
                path.reset(); line(12f, 4.4f, 12f, 19.6f); c.drawPath(path, p)
                oval.set(s(4.4f), s(7.6f), s(19.6f), s(16.4f))
                path.reset(); path.addOval(oval, Path.Direction.CW); c.drawPath(path, p)
            }
            GlyphKind.LINES -> {
                path.reset()
                line(5f, 8.4f, 19f, 8.4f); line(5f, 12f, 15.4f, 12f); line(5f, 15.6f, 19f, 15.6f)
                c.drawPath(path, p)
            }
            GlyphKind.HANDS -> {
                oval.set(s(7.4f), s(6.6f), s(16.6f), s(17.4f))
                path.reset(); path.addArc(oval, 200f, 140f); c.drawPath(path, p)
                path.reset(); line(9.4f, 5.4f, 12f, 8.6f); line(14.6f, 5.4f, 12f, 8.6f); c.drawPath(path, p)
            }
            GlyphKind.STAR -> {
                path.reset()
                for (i in 0 until 8) {
                    val rr = if (i % 2 == 0) s(9.6f) else s(4.2f)
                    val a = Math.toRadians(i * 45.0 - 90)
                    val x = s(12f) + rr * Math.cos(a).toFloat()
                    val y = s(12f) + rr * Math.sin(a).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); c.drawPath(path, p)
            }
        }
    }
}
