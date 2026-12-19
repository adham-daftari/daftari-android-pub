package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * عرض رسم واحد من مكتبة الرسوم الهندسية (البند ٨ من ضياء).
 * الرسم هندسي بالكامل، بلون التمييز، بلا صور ولا ذوات أرواح.
 */
class IllustrationView(ctx: Context, private val id: String) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        color = try { ctx.resources.getColor(com.daftari.app.R.color.accent, null) } catch (e: Throwable) { AppColors.c_0f3d2e }
    }
    private val box = RectF()

    /** يغيّر اللون (مثلًا للخلفيات الغامقة). */
    fun tint(color: Int) { paint.color = color; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 6f * resources.displayMetrics.density
        box.set(pad, pad, width - pad, height - pad)
        if (box.width() <= 0f || box.height() <= 0f) return
        // نحافظ على نسبة الرسم مربعة في وسط المساحة
        val side = minOf(box.width(), box.height())
        val cx = box.centerX(); val cy = box.centerY()
        val square = RectF(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f)
        try { Illustrations.draw(canvas, id, square, paint) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }
}
