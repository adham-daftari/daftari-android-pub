package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.daftari.app.R

/** نجمة ثمانية (مربعان متراكبان) */
internal fun starPath(cx: Float, cy: Float, r: Float): Path {
    val p = Path()
    for (k in 0 until 2) {
        for (i in 0 until 4) {
            val a = Math.toRadians((i * 90 + k * 45).toDouble())
            val x = cx + (r * Math.cos(a)).toFloat(); val y = cy + (r * Math.sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }
    return p
}

/** خلفية زخرفية هادئة: شبكة نجوم ثمانية خافتة فوق لون الورق */
class IslamicPattern(ctx: Context) : Drawable() {
    private val bg = ContextCompat.getColor(ctx, R.color.cream)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.2f
        color = ContextCompat.getColor(ctx, R.color.gold); alpha = 34
    }
    private val cell = ctx.resources.displayMetrics.density * 64f
    override fun draw(c: Canvas) {
        c.drawColor(bg)
        val b = bounds
        var y = b.top.toFloat()
        var row = 0
        while (y < b.bottom + cell) {
            var x = b.left.toFloat() - (if (row % 2 == 0) 0f else cell / 2)
            while (x < b.right + cell) {
                c.drawPath(starPath(x, y, cell * 0.30f), line)
                x += cell
            }
            y += cell / 2; row++
        }
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/**
 * فاصل زخرفي: خط ذهبي ووردة ثمانية في الوسط.
 *
 * لون النجمة بيتحدد من لون الخلفية اللي وراه: على خلفية فاتحة بتترسم بلون التمييز
 * الغامق، وعلى خلفية غامقة (زي بطاقة اليوم الخضراء) بتترسم بالذهبي — عشان ما تختفيش.
 */
class OrnamentView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    private val goldColor = ContextCompat.getColor(ctx, R.color.gold)
    private val accentColor = ContextCompat.getColor(ctx, R.color.accent)
    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor; style = Paint.Style.STROKE; strokeWidth = 2f }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; style = Paint.Style.FILL }

    /** أول لون خلفية معروف في سلسلة الآباء، وإلا null. */
    private fun backgroundOfParents(): Int? {
        var v: View? = parent as? View
        var guard = 0
        while (v != null && guard < 12) {
            guard++
            try {
                if (v is com.google.android.material.card.MaterialCardView) {
                    val csl = v.cardBackgroundColor
                    if (csl != null) return csl.defaultColor
                }
                when (val b = v.background) {
                    is android.graphics.drawable.ColorDrawable -> return b.color
                    is android.graphics.drawable.GradientDrawable -> b.color?.let { return it.defaultColor }
                }
            } catch (e: Throwable) {
                com.daftari.app.CrashGuard.log(e)
            }
            v = v.parent as? View
        }
        return null
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = resources.displayMetrics.density
        setMeasuredDimension(MeasureSpec.getSize(w), (22 * d).toInt())
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val d = resources.displayMetrics.density
        val gap = 16 * d
        val bg = backgroundOfParents()
        fill.color = if (bg != null && ColorStudio.luminance(bg) < 0.4) goldColor else accentColor
        c.drawLine(12 * d, cy, cx - gap, cy, gold)
        c.drawLine(cx + gap, cy, width - 12 * d, cy, gold)
        c.drawPath(starPath(cx, cy, 8 * d), fill)
        c.drawPath(starPath(cx - 24 * d, cy, 3 * d), fill)
        c.drawPath(starPath(cx + 24 * d, cy, 3 * d), fill)
    }
}
