package com.daftari.app.quran

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/**
 * ٢ يناير ٢٠٢٧ — **راسِم واحد لرقم الآية، للمسارين** (قرار Main).
 *
 * المسار الملوّن (`AyahDiscSpan`) ومسار الأسطر (`MushafLineView`) بينادوا الدالة دي،
 * فالشكل واحد بالتعريف: قرص دهبى مليان #C9A328، حلقة أغمق #8A6B10، والرقم غامق في نصّه.
 * قطر القرص = ٠٫٥ من خانة العلامة، وحبر الرقم ~٠٫٥ من القطر.
 */
object AyahDisc {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFC9A328.toInt()
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF8A6B10.toInt()
    }
    private val digit = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val bounds = Rect()

    fun draw(canvas: Canvas, cx: Float, cy: Float, slot: Float, digits: String, inkColor: Int) {
        if (slot <= 0f || digits.isEmpty()) return
        val r = slot * 0.25f
        ring.strokeWidth = Math.max(1.5f, slot * 0.03f)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, ring)
        digit.color = inkColor
        // حبر الرقم ~٥٠٪ من القطر (تصميم المستخدم)، والتطبيع على الارتفاع المقيس.
        val targetInk = r
        var size = r
        repeat(4) {
            digit.textSize = size
            digit.getTextBounds(digits, 0, digits.length, bounds)
            val inkH = (bounds.bottom - bounds.top).toFloat().coerceAtLeast(1f)
            size *= targetInk / inkH
        }
        digit.textSize = size
        digit.getTextBounds(digits, 0, digits.length, bounds)
        // ٢ يناير ٢٠٢٧ — **التطبيع بالعرض كمان، مش بالارتفاع بس** (قرار Main).
        // «١» شرطة رأسية: تطبيع الارتفاع لوحده بيخليها شعرة (الفاتحة، قياس اللقطة:
        // ٣٠ بيكسل غامق جوّه القرص = فاضي). فلو عرض حبرها أقل من ٣٠٪ من نصف القطر
        // بنكبّر لحد ما العرض يدخل، بس بشرط إن ارتفاعها ما يعدّيش ١٫٤٥×نصف القطر
        // (يعني تفضل جوّه القرص). الرقم لسه بيتوسّط، والمقاس بيتحسب مش بيتخمّن.
        val inkW = (bounds.right - bounds.left).toFloat()
        val inkH2 = (bounds.bottom - bounds.top).toFloat().coerceAtLeast(1f)
        val minW = r * 0.30f
        if (inkW > 0f && inkW < minW) {
            val grow = minW / inkW
            if (inkH2 * grow <= r * 1.45f) {
                size *= grow
                digit.textSize = size
                digit.getTextBounds(digits, 0, digits.length, bounds)
            }
        }
        val mid = (bounds.top + bounds.bottom) / 2f
        canvas.drawText(digits, cx, cy - mid, digit)
    }
}
