package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import com.daftari.app.data.Prefs

/**
 * أثر اللمس البصري (البند ١٣ من ضياء): تفاعلات دقيقة عند الضغط (تموّج نجمي صغير)،
 * وعند الإنجاز (نجمة تتفتح)، وعند الحفظ (علامة تُرسم).
 *
 * كلها قابلة للإيقاف من الإعدادات، وما بتشتغلش خالص مع تقليل الحركة أو توفير الطاقة.
 * الرسم هندسي بالكامل: نجوم وعلامة صح — مفيش صور ولا ذوات أرواح.
 */
object TouchFx {

    enum class Kind { PRESS, DONE, SAVE }

    /** أقصى مدة لأي أثر: التموّج قصير، والنجمة والعلامة أطول شوية. */
    fun durationMs(kind: Kind): Int = when (kind) {
        Kind.PRESS -> 180
        Kind.DONE -> 260
        Kind.SAVE -> 220
    }

    /** الأثر بيشتغل بس لو المستخدم مفعّله والوضع مش ساكن. */
    fun enabled(userEnabled: Boolean, still: Boolean): Boolean = userEnabled && !still

    /** يقرأ الإعداد من التفضيلات وحالة الحركة. */
    fun enabledFor(ctx: Context): Boolean = try {
        val p = Prefs(ctx)
        enabled(p.touchFx, p.reduceMotion || p.powerSaving)
    } catch (e: Throwable) {
        false
    }

    /** حجم الأثر نسبةً لعرض العنصر: صغير عند الضغط، أكبر عند الإنجاز. */
    fun sizeFactor(kind: Kind): Float = when (kind) {
        Kind.PRESS -> 0.35f
        Kind.DONE -> 0.75f
        Kind.SAVE -> 0.5f
    }

    /** شفافية الأثر عند الزمن t (٠..١): تبدأ قوية وتخفت. */
    fun alphaAt(t: Float): Float = (1f - t.coerceIn(0f, 1f)) * 0.85f

    /** تمدد الأثر عند الزمن t: من ٠٫٤ لـ ١. */
    fun scaleAt(t: Float): Float = 0.4f + 0.6f * t.coerceIn(0f, 1f)

    /** أثر الضغط على عنصر: تموّج نجمي صغير فوقه لو الأثر مفعّل والوضع مش ساكن. */
    fun press(v: View): Boolean {
        if (!enabledFor(v.context)) return false
        val container = v.parent as? ViewGroup ?: return false
        val color = try { v.resources.getColor(com.daftari.app.R.color.gold, null) } catch (e: Throwable) { AppColors.c_c9a227 }
        return play(container, v, Kind.PRESS, color)
    }

    /** أثر الإنجاز: نجمة تتفتح. */
    fun done(v: View): Boolean {
        if (!enabledFor(v.context)) return false
        val container = v.parent as? ViewGroup ?: return false
        val color = try { v.resources.getColor(com.daftari.app.R.color.gold, null) } catch (e: Throwable) { AppColors.c_c9a227 }
        return play(container, v, Kind.DONE, color)
    }

    /** أثر الحفظ: علامة تُرسم. */
    fun saved(v: View): Boolean {
        if (!enabledFor(v.context)) return false
        val container = v.parent as? ViewGroup ?: return false
        val color = try { v.resources.getColor(com.daftari.app.R.color.accent, null) } catch (e: Throwable) { AppColors.c_0f3d2e }
        return play(container, v, Kind.SAVE, color)
    }

    /**
     * يرسم أثرًا واحدًا فوق العنصر [anchor] جوه [container].
     * يرجّع false لو الحركة مش ممكنة (مطفّية أو مقاس غلط).
     */
    fun play(container: ViewGroup, anchor: View, kind: Kind, color: Int, onEnd: (() -> Unit)? = null): Boolean {
        if (anchor.width <= 0 || anchor.height <= 0) {
            onEnd?.invoke()
            return false
        }
        return try {
            val loc = IntArray(2)
            anchor.getLocationInWindow(loc)
            val cloc = IntArray(2)
            container.getLocationInWindow(cloc)
            val cx = loc[0] - cloc[0] + anchor.width / 2f
            val cy = loc[1] - cloc[1] + anchor.height / 2f
            val base = maxOf(anchor.width, anchor.height) * sizeFactor(kind)
            val view = FxView(container.context, kind, color, base)
            view.layoutParams = FrameLayout.LayoutParams((base * 2).toInt(), (base * 2).toInt()).apply {
                leftMargin = (cx - base).toInt()
                topMargin = (cy - base).toInt()
            }
            container.addView(view)
            val anim = ValueAnimator.ofFloat(0f, 1f)
            anim.duration = durationMs(kind).toLong()
            anim.interpolator = DecelerateInterpolator()
            anim.addUpdateListener {
                view.t = it.animatedFraction
                view.invalidate()
            }
            anim.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    try { container.removeView(view) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                    onEnd?.invoke()
                }
            })
            anim.start()
            true
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            onEnd?.invoke()
            false
        }
    }

    /** طبقة الرسم: نجمة صغيرة (ضغط/إنجاز) أو علامة صح تُرسم (حفظ). */
    private class FxView(ctx: Context, private val kind: Kind, color: Int, private val base: Float) : View(ctx) {
        var t: Float = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * resources.displayMetrics.density
            this.color = color
        }
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.alpha = (alphaAt(t) * 255).toInt().coerceIn(0, 255)
            val cx = width / 2f
            val cy = height / 2f
            val r = base * scaleAt(t)
            when (kind) {
                Kind.SAVE -> {
                    // علامة صح تُرسم تدريجيًا
                    val p = path.apply { reset(); moveTo(cx - r * 0.5f, cy); lineTo(cx - r * 0.1f, cy + r * 0.4f); lineTo(cx + r * 0.55f, cy - r * 0.45f) }
                    canvas.drawPath(p, paint)
                }
                else -> {
                    // نجمة ثمانية صغيرة تتفتح
                    val p = path.apply { reset() }
                    for (k in 0 until 2) {
                        for (i in 0 until 4) {
                            val a = Math.toRadians((i * 90 + k * 45).toDouble())
                            val x = cx + (r * Math.cos(a)).toFloat()
                            val y = cy + (r * Math.sin(a)).toFloat()
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        p.close()
                    }
                    canvas.drawPath(p, paint)
                }
            }
        }
    }
}
