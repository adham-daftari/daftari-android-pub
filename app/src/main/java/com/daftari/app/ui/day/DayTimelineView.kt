package com.daftari.app.ui.day

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.daftari.app.ui.design.Tokens

/**
 * ITM-0327 — رسم الخط الزمني: خط أفقي من الفجر للعشاء، محطة لكل صلاة، المحطة اللي اتصلّت
 * بتتعلّم، ومؤشر متحرك للوقت الحالي، وتحته جملة «الجاية: كذا · فاضل كذا».
 *
 * الرسم كله من [DayLine]، فالاختبار بيقيس الحساب والـView بيرسمه.
 */
class DayTimelineView(ctx: Context) : View(ctx) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(4f); color = Tokens.muted }
    private val donePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(4f); color = Tokens.accent }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tokens.accent }
    private val nowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tokens.accent }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tokens.muted; textSize = dp(10f) }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tokens.ink; textSize = dp(9.5f) }
    /** سطر الحالة عربي، فمحاذاته من اليمين. */
    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Tokens.muted; textSize = dp(10f); textAlign = Paint.Align.RIGHT
    }

    private var line: DayLine.Line? = null
    private var now: Long = System.currentTimeMillis()
    private var status: String = ""

    fun show(l: DayLine.Line?, atMillis: Long, statusText: String) {
        line = l; now = atMillis; status = statusText
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, h)
        setMeasuredDimension(MeasureSpec.getSize(w), dp(64f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val l = line ?: run { canvas.drawText("مواقيت اليوم مش متاحة", dp(4f), dp(20f), textPaint); return }
        val left = dp(6f); val right = width - dp(6f)
        val y = dp(24f)
        val span = right - left
        canvas.drawLine(left, y, right, y, linePaint)
        for (s in l.stops) {
            val x = left + span * s.fraction
            if (s.done) canvas.drawLine(left, y, x, y, donePaint)
            canvas.drawCircle(x, y, dp(if (s.done) 4f else 3f), if (s.done) dotPaint else linePaint)
            // نص أول وآخر محطة كان بيتوسّط على الطرف فبيخرج بره الـView.
            // `coerceIn` بيحبسه جوه الحدود بدل ما يتقصّ.
            val lw = labelPaint.measureText(s.label)
            val lx = (x - lw / 2f).coerceIn(left, (right - lw).coerceAtLeast(left))
            canvas.drawText(s.label, lx, y + dp(15f), labelPaint)
        }
        // مؤشر «إنت هنا»
        val nx = left + span * l.nowFraction
        canvas.drawRect(RectF(nx - dp(1f), y - dp(9f), nx + dp(1f), y + dp(9f)), nowPaint)
        // الجملة عربية: تبدأ من اليمين. كانت بتترسم من dp(4) بمحاذاة LEFT.
        canvas.drawText(status, right, dp(58f), statusPaint)
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
}
