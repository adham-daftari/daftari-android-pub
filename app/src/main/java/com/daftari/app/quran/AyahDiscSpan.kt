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


    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int,
                         fm: Paint.FontMetricsInt?): Int = Math.ceil(slotOf(paint).toDouble()).toInt()

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float,
                      top: Int, y: Int, bottom: Int, paint: Paint) {
        val slot = slotOf(paint)
        AyahDisc.draw(canvas, x + slot / 2f, (top + bottom) / 2f, slot, digits, inkColor)
    }
}
