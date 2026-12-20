package com.daftari.app.quran

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/**
 * سطر البسملة: الكلمات بتترسم واحدة واحدة بفراغ محسوب، مش بمسافة الخط الطبيعية.
 *
 * ٢٠ ديسمبر ٢٠٢٦ — القياس على لقطات الجهاز: الفراغ بين كلمات البسملة في صفحة البقرة
 * كان ٠٫١٦–٠٫١٧em، وسطور الآيات في نفس الصفحة ٠٫٠٤–٠٫٠٧em — أوسع ٢٫٥–٣ مرات.
 * السبب: `TextView` بيرسم مسافة الخط كما هي (Amiri Bold مسافته واسعة)، وسطور الآيات
 * بترسم بكودها اللي بيحدد الفراغ بنفسه. الحل: نفس الطريقة هنا بفراغ واحد معلن ومقيس.
 *
 * **التمديد ممنوع:** السطر بيتوسّط بعرضه الطبيعي؛ لو الكلمات أوسع من العرض بتتقلّص
 * المسافة بس (مش الحروف) لحد ٠.
 */
class BasmalahView(
    ctx: Context,
    private val words: List<String>,
    private val px: Float,
    private val color: Int,
    private val face: Typeface?
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = px * 0.72f
        setColor(this@BasmalahView.color)
        textAlign = Paint.Align.RIGHT
        typeface = face
    }

    /** الفراغ المعلن: ٠٫٠٥٥em من حجم سطر الصفحة — وسط المدى المقيس لسطور الآيات. */
    private val gapEm = 0.055f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val fm = paint.fontMetrics
        val h = Math.ceil((fm.descent - fm.ascent).toDouble()).toInt() + (px * 0.10f).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (words.isEmpty()) return
        val ws = FloatArray(words.size) { paint.measureText(words[it]) }
        var gap = px * gapEm
        val textW = ws.sum()
        val avail = width.toFloat()
        // لو مش داخلة: نقلّل الفراغ الأول (لحد ٠)، وبعدها بس نقلّل الحجم — الحروف ما تتمطش.
        if (textW + gap * (words.size - 1) > avail && words.size > 1) {
            gap = ((avail - textW) / (words.size - 1)).coerceAtLeast(0f)
        }
        val total = textW + gap * (words.size - 1).coerceAtLeast(0)
        var x = (width + total) / 2f
        val y = -paint.fontMetrics.ascent
        for (i in words.indices) {
            canvas.drawText(words[i], x, y, paint)
            x -= ws[i] + gap
        }
        android.util.Log.e(
            "BASMALA_LINE",
            "words=" + words.size + " text_w=" + textW.toInt() + " line_w=" + total.toInt() +
                " view_w=" + width + " gap_px=" + gap.toInt() +
                " gap_em=" + String.format("%.3f", gap / px) + " size_px=" + paint.textSize.toInt()
        )
    }
}
