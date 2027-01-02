package com.daftari.app.quran

import android.graphics.Canvas
import android.graphics.Paint
import android.text.style.ReplacementSpan

/**
 * ٢ يناير ٢٠٢٧ — **رقم الآية في المسار الملوّن: قرص ذهبى مليان.**
 *
 * تصميم المستخدم: دايرة دهبية (#C9A328) بحلقة أغمق (#8A6B10) والرقم غامق جوّاها.
 * المسار العادى (`MushafLineView`) بيرسمها بنفس المقاسات، والاتنين بياخدوا الأبعاد من
 * `slot` (عرض خانة العلامة) — مصدر واحد للشكل في المسارين.
 */
class AyahDiscSpan(
    private val digits: String,
    private val inkColor: Int
) : ReplacementSpan() {

    /** خانة العلامة من مقاس خط الـTextView نفسه (المقاس النهائي بعد المطيعة). */
    private fun slotOf(paint: Paint): Float = Math.max(1f, paint.textSize * 1.15f)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFC9A328.toInt()
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF8A6B10.toInt()
    }
    private val digit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        textAlign = Paint.Align.CENTER
    }
    private val bounds = android.graphics.Rect()

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int,
                         fm: Paint.FontMetricsInt?): Int = Math.ceil(slotOf(paint).toDouble()).toInt()

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float,
                      top: Int, y: Int, bottom: Int, paint: Paint) {
        val slot = slotOf(paint)
        val cx = x + slot / 2f
        val cy = (top + bottom) / 2f
        val r = slot * 0.25f
        ring.strokeWidth = Math.max(1.5f, slot * 0.03f)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, ring)
        // الرقم: ارتفاعه ~٠٫٥٥ من قطر القرص، ومتوسّط بالحبر.
        var size = r * 0.9f
        repeat(3) {
            digit.textSize = size
            digit.getTextBounds(digits, 0, digits.length, bounds)
            val inkH = (bounds.bottom - bounds.top).toFloat().coerceAtLeast(1f)
            size *= (r * 1.1f) / inkH
        }
        digit.textSize = size
        digit.getTextBounds(digits, 0, digits.length, bounds)
        val mid = (bounds.top + bounds.bottom) / 2f
        canvas.drawText(digits, cx, cy - mid, digit)
    }
}
