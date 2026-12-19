package com.daftari.app.ui.home

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * قرص السماء (الأسطرلاب): تدريج السمت، القبة، مسار الشمس ٢٤ ساعة، علامات الصلوات،
 * الشمس الآن، والقمر بطوره وزاوية هلاله.
 *
 * الرسم كله في فضاء ٢١٤×٢١٤ وحدة (نفس viewBox في التصميم) وبعدين بيتحجّم للعرض المتاح.
 * المواقيت بتيجي جاهزة من PrayerEngine؛ اللي هنا بيسأل HomeAstro عن المواضع بس.
 */
class SkyPlateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** المواقيت بالساعات العشرية + الموقع + ميل الشمس + لحظة الرسم للقمر. */
    data class PlateTimes(
        val lat: Double,
        val lon: Double,
        val tzHours: Double,
        val fajr: Double,
        val rise: Double,
        val noon: Double,
        val asr: Double,
        val maghrib: Double,
        val isha: Double,
        val declination: Double,
        val dateUtcMillis: Long
    )

    private var times: PlateTimes? = null
    private var nowH: Double = 0.0

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private val brass = LinearGradient(
        0.14f * SIZE, 0f, 0.82f * SIZE, SIZE,
        intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY),
        floatArrayOf(0f, 0.22f, 0.52f, 0.78f, 1f),
        Shader.TileMode.CLAMP
    )
    private val sheen = RadialGradient(
        0.32f * SIZE, 0.18f * SIZE, 0.80f * SIZE,
        intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY),
        floatArrayOf(0f, 0.38f, 1f),
        Shader.TileMode.CLAMP
    )
    private val vignette = RadialGradient(
        0.68f * SIZE, 0.84f * SIZE, 0.74f * SIZE,
        intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY),
        floatArrayOf(0.40f, 1f),
        Shader.TileMode.CLAMP
    )
    private val dome = RadialGradient(
        0.42f * SIZE, 0.30f * SIZE, 0.85f * SIZE,
        intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY),
        floatArrayOf(0f, 0.60f, 1f),
        Shader.TileMode.CLAMP
    )
    private val gold = LinearGradient(
        0f, 0f, SIZE, SIZE,
        intArrayOf(ScopedPalette.EMERALD, ScopedPalette.EMERALD, ScopedPalette.EMERALD),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )

    private val bandPath = Path()
    private val pathUp = Path()
    private val pathDown = Path()
    private val moonLit = Path()
    private val moonRect = RectF()

    fun setData(times: PlateTimes?, nowH: Double) {
        this.times = times
        this.nowH = nowH
        invalidate()
    }

    private fun skyR(alt: Double): Double =
        if (alt >= 0) R_SKY * (ALT_MAX - alt) / (ALT_MAX - ALT_MIN)
        else HORIZON_R + (R_NIGHT - HORIZON_R) * min(1.0, -alt / -ALT_MIN)

    private fun px(r: Double, azDeg: Double): Float = (CENTER + r * sin(azDeg * D2R)).toFloat()
    private fun py(r: Double, azDeg: Double): Float = (CENTER - r * cos(azDeg * D2R)).toFloat()

    override fun onDraw(canvas: Canvas) {
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        val scale = side / SIZE
        canvas.save()
        canvas.translate((width - side) / 2f, (height - side) / 2f)
        canvas.scale(scale, scale)

        drawPlateBody(canvas)
        val t = times
        if (t != null) {
            drawSunPath(canvas, t)
            drawPrayerMarks(canvas, t)
        }
        drawCardinals(canvas)
        if (t != null) {
            drawSunNow(canvas, t)
            drawMoon(canvas, t)
        }
        fill.shader = null
        fill.color = ScopedPalette.EMERALD
        canvas.drawCircle(CENTER, CENTER, 1.1f, fill)

        canvas.restore()
    }

    private fun drawPlateBody(canvas: Canvas) {
        fill.shader = brass
        canvas.drawCircle(CENTER, CENTER, R_PLATE, fill)
        fill.shader = vignette
        canvas.drawCircle(CENTER, CENTER, R_PLATE, fill)
        fill.shader = sheen
        canvas.drawCircle(CENTER, CENTER, R_PLATE, fill)
        fill.shader = null

        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 0.9f
        canvas.drawCircle(CENTER, CENTER, R_PLATE - 0.7f, stroke)

        // تدريج السمت كل ١٠ درجات، وكل ٩٠ درجة أطول وأغمق
        for (i in 0 until 36) {
            val az = i * 10.0
            val major = i % 9 == 0
            val r1 = if (major) 89.0 else 90.5
            stroke.color = if (major) ScopedPalette.GOLD else ScopedPalette.GOLD
            stroke.strokeWidth = if (major) 1.1f else 0.5f
            canvas.drawLine(px(r1, az), py(r1, az), px(93.0, az), py(93.0, az), stroke)
        }

        fill.shader = dome
        canvas.drawCircle(CENTER, CENTER, R_SKY.toFloat(), fill)
        fill.shader = null

        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 0.9f
        canvas.drawCircle(CENTER, CENTER, HORIZON_R.toFloat(), stroke)
        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 0.7f
        canvas.drawCircle(CENTER, CENTER + 1f, HORIZON_R.toFloat(), stroke)

        // الشريط اللي تحت الأفق أغمق
        bandPath.reset()
        bandPath.fillType = Path.FillType.EVEN_ODD
        bandPath.addCircle(CENTER, CENTER, R_SKY.toFloat(), Path.Direction.CW)
        bandPath.addCircle(CENTER, CENTER, HORIZON_R.toFloat(), Path.Direction.CW)
        fill.color = ScopedPalette.NAVY
        canvas.drawPath(bandPath, fill)
        fill.color = Color.TRANSPARENT
    }

    private fun drawSunPath(canvas: Canvas, t: PlateTimes) {
        pathUp.reset()
        pathDown.reset()
        var startedUp = false
        var startedDown = false
        for (k in 0..96) {
            val hh = t.noon - 12.0 + k * 24.0 / 96.0
            val sp = HomeAstro.sunPos(hh, t.noon, t.declination, t.lat)
            val r = min(R_SKY, skyR(sp.alt))
            val x = px(r, sp.az)
            val y = py(r, sp.az)
            if (sp.alt >= 0) {
                if (!startedUp) { pathUp.moveTo(x, y); startedUp = true } else pathUp.lineTo(x, y)
            } else {
                if (!startedDown) { pathDown.moveTo(x, y); startedDown = true } else pathDown.lineTo(x, y)
            }
        }

        stroke.pathEffect = DashPathEffect(floatArrayOf(1.6f, 2.2f), 0f)
        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 1.1f
        canvas.drawPath(pathDown, stroke)
        stroke.pathEffect = null

        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 1.7f
        stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(pathUp, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
    }

    private fun drawPrayerMarks(canvas: Canvas, t: PlateTimes) {
        val marks = doubleArrayOf(t.fajr, t.rise, t.noon, t.asr, t.maghrib, t.isha)
        for (h in marks) {
            val sp = HomeAstro.sunPos(h, t.noon, t.declination, t.lat)
            val x = px(skyR(sp.alt), sp.az)
            val y = py(skyR(sp.alt), sp.az)
            val past = nowH > h
            fill.color = if (past) ScopedPalette.NAVY else ScopedPalette.EMERALD
            canvas.drawCircle(x, y, 2.1f, fill)
            stroke.color = if (past) ScopedPalette.GOLD else ScopedPalette.GOLD
            stroke.strokeWidth = 0.55f
            canvas.drawCircle(x, y, 2.1f, stroke)
        }
    }

    private fun drawCardinals(canvas: Canvas) {
        val dirs = arrayOf("شمال", "شرق", "جنوب", "غرب")
        for (i in dirs.indices) {
            val az = i * 90.0
            val x = px(85.4, az)
            val y = py(85.4, az) + 2.1f
            text.textSize = 6.2f
            text.color = ScopedPalette.NAVY
            canvas.drawText(dirs[i], x + 0.45f, y + 0.45f, text)
            text.color = ScopedPalette.CREAM
            canvas.drawText(dirs[i], x, y, text)
        }
    }

    private fun drawSunNow(canvas: Canvas, t: PlateTimes) {
        val now = HomeAstro.sunPos(nowH, t.noon, t.declination, t.lat)
        val x = px(min(R_SKY, skyR(now.alt)), now.az)
        val y = py(min(R_SKY, skyR(now.alt)), now.az)

        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 0.8f
        canvas.drawLine(CENTER, CENTER, x, y, stroke)

        fill.shader = gold
        canvas.drawCircle(x, y, 4.6f, fill)
        fill.shader = null
        stroke.color = ScopedPalette.GOLD
        stroke.strokeWidth = 0.6f
        canvas.drawCircle(x, y, 4.6f, stroke)
    }

    private fun drawMoon(canvas: Canvas, t: PlateTimes) {
        // ١٥ ديسمبر ٢٠٢٦: القمر باللحظة الحالية زي الشمس — كان بيترسم على الظهر
        val moon = HomeAstro.moonPos(t.dateUtcMillis, t.lat, t.lon, t.tzHours, nowH)
        val mx = px(min(R_SKY, skyR(moon.alt)), moon.az)
        val my = py(min(R_SKY, skyR(moon.alt)), moon.az)

        val mr = 10.5f
        val rx = (mr * kotlin.math.abs(1.0 - 2.0 * moon.illum)).toFloat()
        val sweepPositive = moon.illum > 0.5

        moonLit.reset()
        moonLit.moveTo(mx - mr, my)
        moonRect.set(mx - mr, my - mr, mx + mr, my + mr)
        moonLit.arcTo(moonRect, 180f, 180f, false)
        moonRect.set(mx - rx, my - mr, mx + rx, my + mr)
        moonLit.arcTo(moonRect, 0f, if (sweepPositive) 180f else -180f, false)
        moonLit.close()

        if (moon.alt >= 0) {
            val now = HomeAstro.sunPos(nowH, t.noon, t.declination, t.lat)
            val sx = px(min(R_SKY, skyR(now.alt)), now.az)
            val sy = py(min(R_SKY, skyR(now.alt)), now.az)
            val dirSun = ((atan2((sx - mx).toDouble(), -(sy - my).toDouble()) * R2D + 360.0) % 360.0).toFloat()

            stroke.color = ScopedPalette.GOLD
            stroke.strokeWidth = 0.5f
            canvas.drawCircle(mx, my, mr, stroke)

            canvas.save()
            canvas.rotate(dirSun, mx, my)
            fill.color = ScopedPalette.CREAM
            canvas.drawPath(moonLit, fill)
            canvas.restore()
        } else {
            canvas.save()
            canvas.rotate(moon.tilt.toFloat(), mx, my)
            fill.color = ScopedPalette.EMERALD
            canvas.drawPath(moonLit, fill)
            canvas.restore()

            stroke.color = ScopedPalette.GOLD
            stroke.strokeWidth = 0.6f
            stroke.pathEffect = DashPathEffect(floatArrayOf(1.2f, 1.2f), 0f)
            canvas.drawCircle(mx, my, mr, stroke)
            stroke.pathEffect = null
        }
    }

    private companion object {
        const val SIZE = 214f
        const val CENTER = 107f
        const val R_PLATE = 101f
        const val R_SKY = 88.0
        const val ALT_MIN = -30.0
        const val ALT_MAX = 90.0
        const val HORIZON_R = R_SKY * ALT_MAX / (ALT_MAX - ALT_MIN)
        const val R_NIGHT = 71.0
        const val D2R = Math.PI / 180.0
        const val R2D = 180.0 / Math.PI
    }
}
