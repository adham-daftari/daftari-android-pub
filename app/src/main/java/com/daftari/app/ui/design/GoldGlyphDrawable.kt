package com.daftari.app.ui.design

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **الأيقونة الحجرية الذهبية** (المرجع المعتمد للرئيسية).
 *
 * أيقونات التطبيق كانت خطوط رفيعة؛ المطلوب دايرة ذهب محفور جوّاها الرمز، والضوء من فوق،
 * فتبان **حجر** مش رسمة. الرسم بالكود مش صور، عشان يفضل حاد على كل كثافة شاشة:
 *
 * ١) دايرة ذهب متدرّجة: `#F0D07A` فوق → `#8A6E1F` تحت (الضوء من فوق).
 * ٢) حافة داخلية لامعة في النص العلوي (`#FFF6D6`) وظل داخلي في النص السفلي (`#4A3A10`).
 * ٣) الرمز **محفور**: لونه أغمق من الذهب اللي حواليه، وظل رفيع تحته، ولمعة رفيعة فوقه.
 * ٤) ظل خارجي خفيف تحت الدايرة.
 * ٥) نفس المكوّن بيستخدمه **دايرة الأبواب والشريط السفلي** — مكوّن واحد، مش أيقونتين.
 */
class GoldGlyphDrawable(
    private val ctx: Context,
    private val iconRes: Int,
    /** حجم الرمز جوّه الدايرة، نسبةً من القطر. */
    private val glyphRatio: Float = 0.52f,
    /** `true` = التاب النشط: بيضاف هالة ذهبية حوالين الدايرة. */
    private val glow: Boolean = false,
) : Drawable() {

    private val density = ctx.resources.displayMetrics.density
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyph = ContextCompat.getDrawable(ctx, iconRes)?.let { androidx.core.graphics.drawable.DrawableCompat.wrap(it.mutate()) }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val b = bounds
        if (b.width() <= 2 || b.height() <= 2) return
        val cx = b.exactCenterX(); val cy = b.exactCenterY()
        val r = minOf(b.width(), b.height()) / 2f - 1f * density

        // (٤) ظل خارجي خفيف تحت الدايرة
        halo.color = Color.argb(90, 0, 0, 0)
        halo.maskFilter = BlurMaskFilter(2.5f * density, BlurMaskFilter.Blur.NORMAL)
        c.drawCircle(cx, cy + 1.6f * density, r * 0.98f, halo)
        halo.maskFilter = null

        // (٥) هالة للتاب النشط
        if (glow) {
            halo.color = Color.argb(70, 242, 217, 138)
            halo.maskFilter = BlurMaskFilter(6f * density, BlurMaskFilter.Blur.NORMAL)
            c.drawCircle(cx, cy, r * 1.18f, halo)
            halo.maskFilter = null
        }

        // (١) جسم الذهب المتدرّج
        body.shader = LinearGradient(
            0f, cy - r, 0f, cy + r,
            intArrayOf(0xFFF6DE96.toInt(), 0xFFF0D07A.toInt(), 0xFFC9A227.toInt(), 0xFF8A6E1F.toInt()),
            floatArrayOf(0f, 0.28f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, body)

        // (٢) حافة داخلية لامعة فوق + ظل داخلي تحت
        val inset = 1.6f * density
        val ir = r - inset
        shine.strokeWidth = 1.2f * density
        shine.color = Color.argb(200, 255, 246, 214)
        c.drawArc(RectF(cx - ir, cy - ir, cx + ir, cy + ir), 200f, 140f, false, shine)
        shine.color = Color.argb(150, 74, 58, 16)
        c.drawArc(RectF(cx - ir, cy - ir, cx + ir, cy + ir), 20f, 140f, false, shine)

        ring.strokeWidth = 1f * density
        ring.color = Color.argb(110, 10, 18, 36)
        c.drawCircle(cx, cy, r, ring)

        // (٣) الرمز محفور: ظل تحته، ثم الرمز، ثم لمعة رفيعة فوقه
        val g = glyph ?: return
        val gs = (r * 2f * glyphRatio)
        val half = gs / 2f
        fun put(dx: Float, dy: Float, color: Int) {
            g.setBounds(
                (cx - half + dx).toInt(), (cy - half + dy).toInt(),
                (cx + half + dx).toInt(), (cy + half + dy).toInt()
            )
            g.setTint(color)
            g.draw(c)
        }
        glyphPaint.color = Color.BLACK
        put(0.9f * density, 1.1f * density, Color.argb(150, 0, 0, 0))   // ظل تحت
        put(0f, 0f, 0xFF5A4410.toInt())                                  // الرمز نفسه: أغمق من الذهب
        put(0f, -0.7f * density, Color.argb(120, 255, 246, 214))         // لمعة فوق
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
