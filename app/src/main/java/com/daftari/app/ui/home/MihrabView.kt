package com.daftari.app.ui.home

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import com.daftari.app.U

/**
 * رسم «المحراب» (البند ٢ من ضياء): قوس محراب بالمتجهات، يمتلئ بالضوء بنسبة
 * تقدّم الوقت بين الصلاة السابقة والقادمة، والعدّ التنازلي جواه.
 *
 * مفيش صور ولا ذوات أرواح: المسار كله هندسي. وفي وضع «تقليل الحركة» أو توفير
 * الطاقة الرسم ثابت — نفس النسبة من غير أي حركة.
 */
class MihrabView(ctx: Context) : View(ctx) {

    var progress: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var title: String = ""
        set(v) { field = v; invalidate() }
    var countdown: String = ""
        set(v) { field = v; invalidate() }
    var calm: Boolean = false
        set(v) { field = v; invalidate() }

    internal var useScopedCountdownPalette = false
        set(value) { field = value; invalidate() }

    private val arch = Path()
    private val clip = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)

    // ١٦ ديسمبر ٢٠٢٦: ألوان من الموارد بدل ثوابت مكتوبة — عشان تتبدّل مع الوضع الليلي.
    private val gold = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.gold)
    private val goldSoft = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.on_navy_soft)
    private val emerald = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.heading)
    private val ink = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.ink)
    private val paper = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.cream)

    private fun dp(v: Float) = v * resources.displayMetrics.density

    private fun buildArch(w: Float, h: Float) {
        arch.reset()
        val inset = dp(10f)
        val left = inset
        val right = w - inset
        val bottom = h - inset
        // هامش علوي أكبر عشان قمة القوس تبان كاملة وما تتقصّش عند حافة الشاشة
        val top = dp(26f)
        val shoulder = top + (bottom - top) * 0.34f
        arch.moveTo(left, bottom)
        arch.lineTo(left, shoulder)
        // القوس: نصف دائرية أعلى المحراب
        arch.quadTo(left + (right - left) * 0.18f, top, (left + right) / 2f, top)
        arch.quadTo(right - (right - left) * 0.18f, top, right, shoulder)
        arch.lineTo(right, bottom)
        arch.close()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        buildArch(w, h)

        // خلفية الورق
        bg.color = if (useScopedCountdownPalette) ScopedPalette.CREAM else paper
        canvas.drawPath(arch, bg)

        // الضوء: يمتلئ من أسفل لأعلى بنسبة التقدّم
        clip.reset(); clip.addPath(arch)
        canvas.save()
        canvas.clipPath(clip)
        val level = h * (1f - if (calm) 1f else progress)
        fill.shader = LinearGradient(
            0f, level, 0f, h,
            if (useScopedCountdownPalette) intArrayOf(ScopedPalette.EMERALD, ScopedPalette.EMERALD)
            else if (calm) intArrayOf(
                androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.accent),
                androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.navy_dark))
            else intArrayOf(goldSoft, gold),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, level, w, h, fill)
        canvas.restore()

        // الإطار
        outline.color = if (useScopedCountdownPalette) ScopedPalette.GOLD else emerald
        outline.strokeWidth = dp(2f)
        canvas.drawPath(arch, outline)

        // النصوص: العنوان فوق، والعدّ التنازلي في النص
        text.textAlign = Paint.Align.CENTER
        fun drawLabels(color: Int) {
            text.color = color
            text.textSize = dp(14f)
            if (title.isNotEmpty()) canvas.drawText(title, w / 2f, dp(52f), text)
            text.textSize = dp(22f)
            if (countdown.isNotEmpty()) canvas.drawText(countdown, w / 2f, h * 0.68f, text)
        }
        if (useScopedCountdownPalette) {
            val split = level.coerceIn(0f, h)
            canvas.save(); canvas.clipRect(0f, 0f, w, split); drawLabels(ScopedPalette.NAVY); canvas.restore()
            canvas.save(); canvas.clipRect(0f, split, w, h); drawLabels(ScopedPalette.CREAM); canvas.restore()
        } else drawLabels(ink)
    }
}
