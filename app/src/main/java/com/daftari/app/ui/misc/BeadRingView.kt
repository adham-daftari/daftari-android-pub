package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * حلقة السبحة: خرزات مرسومة على دايرة، والخرزة اللي اتعدّت بتتلوّن ذهبي.
 * العدد الكبير في النص بيتغير مع كل لمسة على الحلقة.
 */
class BeadRingView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {

    var beadCount: Int = 33
        set(v) { field = v.coerceIn(3, 100); invalidate() }

    /** كم خرزة ملوّنة (٠ … beadCount) */
    var filled: Int = 0
        set(v) { field = v.coerceIn(0, beadCount); invalidate() }

    var count: Int = 0
        set(v) { field = v; invalidate() }

    var label: String = ""
        set(v) { field = v; invalidate() }

    var openTarget: Boolean = false
        set(v) { field = v; invalidate() }

    /**
     * مادة الخرزة (DHIKR-14): 0 = زجاج · 1 = خشب · 2 = حجر.
     * المادة بتتفرّق بالشكل والتظليل والحافة، **مش بلون جديد** — اللوحة أربعة ألوان:
     * كحلي الصفحة · كريمي · ذهبي · زمردي، وأي فرق تاني بيبقى شفافية أو حافة.
     */
    var material: Int = 0
        set(v) { field = v.coerceIn(0, 2); invalidate() }

    // ── حركة الخرزة (DHIKR-14) ───────────────────────────────────────────────
    // الخرزة الأخيرة اللي اتعدّت بتنبض مرة واحدة مع اللمسة: بتكبر ٤٥٪ وترجع في ٢٤٠ مللي.
    // ده رد فعل بصري بس — **مش بيلمس العدّ ولا بيأجّله**.
    private var pulseIdx = -1
    private var pulseT = 1f
    private var pulseAnim: android.animation.ValueAnimator? = null

    /** نبضة على آخر خرزة ملوّنة. بتتنادى من العدّاد بعد ما الرقم يتحفظ. */
    fun pulse() {
        pulseIdx = (filled - 1).coerceAtLeast(0)
        pulseAnim?.cancel()
        pulseAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240
            addUpdateListener { a -> pulseT = a.animatedValue as Float; invalidate() }
            start()
        }
    }

    var onTap: (() -> Unit)? = null

    // ١٦ ديسمبر ٢٠٢٦: من الموارد بدل ثوابت — تتبدّل مع الوضع الليلي.
    private val gold = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.gold)
    private val goldSoft = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.on_navy_soft)
    private val ink = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.ink)
    private val muted = androidx.core.content.ContextCompat.getColor(context, com.daftari.app.R.color.muted)

    private val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ScopedPalette.NAVY; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ScopedPalette.EMERALD; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    /** نفس اللون بشفافية — الفرق في المادة شفافية وحافة، مش لون خامس. */
    private fun withAlpha(c: Int, a: Float): Int = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    override fun onMeasure(w: Int, h: Int) {
        val want = (260 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(resolve(w, want), resolve(h, want))
    }
    private fun resolve(spec: Int, want: Int): Int {
        val m = MeasureSpec.getMode(spec); val s = MeasureSpec.getSize(spec)
        return if (m == MeasureSpec.UNSPECIFIED) want else s
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) / 2f - 16 * d
        if (r <= 0) return
        fillPaint.shader = RadialGradient(cx - r * .16f, cy - r * .24f, r * 1.45f,
            intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r + 8 * d, fillPaint)
        fillPaint.shader = null
        fillPaint.color = ScopedPalette.CREAM; canvas.drawCircle(cx, cy, r * .70f, fillPaint)
        beadPaint.color = ScopedPalette.GOLD; beadPaint.strokeWidth = d
        canvas.drawCircle(cx, cy, r * .70f, beadPaint)
        val n = beadCount
        val beadR = maxOf(1.25f * d, (2 * Math.PI * r / n * 0.17f).toFloat())
        for (i in 0 until n) {
            val ang = Math.toRadians(-90.0 + i * 360.0 / n)
            val bx = cx + (r * .87f * Math.cos(ang)).toFloat()
            val by = cy + (r * .87f * Math.sin(ang)).toFloat()
            val base = if (i < filled) ScopedPalette.EMERALD else ScopedPalette.GOLD
            // نبضة الخرزة اللي اتعدّت لسه: بتكبر وترجع. باقي الخرزات ثابتة.
            val scale = if (i == pulseIdx) 1f + 0.45f * (1f - pulseT) else 1f
            val rr = beadR * scale
            when (material) {
                1 -> {
                    // خشب: سطح مطفي — كريمي باهت وحافة ذهبية/زمردية، بلا لمعة.
                    fillPaint.color = withAlpha(ScopedPalette.CREAM, if (i < filled) 0.62f else 0.30f)
                    canvas.drawCircle(bx, by, rr, fillPaint)
                    beadPaint.color = base; beadPaint.strokeWidth = d * 1.4f
                    canvas.drawCircle(bx, by, rr, beadPaint)
                }
                2 -> {
                    // حجر: مصمت + نقطة غامقة جوه (ملمس محفور) + حافة رفيعة.
                    fillPaint.color = base; canvas.drawCircle(bx, by, rr, fillPaint)
                    beadPaint.color = withAlpha(Color.BLACK, 0.28f); beadPaint.strokeWidth = d
                    canvas.drawCircle(bx, by, rr * 0.52f, beadPaint)
                }
                else -> {
                    // زجاج: مصمت + لمعة بيضاء صغيرة أعلى اليسار.
                    fillPaint.color = base; canvas.drawCircle(bx, by, rr, fillPaint)
                    beadPaint.color = withAlpha(Color.WHITE, 0.38f); beadPaint.strokeWidth = d
                    canvas.drawCircle(bx - rr * 0.30f, by - rr * 0.30f, rr * 0.30f, beadPaint)
                }
            }
        }
        numPaint.textSize = r * (if (count >= 1000) 0.42f else 0.55f)
        canvas.drawText(count.toString(), cx, cy + numPaint.textSize * 0.34f, numPaint)
        labelPaint.textSize = r * 0.15f
        canvas.drawText(label, cx, cy + numPaint.textSize * 0.34f + labelPaint.textSize * 1.9f, labelPaint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { isPressed = true; invalidate(); return true }
            MotionEvent.ACTION_UP -> {
                isPressed = false
                if (e.x >= 0 && e.y >= 0 && e.x <= width && e.y <= height) { performClick(); return true }
            }
        }
        return super.onTouchEvent(e)
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTap?.invoke()
        return true
    }
}
