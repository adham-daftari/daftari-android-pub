package com.daftari.app.library

import android.content.Context
import android.view.View
import android.view.ViewGroup

/**
 * صف بيلفّ: الأطفال بيتوزّعوا على أسطر بحسب العرض المتاح، من اليمين للشمال.
 * مستخدم في شرائح المواقف عشان تلفّ عند ١٦٠٪ بدل ما تتقص أو تبقى سحب مخفي.
 */
class WrapRow(ctx: Context) : ViewGroup(ctx) {
    var gapPx: Int = 0
    var lineGapPx: Int = 0

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val avail = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
        var x = 0; var lineH = 0; var totalH = paddingTop + paddingBottom
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            measureChild(c, MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val w = c.measuredWidth
            if (x > 0 && x + gapPx + w > avail) { totalH += lineH + lineGapPx; x = 0; lineH = 0 }
            x += (if (x == 0) 0 else gapPx) + w
            lineH = maxOf(lineH, c.measuredHeight)
        }
        totalH += lineH
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), resolveSize(totalH, heightSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val avail = width - paddingLeft - paddingRight
        var y = paddingTop
        var right = paddingLeft + avail
        var lineH = 0
        var first = true
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            val w = c.measuredWidth; val h = c.measuredHeight
            if (!first && right - gapPx - w < paddingLeft) { y += lineH + lineGapPx; right = paddingLeft + avail; lineH = 0; first = true }
            val left = right - w
            c.layout(left, y, right, y + h)
            right = left - gapPx
            lineH = maxOf(lineH, h)
            first = false
        }
    }
}
