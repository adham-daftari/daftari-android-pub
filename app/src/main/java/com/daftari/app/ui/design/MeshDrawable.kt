package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.daftari.app.R
import com.daftari.app.data.Prefs

/**
 * نسيج «المشربية الحية» (البند ٣ من ضياء) كخلفية كاملة للشاشة.
 *
 * الشبكة تُرسم خوارزميًا من وحدة الأنماط الهندسية (v5)، وبتتحرك بخفة مع تمرير
 * الشاشة، وميل الجهاز اختياري. وبتخضع لحارس معدل الإطارات: لو الرسم اتأخر وقت
 * الحركة الحركة بتوقف والشبكة تفضل ساكنة.
 *
 * في وضع تقليل الحركة أو توفير الطاقة: بترسم ساكنة بنفس الشفافية، فتباين النص
 * ما بيتغيرش. والشبكة خلفية تحت المحتوى، مش فوقه.
 */
class MeshDrawable(ctx: Context) : Drawable(), SensorEventListener {

    private val appCtx = ctx.applicationContext
    private val prefs = Prefs(appCtx)

    /** ساكن = تقليل الحركة أو توفير الطاقة. */
    var still: Boolean = MeshLogic.still(prefs.reduceMotion, prefs.powerSaving)
        private set

    private val guard = MeshLogic.FrameGuard()
    private var lastDrawNs = 0L
    private var motion = false
    private var scrollPx = 0f
    private var tiltX = 0f
    private var tiltY = 0f
    private var sensor: SensorManager? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        color = Color.argb(MeshLogic.strokeAlpha(), 201, 162, 39)
    }

    /**
     * **الأرضية قبل الشبكة.** الرسم ده بيترسم كـ`background` للـ`ScrollView` في `Ui.page`،
     * و`background` **بيستبدل** اللون اللي `setBackgroundColor(cream)` حاطه. ولأن `draw()` كان
     * بيرسم خطوط بس ومبيملاش، اللي كان بيبان هو خلفية الـwindow (`@color/c_bg` = `#0A1224`).
     *
     * يعني كل شاشات الأدوات كانت كحلي غامق، وكل النص اللي بره الكروت (`Ui.body` بـ`ink`،
     * `Ui.heading`، `Ui.muted`) كان مكتوب لكريمي وقاعد على كحلي — تباين ١.٢٣:١ للنص الأساسي.
     * الخلفية الكحلي **ريجريشن** مش تصميم: الوثيقة فوق بتقول «تباين النص ما بيتغيرش».
     */
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = appCtx.resources.getColor(R.color.cream, null)
    }

    /** تغذية التمرير: إزاحة صغيرة ومحدودة. */
    fun setScroll(px: Float) {
        if (still || guard.stopped) return
        if (px == scrollPx) return
        scrollPx = px
        motion = true
        invalidateSelf()
    }

    /** سبب توقف الحركة لو الحارس وقفها (للعرض الشفاف في الإعدادات). */
    fun guardReason(): String = if (guard.stopped) guard.reason else ""

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        // الأرضية الأول، وبعدها الشبكة فوقها.
        canvas.drawRect(b, fill)
        val cell = MeshLogic.CELL_DP * appCtx.resources.displayMetrics.density
        val (ox, oy) = MeshLogic.offset(scrollPx, tiltX, tiltY, cell)
        val cols = (b.width() / cell).toInt() + 2
        val rows = (b.height() / cell).toInt() + 2
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.clipRect(0, 0, b.width(), b.height())
        for (s in MeshLogic.lattice(cols, rows, cell, ox - cell, oy - cell)) {
            canvas.drawLine(s.x1, s.y1, s.x2, s.y2, paint)
        }
        canvas.restore()

        if (still || guard.stopped) {
            lastDrawNs = 0L
            motion = false
            return
        }
        if (motion) {
            val now = System.nanoTime()
            if (lastDrawNs != 0L) guard.sample((now - lastDrawNs) / 1_000_000.0)
            lastDrawNs = now
            motion = false
        }
        startSensorIfWanted()
    }

    /**
     * 2026-12-12: شرط إمالة الخلفية كان مدفونًا في onDraw وstartSensorIfWanted فماكانش قابل للاختبار،
     * والمفتاح نفسه ماكانش له شاشة. بقى دالة نقية: الاختبار بيثبت إن المفتاح بيغيّر السلوك فعلًا.
     */
    companion object {
        fun wantsTilt(meshTilt: Boolean, still: Boolean, hasSensor: Boolean, stopped: Boolean): Boolean =
            !still && meshTilt && hasSensor && !stopped
    }

    private fun startSensorIfWanted() {
        if (!wantsTilt(prefs.meshTilt, still, hasSensor = true, stopped = guard.stopped) || sensor != null) return
        try {
            val sm = appCtx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            if (sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)) sensor = sm
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val v = event?.values ?: return
        if (event.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        if (still || guard.stopped) return
        tiltX = (v[0] / 9.81f).coerceIn(-1f, 1f)
        tiltY = (v[1] / 9.81f).coerceIn(-1f, 1f)
        motion = true
        invalidateSelf()
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
