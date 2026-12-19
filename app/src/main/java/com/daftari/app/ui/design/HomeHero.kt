package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.R
import com.daftari.app.tools.T
import com.daftari.app.U

/**
 * رأس الرئيسية على ترتيب المرجع البصري: كارت أزرق متدرّج فيه رسم مسجد، وشريحة «الصلاة القادمة»،
 * وعدّاد كبير، وتحته شريط التاريخ بأسهم تنقل. الرسم بالمسارات (مفيش صور ولا ذوات أرواح).
 * العمق: تدرّج على الخلفية، ظل مرفوع للكارت، وحد داخلي فاتح.
 */
object HomeHero {

    class Holder(val view: View, val countdown: TextView, val chip: TextView)

    fun build(ctx: Context, chipText: String, dateText: String, city: String,
              onPrev: () -> Unit, onNext: () -> Unit): Holder {
        val wrap = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // ١) كارت الرأس: تدرّج أزرق + ظل
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(AppColors.c_25b4e8, AppColors.c_0a6291)).apply {
                cornerRadius = T.dp(ctx, Radius.hero).toFloat()
                setStroke(T.dp(ctx, 1), 0x55FFFFFF)
            }
            elevation = T.dp(ctx, 8).toFloat()
            setPadding(T.dp(ctx, Sp.x5), T.dp(ctx, Sp.x4), T.dp(ctx, Sp.x5), T.dp(ctx, Sp.x4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        // رسم المسجد في خلفية الكارت
        val art = MosqueArt(ctx)
        card.addView(art, LinearLayout.LayoutParams(-1, T.dp(ctx, 132)).apply { bottomMargin = T.dp(ctx, Sp.x2) })

        val chip = TextView(ctx).apply {
            text = chipText
            textSize = Ty.caption
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(AppColors.c_ffffff)
            background = GradientDrawable().apply {
                cornerRadius = T.dp(ctx, Radius.chip).toFloat()
                setColor(0x33FFFFFF)
                setStroke(T.dp(ctx, 1), 0x66FFFFFF)
            }
            setPadding(T.dp(ctx, Sp.x4), T.dp(ctx, Sp.x2), T.dp(ctx, Sp.x4), T.dp(ctx, Sp.x2))
        }
        card.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = T.dp(ctx, Sp.x3) })

        val countdown = TextView(ctx).apply {
            text = "--:--"
            textSize = Ty.display
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(AppColors.c_ffffff)
            maxLines = 1
        }
        card.addView(countdown)
        val left = TextView(ctx).apply {
            text = "متبقّي على الصلاة القادمة"
            textSize = Ty.micro
            gravity = Gravity.CENTER
            setTextColor(AppColors.c_9fcbe4)
            setPadding(0, T.dp(ctx, Sp.x1), 0, 0)
        }
        card.addView(left)
        wrap.addView(card, LinearLayout.LayoutParams(-1, -2))

