package com.daftari.app.ui.design

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **الكورة الكحلي** (الدرجة المعتمدة v13): مش قرص مسطح، كورة.
 *
 * كل رقم هنا مأخوذ من رسالة صاحب التطبيق بالنص، ومقاس على قطر ٩٦px في التصميم:
 *  ١) تدرّج دائري جوّاها من `#4A78C0` عند نقطة أعلى-شمال (٣٦٪ من نص القطر شمال و٤٠٪ فوق)
 *     لـ `#0A1630` عند الحافة المقابلة.
 *  ٢) لمعة بيضا على أعلى-شمال: قطع ناقص ٤٢٪ من القطر عرضًا و٤٠٪ ارتفاعًا، متمركز عند
 *     (-٤٠٪، -٦٢٪) من النص، blur ١٣٪ من القطر، شفافية ٧٥٪.
 *  ٣) نور مرتدّ على الحافة السفلية الداخلية: `#78A0D7` بشفافية ٣٥٪ على ٣px من الحافة.
 *  ٤) حلقة ذهبية معدنية بسُمك ٦px على ٣px من حافة الكورة، بتدرّج `#F2D98A` فوق →
 *     `#8B6E22` تحت.
 *  ٥) ظلّين تحت الكورة: blur ٦px إزاحة +٨px شفافية ٦٠٪، و blur ١٦px إزاحة +١٣px ٤٠٪.
 *  ٦) الأيقونة كريمي فاتح، وتحتها ظل غامق ٢px مزحّف لفوق-شمال، فتبان محفورة.
 *
 * **القياس:** كل المقاسات px في التصميم (١٠٨٠ عرض) بتتحوّل بمقياس `k = القطر الفعلي ÷ ٩٦`،
 * فالدايرة تفضل كورة بنفس النسب على أي كثافة شاشة.
 */
class SphereBall(
    ctx: Context,
    iconRes: Int,
    sizeDp: Int = 35,
    glyphDp: Int = 18,
) : View(ctx) {

    private val density = resources.displayMetrics.density
    private val glyphPx = glyphDp * density

    private val icon: Drawable? = ContextCompat.getDrawable(ctx, iconRes)?.let { d ->
        DrawableCompat.wrap(d.mutate()).also { DrawableCompat.setTint(it, CREAM_ICON) }
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        val s = (sizeDp * density).toInt()
        layoutParams = LinearLayout.LayoutParams(s, s)
        // الـblur محتاج طبقة software، وإلا الـBlurMaskFilter بيتجاهَل بصمت.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        val d = minOf(width, height).toFloat()
        if (d <= 0f) return
        val k = d / 96f                      // مقياس من التصميم (٩٦px) للمقاس الفعلي
        val cx = width / 2f
        val cy = height / 2f

        // ٢٦ ديسمبر ٢٠٢٦ — **المرجع المعتمد `fix3`:** القرص كحلي، وحلقة ذهبية رفيعة لازقة
        // في حافته، ولمعة صغيرة أعلى-شمال مش غطّاية. اللمعة الكبيرة اللي كانت بتخلّي
        // الكورة تبان بيضا اتشالت.
        val ringT = 3f * k
        val gap = 1f * k
        val ballR = d / 2f - ringT - gap - 1f * k

        // (٥) ظلّين تحت الكورة — قبل أي حاجة تانية
        p.style = Paint.Style.FILL
        p.shader = null
        p.maskFilter = BlurMaskFilter(6f * k, BlurMaskFilter.Blur.NORMAL)
        p.color = Color.argb(153, 0, 0, 0)
        canvas.drawCircle(cx, cy + 8f * k, ballR, p)

        p.maskFilter = BlurMaskFilter(16f * k, BlurMaskFilter.Blur.NORMAL)
        p.color = Color.argb(102, 0, 0, 0)
        canvas.drawCircle(cx, cy + 13f * k, ballR, p)
        p.maskFilter = null

        // (٤) الحلقة الذهبية المعدنية
        val ringR = ballR + gap + ringT / 2f
        p.style = Paint.Style.STROKE
        p.strokeWidth = ringT
        p.shader = LinearGradient(
            0f, cy - ringR, 0f, cy + ringR,
            RING_TOP, RING_BOTTOM, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, ringR, p)

        // (١) جسم الكورة — تدرّج دائري، الضوء أعلى-شمال
        p.style = Paint.Style.FILL
        // v16: تدرّج من #3A64B0 عند أعلى-شمال لـ #070F22 تحت-يمين.
        p.shader = LinearGradient(
            cx - 0.70f * ballR, cy - 0.70f * ballR,
            cx + 0.70f * ballR, cy + 0.70f * ballR,
            BALL_LIGHT, BALL_DARK, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, ballR, p)

        // (٢) اللمعة (specular) — قطع ناقص في أعلى-شمال، مبلور
        val sw = 0.26f * d
        val sh = 0.22f * d
        val scx = cx - 0.42f * ballR
        val scy = cy - 0.58f * ballR
        p.shader = null
        p.maskFilter = BlurMaskFilter(0.10f * d, BlurMaskFilter.Blur.NORMAL)
        p.color = Color.argb(84, 255, 255, 255)
        canvas.drawOval(RectF(scx - sw / 2f, scy - sh / 2f, scx + sw / 2f, scy + sh / 2f), p)
        p.maskFilter = null

        // (٣) نور مرتدّ على الحافة السفلية الداخلية
        val rimR = ballR - 3f * k
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f * k
        p.color = Color.argb(60, 0x78, 0xA0, 0xD7)
        canvas.drawArc(
            RectF(cx - rimR, cy - rimR, cx + rimR, cy + rimR),
            20f, 140f, false, p
        )

        // (٦) الأيقونة: ظل غامق مزحّف لفوق-شمال، وبعدين الكريمي فوقه
        val ic = icon ?: return
        val half = glyphPx / 2f
        p.style = Paint.Style.FILL
        p.shader = null
        p.maskFilter = BlurMaskFilter(1f * k, BlurMaskFilter.Blur.NORMAL)  // ١dp
        p.color = Color.argb(136, 0, 0, 0)
        // قناع الظل: نفس شكل الأيقونة، مرسوم في مكانه المزحّف
        canvas.save()
        canvas.translate(2f * k, 2f * k)   // v20: الظل تحت-يمين
        ic.setBounds(
            (cx - half).toInt(), (cy - half).toInt(),
            (cx + half).toInt(), (cy + half).toInt()
        )
        ic.setTint(Color.argb(136, 0, 0, 0))
        ic.draw(canvas)
        canvas.restore()
        p.maskFilter = null

        ic.setTint(CREAM_ICON)
        ic.setBounds(
            (cx - half).toInt(), (cy - half).toInt(),
            (cx + half).toInt(), (cy + half).toInt()
        )
        ic.draw(canvas)
    }

    private companion object {
        const val BALL_LIGHT = 0xFF2E5490.toInt()
        const val BALL_DARK = 0xFF12203A.toInt()
        const val RING_TOP = 0xFFF2D98A.toInt()
        const val RING_BOTTOM = 0xFF8B6E22.toInt()
        const val CREAM_ICON = 0xFFFFF6E2.toInt()
    }
}
