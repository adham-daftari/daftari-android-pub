package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **كارت الأذكار المعتمد (v20)**، مقاس بالبكسل من صورة المستخدم.
 *
 * كل رقم هنا px على مرجع عرض ١٠٨٠، وبالتالي dp = px ÷ ٢٫٧٥ (ومضروبة في كثافة الشاشة):
 *  - المسافة بين الكروت ٣٧px ≈ ١٣٫٤٥dp · نصف القطر ٢٦px ≈ ٩٫٤٥dp.
 *  - جسم الكارت تدرّج رأسي `#F4F3EF` فوق → `#D2C7B5` تحت، والتغميق مركّز في التلت السفلي
 *    (مش خطّي).
 *  - خط أبيض صافي ٣px جوّه الحرف العلوي، داخل ٢٤px من كل جنب.
 *  - شريط غامق ٦px `#4F4635` جوّه الحرف السفلي، داخل ٢٤px.
 *  - الحافة: خط `#1F1E1A` ٢px، وجوّاه خط نور `#E8E7E3` ٢px — الخطّين الرفيعين دول هما
 *    اللي بيخلّوا الكارت محفور. **مفيش برواز ذهبي على الكارت.**
 *  - ظلّين: blur ٧px / إزاحة +٩px / أسود ٩٢٪، و blur ٢٠px / +١٦px / ٥٥٪.
 */
class V20CardDrawable(private val ctx: Context) : Drawable() {

    private val unit = ctx.resources.displayMetrics.density
    private fun px(designPx: Float) = designPx / 2.75f * unit   // تصميم ١٠٨٠ → شاشة

    private val padSide = px(9f)      // مساحة للظل الجانبي
    private val padBottom = px(20f)   // مساحة لظل تحت الكارت

    private val radius = px(26f)
    private val edgeW = px(2f)
    private val lineInset = px(24f)
    private val whiteW = px(3f)
    private val bandW = px(6f)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = edgeW }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = edgeW }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val band = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4F4635.toInt() }

    override fun draw(c: Canvas) {
        val b = bounds
        if (b.width() <= 4 || b.height() <= 4) return
        val r = RectF(b.left + padSide, b.top.toFloat(), b.right - padSide, b.bottom - padBottom)
        if (r.width() <= 4f || r.height() <= 4f) return

        // الظلّان — جوه الحدود، مش elevation.
        soft(c, r, dy = px(9f), blur = px(7f), alpha = 235)
        soft(c, r, dy = px(16f), blur = px(20f), alpha = 140)

        // الجسم: تدرّج غير خطّي — التغميق في التلت السفلي.
        fill.shader = LinearGradient(
            0f, r.top, 0f, r.bottom,
            intArrayOf(0xFFF4F3EF.toInt(), 0xFFEDE9E1.toInt(), 0xFFD2C7B5.toInt()),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(r, radius, radius, fill)

        // الحافة: خط غامق، وجوّاه خط نور.
        edge.color = 0xFF1F1E1A.toInt()
        c.drawRoundRect(r, radius, radius, edge)
        val ir = RectF(r.left + edgeW, r.top + edgeW, r.right - edgeW, r.bottom - edgeW)
        rim.color = 0xFFE8E7E3.toInt()
        c.drawRoundRect(ir, (radius - edgeW).coerceAtLeast(1f), (radius - edgeW).coerceAtLeast(1f), rim)

        // خط أبيض صافي جوّه الحرف العلوي (بيتقرّب من الحواف بنفس انحناء الكارت).
        c.save()
        c.clipRect(r.left + lineInset, r.top, r.right - lineInset, r.bottom)
        white.color = Color.WHITE
        c.drawRoundRect(
            RectF(r.left + lineInset - radius, r.top + edgeW * 1.5f, r.right - lineInset + radius, r.top + edgeW * 1.5f + whiteW),
            whiteW / 2f, whiteW / 2f, white
        )
        c.restore()

        // شريط غامق جوّه الحرف السفلي.
        c.save()
        c.clipRect(r.left + lineInset, r.top, r.right - lineInset, r.bottom)
        c.drawRoundRect(
            RectF(r.left + lineInset - radius, r.bottom - edgeW * 1.5f - bandW, r.right - lineInset + radius, r.bottom - edgeW * 1.5f),
            bandW / 2f, bandW / 2f, band
        )
        c.restore()
    }

    /** ظل ناعم بطبقات متدرّجة — نفس أسلوب `Depth.softShadow` بلا حلقات ظاهرة. */
    private fun soft(c: Canvas, r: RectF, dy: Float, blur: Float, alpha: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        val steps = 12
        for (i in steps downTo 1) {
            val t = i / steps.toFloat()
            p.color = Color.argb((alpha * (1f - t) / steps).toInt().coerceIn(0, 255), 0, 0, 0)
            val grow = blur * t
            val rr = RectF(r.left - grow, r.top - grow + dy, r.right + grow, r.bottom + grow + dy)
            c.drawRoundRect(rr, radius + grow, radius + grow, p)
        }
    }

    override fun setAlpha(a: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
