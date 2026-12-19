package com.daftari.app.blk2.sys

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2

/**
 * SYS-100 — حركة الخط بتتبع مسار SVG.
 *
 * المسار بيتحلل فعليًا بـ`SvgPath` (M L C Q S A Z)، والنص بيتحرك على طوله بنسبة متحركة،
 * والزاوية بتتغيّر مع ميل المسار. مفيش WebView ولا مكتبة رسم.
 *
 * المسار الافتراضي هنا مسار تجريبي مرسوم للعرض (منحنى)، وممكن تحطّ مسارك.
 */
class S100SvgText : Fragment() {

    private var animator: ValueAnimator? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = SysStore(ctx)
        val sc = B2.screen(ctx, "الخط على مسار", "نص بيمشي على مسار SVG")
        val col = sc.col

        // المسار ثابت في الكود. كان مفتاحًا في المخزن ما بيكتبهوش أي كود، ومساره نص تقني
        // ما ينفعش يظهر للمستخدم ولا يتكتب في واجهة.
        val d = DEFAULT_PATH
        val points = SvgPath.flatten(d, 30)
        val len = SvgPath.length(points)

        col.addView(B2.section(ctx, "المسار"))
        col.addView(B2.statRow(ctx, "عدد النقاط", com.daftari.app.U.digits(points.size.toString())))
        col.addView(B2.statRow(ctx, "طول المسار", com.daftari.app.U.digits(String.format("%.0f", len))))


        val canvasView = PathText(ctx, d)
        col.addView(canvasView.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 180)).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })
        // الحركة اللانهائية بتحترم «تقليل الحركة» — كان بيتجاهلها تمامًا.
        val still = com.daftari.app.data.Prefs(ctx).reduceMotion
        canvasView.fraction = if (still) 1f else 0f
        if (!still) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 4200
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { a ->
                    canvasView.fraction = a.animatedValue as Float
                    canvasView.invalidate()
                }
                start()
            }
        }

        col.addView(B2.note(ctx, if (still) "الحركة متوقفة لأن «تقليل الحركة» مفعّل." else "الحركة بتتوقف لو فعّلت «تقليل الحركة» أو وضع الثبات."))
        return sc.root
    }

    override fun onPause() {
        super.onPause()
        try { animator?.pause() } catch (e: Throwable) {}
    }

    override fun onResume() {
        super.onResume()
        try { animator?.resume() } catch (e: Throwable) {}
    }

    override fun onDestroyView() {
        super.onDestroyView()
        try { animator?.cancel() } catch (e: Throwable) {}
        animator = null
    }

    companion object {
        const val DEFAULT_PATH = "M10 140 C 80 20, 200 20, 280 90 S 420 160, 500 60"
    }
}

/** يرسم المسار والنص عليه. */
class PathText(ctx: Context, private val d: String) : View(ctx) {

    var fraction = 0f

    private val points = SvgPath.flatten(d, 30)
    private val path = Path()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66C9A227; style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC9A227.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9FB6C2.toInt()   // B2.SUB — كان INK #1B2430 على كانفس كحلي (١٫١٩:١)
        textSize = 15f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
    }
    private val label = "دفتري"

    override fun onDraw(canvas: Canvas) {
        if (points.size < 2) return
        val sx = width.toFloat() / 520f
        val sy = height.toFloat() / 190f
        canvas.save()
        canvas.scale(sx, sy)
        path.reset()
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
        canvas.drawPath(path, stroke)
        val p = SvgPath.pointAt(points, fraction)
        if (p != null) {
            canvas.drawCircle(p.x, p.y, 3.2f * resources.displayMetrics.density / sx, dot)
            canvas.save()
            canvas.translate(p.x, p.y - 10f)
            canvas.rotate(SvgPath.angleAt(points, fraction))
            canvas.drawText(label, 0f, 0f, text)
            canvas.restore()
        }
        canvas.restore()
    }
}
