package com.daftari.app.ui.design

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.daftari.app.data.Prefs

/**
 * انتقالات «البوابة» (البند ٤ من ضياء): الضغط على بطاقة يوسّعها لشاشة كاملة كما
 * تُفتح بوابة أو مخطوط، والرجوع يطويها. الزمن بين ٢٠٠ و٣٢٠ ملّي ثانية، والحركة
 * بتتعطّل تمامًا مع تقليل الحركة أو توفير الطاقة (فتح وطيّ فوريين).
 *
 * التنفيذ من غير مكتبات انتقالات: صورة البطاقة بتتوسّع كطبقة فوق الشاشة الجديدة،
 * فالتكلفة رسم صورة واحدة كل إطار — خفيفة على الأجهزة الضعيفة.
 */
object Gate {

    const val MIN_MS = 200
    const val MAX_MS = 320

    /** ساكن = تقليل الحركة أو توفير الطاقة. */
    fun still(ctx: Context): Boolean = try {
        val p = Prefs(ctx)
        p.reduceMotion || p.powerSaving
    } catch (e: Throwable) {
        false
    }

    /**
     * مدة الانتقال: صفر في الوضع الساكن، وإلا بين ٢٠٠ و٣٢٠ حسب الحمل المقاس
     * (٠ = جهاز خفيف، ١ = ثقيل) — الأثقل ياخد وقتًا أطول شوية عشان الحركة تبان ناعمة.
     */
    fun durationMs(still: Boolean, load: Float): Int {
        if (still) return 0
        val l = load.coerceIn(0f, 1f)
        return (MIN_MS + (MAX_MS - MIN_MS) * l).toInt().coerceIn(MIN_MS, MAX_MS)
    }

    private fun snapshot(v: View): Bitmap? = try {
        if (v.width <= 0 || v.height <= 0) null
        else {
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            bmp
        }
    } catch (e: Throwable) {
        com.daftari.app.CrashGuard.log(e)
        null
    }

    /**
     * فتح البوابة: صورة البطاقة تتوسّع لحد ما تملأ الحاوية، والشاشة الجديدة ظاهرة تحتها.
     * يرجّع false لو الحركة مش ممكنة (الوضع الساكن أو مقاس غلط)، وساعتها بينفّذ [onEnd] فورًا.
     */
    fun open(container: ViewGroup, source: View, durationMs: Int, onEnd: (() -> Unit)? = null): Boolean {
        if (durationMs <= 0 || container.width <= 0 || container.height <= 0) {
            onEnd?.invoke()
            return false
        }
        val bmp = snapshot(source) ?: run { onEnd?.invoke(); return false }
        return try {
            val loc = IntArray(2)
            source.getLocationInWindow(loc)
            val cloc = IntArray(2)
            container.getLocationInWindow(cloc)
            val left = loc[0] - cloc[0]
            val top = loc[1] - cloc[1]
            val iv = ImageView(container.context).apply {
                scaleType = ImageView.ScaleType.FIT_XY
                setImageBitmap(bmp)
                contentDescription = null
                elevation = 12f * container.resources.displayMetrics.density
            }
            val lp0 = FrameLayout.LayoutParams(source.width, source.height).apply {
                leftMargin = left
                topMargin = top
            }
            container.addView(iv, lp0)
            val start = Rect(left, top, left + source.width, top + source.height)
            val end = Rect(0, 0, container.width, container.height)
            val anim = ValueAnimator.ofFloat(0f, 1f)
            anim.duration = durationMs.toLong()
            anim.interpolator = DecelerateInterpolator()
            anim.addUpdateListener { a ->
                val f = a.animatedFraction
                val lp = iv.layoutParams as FrameLayout.LayoutParams
                lp.leftMargin = (start.left + (end.left - start.left) * f).toInt()
                lp.topMargin = (start.top + (end.top - start.top) * f).toInt()
                lp.width = (start.width() + (end.width() - start.width()) * f).toInt()
                lp.height = (start.height() + (end.height() - start.height()) * f).toInt()
                iv.layoutParams = lp
            }
            anim.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    try { container.removeView(iv) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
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

    /** طيّ البوابة عند الرجوع: الشاشة الحالية تنكمش وتختفي، وبعدها يتم الرجوع فعليًا. */
    fun fold(root: View, durationMs: Int, onEnd: () -> Unit): Boolean {
        if (durationMs <= 0 || root.width <= 0 || root.height <= 0) {
            onEnd()
            return false
        }
        return try {
            root.pivotX = root.width / 2f
            root.pivotY = 0f
            root.animate()
                .scaleX(0.92f).scaleY(0.92f).alpha(0f)
                .setDuration(durationMs.toLong())
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { try { onEnd() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
                .start()
            true
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            onEnd()
            false
        }
    }
}