        // ٢) شريط التاريخ: كارت أبيض بأسهم تنقل
        val strip = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(AppColors.c_ffffff, AppColors.c_f4f9fd)).apply {
                cornerRadius = T.dp(ctx, Radius.card).toFloat()
                setStroke(T.dp(ctx, 1), AppColors.c_dceaf5)
            }
            elevation = T.dp(ctx, 4).toFloat()
            setPadding(T.dp(ctx, Sp.x2), T.dp(ctx, Sp.x3), T.dp(ctx, Sp.x2), T.dp(ctx, Sp.x3))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun arrow(txt: String, f: () -> Unit) = TextView(ctx).apply {
            text = txt; textSize = Ty.h1; gravity = Gravity.CENTER
            setTextColor(ctx.resources.getColor(R.color.navy, null))
            setPadding(T.dp(ctx, Sp.x3), 0, T.dp(ctx, Sp.x3), 0)
            isClickable = true
            setOnClickListener { try { f() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
        }
        strip.addView(arrow("‹") { onPrev() })
        strip.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(ctx).apply {
                text = dateText.substringBefore("||").trim(); textSize = Ty.h2; gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ctx.resources.getColor(R.color.ink, null))
                maxLines = 1
            })
            addView(TextView(ctx).apply {
                text = dateText.substringAfter("||", "").trim(); textSize = Ty.caption; gravity = Gravity.CENTER
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, T.dp(ctx, Sp.x1), 0, 0)
                maxLines = 1
            })
            if (city.isNotBlank()) addView(TextView(ctx).apply {
                text = city; textSize = Ty.micro; gravity = Gravity.CENTER
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, T.dp(ctx, Sp.x1), 0, 0)
            })
        })
        strip.addView(arrow("‹") { onNext() })
        wrap.addView(strip, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, Sp.x3) })

        return Holder(wrap, countdown, chip)
    }

    /** مسجد مرسوم بمسارات بأسلوب رسم توضيحي ملوّن (مش سيلويت شفاف):
     *  جدران كريمية، قبة ذهبية، مآذن بشرفات، أقواس مزخرفة، أرضية وتلال خضراء، وشمس بهالة.
     *  كله رسم معماري، مفيش ذوات أرواح ولا صور. */
    private class MosqueArt(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val path = Path()

        private val cream = AppColors.c_f3f8fd
        private val creamDark = AppColors.c_dce9f5
        // الذهبي من tokens.json مش من ثابت قديم: كان #F0A500 (ذهبي تالت في التطبيق)
        // وR.color.gold بقى #C9A227. الاتنين اتوحّدوا على رمز التصميم، والفاتح/الغامق
        // من نفس العائلة (accentSoft #E6D08A وgold_text #8A6200).
        private val gold = 0xFFC9A227.toInt()
        private val goldLight = 0xFFE6D08A.toInt()
        private val goldDark = 0xFF8A6200.toInt()
        private val teal = AppColors.c_12402f
        private val tealLight = AppColors.c_4fc3f7
        private val plinth = AppColors.c_0a5c82
        private val greenA = AppColors.c_7fa96b
        private val greenB = AppColors.c_5e8c55

        private fun rect(l: Float, t: Float, r: Float, b: Float, col: Int) {
            p.color = col; p.shader = null; canvas.drawRect(l, t, r, b, p)
        }
        private lateinit var canvas: Canvas

        private fun dome(cx: Float, cy: Float, r: Float, baseY: Float, col: Int, hi: Int) {
            path.reset()
            path.moveTo(cx - r, baseY)
            path.cubicTo(cx - r, cy - r * 0.55f, cx - r * 0.62f, cy - r, cx, cy - r)
            path.cubicTo(cx + r * 0.62f, cy - r, cx + r, cy - r * 0.55f, cx + r, baseY)
            path.close()
            p.color = col; p.shader = null; canvas.drawPath(path, p)
            // لمعة على يسار القبة
            path.reset()
            path.moveTo(cx - r * 0.75f, baseY)
            path.cubicTo(cx - r * 0.80f, cy - r * 0.30f, cx - r * 0.45f, cy - r * 0.78f, cx - r * 0.10f, cy - r * 0.92f)
            path.cubicTo(cx - r * 0.42f, cy - r * 0.45f, cx - r * 0.48f, cy - r * 0.05f, cx - r * 0.42f, baseY)
            path.close()
            p.color = hi; canvas.drawPath(path, p)
        }

        private fun arch(cx: Float, top: Float, bottom: Float, r: Float, col: Int) {
            path.reset()
            path.moveTo(cx - r, bottom)
            path.lineTo(cx - r, top + r)
            path.quadTo(cx - r, top, cx, top)
            path.quadTo(cx + r, top, cx + r, top + r)
            path.lineTo(cx + r, bottom)
            path.close()
            p.color = col; p.shader = null; canvas.drawPath(path, p)
        }

        override fun onDraw(cv: Canvas) {
            canvas = cv
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val base = h * 0.90f
            val cx = w * 0.5f

            // شمس: هالة ناعمة بـ12 دايرة بتدرّج شفافية تدريجي (بلا shader، بلا أي حافة مستقيمة)
            val sx = w * 0.66f; val sy = h * 0.16f
            val core = h * 0.050f
            p.shader = null
            for (i in 12 downTo 1) {
                val t = i / 12f
                p.color = (((0.30f * (1f - t) * (1f - t) + 0.012f) * 255).toInt().coerceIn(0, 255) shl 24) or 0x00FFD257
                canvas.drawCircle(sx, sy, core * (1f + 2.6f * t), p)
            }
            p.color = 0xF2FFE08A.toInt()
            canvas.drawCircle(sx, sy, core, p)
            p.color = 0x59FFF7D6
            canvas.drawCircle(sx - core * 0.28f, sy - core * 0.28f, core * 0.52f, p)

            // تلال
            p.shader = null; p.color = 0x4D9DBE86
            path.reset(); path.moveTo(0f, base)
            path.cubicTo(w * 0.20f, h * 0.70f, w * 0.40f, h * 0.84f, w * 0.62f, base); path.close()
            canvas.drawPath(path, p)
            p.color = 0x66A8BF8A
            path.reset(); path.moveTo(w * 0.44f, base)
            path.cubicTo(w * 0.66f, h * 0.66f, w * 0.86f, h * 0.82f, w, base); path.close()
            canvas.drawPath(path, p)

            // ظل المبنى
            p.shader = android.graphics.RadialGradient(cx, base + h * 0.02f, w * 0.38f,
                intArrayOf(0x3D062A3C, 0x00062A3C), floatArrayOf(0f, 1f), android.graphics.Shader.TileMode.CLAMP)
            p.color = AppColors.c_ffffff
            canvas.drawOval(cx - w * 0.38f, base - h * 0.02f, cx + w * 0.38f, base + h * 0.06f, p)
            p.shader = null

            // مآذن: جسم كريمي + شرفة + قبة ذهبية + سارية
            for (dir in intArrayOf(-1, 1)) {
                val mx = cx + dir * w * 0.315f
                val bw = w * 0.021f
                rect(mx - bw, h * 0.30f, mx + bw, base, cream)
                rect(mx - bw * 0.35f, h * 0.30f, mx + bw * 0.35f, base, creamDark)
                rect(mx - bw * 1.9f, h * 0.435f, mx + bw * 1.9f, h * 0.465f, cream)
                rect(mx - bw * 1.4f, h * 0.375f, mx + bw * 1.4f, h * 0.398f, cream)
                dome(mx, h * 0.345f, bw * 1.25f, h * 0.375f, gold, goldLight)
                rect(mx - w * 0.0025f, h * 0.265f, mx + w * 0.0025f, h * 0.315f, goldDark)
            }

            // قباب جانبية
            for (dir in intArrayOf(-1, 1)) {
                val dx = cx + dir * w * 0.175f
                rect(dx - w * 0.048f, h * 0.635f, dx + w * 0.048f, base, cream)
                dome(dx, h * 0.625f, w * 0.050f, h * 0.66f, gold, goldLight)
            }

            // الجسم الرئيسي + شرفة مسننة
            rect(cx - w * 0.255f, h * 0.615f, cx + w * 0.255f, base, cream)
            rect(cx - w * 0.255f, h * 0.60f, cx + w * 0.255f, h * 0.625f, creamDark)
            var x = cx - w * 0.255f
            while (x < cx + w * 0.245f) { rect(x, h * 0.583f, x + w * 0.014f, h * 0.602f, cream); x += w * 0.028f }
            // رقبة القبة
            rect(cx - w * 0.115f, h * 0.545f, cx + w * 0.115f, h * 0.615f, creamDark)
            // القبة الرئيسية
            dome(cx, h * 0.44f, w * 0.128f, h * 0.552f, gold, goldLight)
            rect(cx - w * 0.0035f, h * 0.275f, cx + w * 0.0035f, h * 0.325f, goldDark)
            p.color = goldDark; canvas.drawCircle(cx, h * 0.272f, h * 0.016f, p)

            // أقواس مزخرفة: بوابة وسطى + نوافذ
            arch(cx, h * 0.665f, base, w * 0.045f, teal)
            arch(cx, h * 0.685f, base - h * 0.006f, w * 0.030f, tealLight)
            for (dx in floatArrayOf(-0.175f, -0.085f, 0.085f, 0.175f)) {
                val wx = cx + dx * w
                arch(wx, h * 0.695f, base - h * 0.055f, w * 0.017f, teal)
                arch(wx, h * 0.705f, base - h * 0.062f, w * 0.010f, tealLight)
            }

            // قاعدة وأرضية
            rect(w * 0.06f, base, w * 0.94f, base + h * 0.028f, plinth)
            rect(w * 0.02f, base + h * 0.028f, w * 0.98f, base + h * 0.045f, 0x660A5C82)
        }
    }
}
