package com.daftari.app.ui.history

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.daftari.app.R
import kotlin.math.ceil

class BarChartView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    // **`null` يعني «مفيش تسجيل»، و`0` يعني «مسجّل ومفيش تقدّم».** الاتنين كانوا `0`، فالرسم
    // كان بيقول للمستخدم إنه قصّر في أيام هو ما فتحهاش أصلًا.
    private var values: List<Pair<String, Int?>> = emptyList()
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ScopedPalette.NAVY }
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ScopedPalette.GOLD }
    private val linePaint = Paint().apply { color = ScopedPalette.GOLD; strokeWidth = 2f }
    private val density = c.resources.displayMetrics.density

    /**
     * **١٠sp مش ٢٦ بكسل.** ٢٦px = ٢٦sp على شاشتنا، وخانة العمود في الشهري
     * ٢٥٦/٣٠ = ٨٫٥ بكسل، ف٣٠ رقم كانوا بيطبعوا فوق بعضهم في شريط أرقام متصل
     * (اللقطة: «29312282568293012345678011234567»). وبالـsp النص بيكبر مع
     * إعداد خط المستخدم زي أي نص تاني، مش بيفضل رقم بكسل ثابت.
     */
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ScopedPalette.EMERALD
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 10f, c.resources.displayMetrics)
        textAlign = Paint.Align.CENTER
    }

    fun setData(v: List<Pair<String, Int?>>) { values = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val n = values.size

        val labelH = textPaint.textSize * 2.2f
        val baseY = h - labelH

        // **هامش نصف لابل على الطرفين:** من غيره أول وآخر لابل بيتقصّوا على
        // حدود الكارت (آخر رقم في الشهري كان واقف على حد الشاشة).
        var maxLabelW = 0f
        for ((label, _) in values) {
            val m = textPaint.measureText(label)
            if (m > maxLabelW) maxLabelW = m
        }
        val sidePad = minOf(maxLabelW / 2f, w / 4f)
        val plotW = (w - 2 * sidePad).coerceAtLeast(1f)
        val slot = plotW / n
        val barW = slot * 0.55f

        // **عدد اللابلات على العرض المتاح:** كل لابل محتاج ~٤٠dp عشان يبان
        // منفصل عن اللي جنبه. الباقي بيتخطّى بـstep، وأول وآخر لابل بيظهروا دايمًا.
        val widthDp = w / density
        val maxLabels = maxOf(2, (widthDp / 40f).toInt())
        val step = maxOf(1, ceil(n.toFloat() / maxLabels).toInt())

        canvas.drawLine(sidePad, baseY, w - sidePad, baseY, linePaint)

        for (i in 0 until n) {
            val (label, v) = values[i]
            val cx = sidePad + slot * i + slot / 2
            if (v == null) {
                // **غياب مرئي، مش صفر.** شرطة قصيرة على الأساس بتقول «اليوم ده مش مسجّل»
                // من غير ما تتنكّر لعمود إنجاز فاضي.
                canvas.drawLine(cx - barW / 4, baseY, cx + barW / 4, baseY, textPaint)
            } else if (v > 0) {
                val bh = (baseY - 30f) * v / 100f
                canvas.drawRoundRect(cx - barW / 2, baseY - bh, cx + barW / 2, baseY, 8f, 8f, if (v >= 80) goldPaint else barPaint)
            }
            if (i % step == 0 || i == n - 1) {
                val half = maxLabelW / 2f
                val tx = if (w - half > half) cx.coerceIn(half, w - half) else w / 2f
                canvas.drawText(label, tx, h - 6f, textPaint)
            }
        }
    }
}
