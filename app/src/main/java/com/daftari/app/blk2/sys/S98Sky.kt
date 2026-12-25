package com.daftari.app.blk2.sys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.data.Prefs
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * SYS-98 — سماء اليوم بقبة وشمس وقمر.
 *
 * الموضع محسوب من Astro لموقعك وللوقت الحالي: الجسم بيرسم على القبة في مكانه الحقيقي
 * (إسقاط سمتي)، والارتفاع والسمت ونسبة الإضاءة معروضة كأرقام. مفيش قوس ثابت.
 */
class S98Sky : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "سماء اليوم", "الشمس والقمر في مكانهم")
        val col = sc.col

        // على جهاز جديد `locationSet` بـfalse، فالقبة كانت بتطلع فاضية تمامًا رغم إن فيه
        // إحداثيات افتراضية في `Prefs`. بنحسب على الافتراضي ونقول للمستخدم إنه افتراضي.
        val hasPlace = prefs.locationSet
        val lat = if (hasPlace) prefs.lat else 30.0444
        val lon = if (hasPlace) prefs.lon else 31.2357
        val now = LocalDateTime.now(ZoneOffset.UTC)
        val sun = Astro.sun(now, lat, lon)
        val moon = Astro.moon(now, lat, lon)

        col.addView(DomeView(ctx, sun, moon).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 250)).apply {
                topMargin = B2.dp(ctx, 6)
            }
        })

        if (!hasPlace) col.addView(B2.note(ctx, "الموضع لسه ما اتحددش، والقبة محسوبة على القاهرة كافتراضي. حدّد مدينتك عشان تبقى على موضعك."))
        col.addView(B2.section(ctx, "الأرقام", onDark = true))
        col.addView(B2.statRow(ctx, "الشمس · الارتفاع", sun?.let { com.daftari.app.U.digits(String.format("%.1f", it.altitudeDeg)) + "°" } ?: "—"))
        col.addView(B2.statRow(ctx, "الشمس · السمت", sun?.let { com.daftari.app.U.digits(String.format("%.0f", it.azimuthDeg)) + "°" } ?: "—"))
        col.addView(B2.statRow(ctx, "القمر · الارتفاع", moon?.let { com.daftari.app.U.digits(String.format("%.1f", it.altitudeDeg)) + "°" } ?: "—"))
        col.addView(B2.statRow(ctx, "القمر · السمت", moon?.let { com.daftari.app.U.digits(String.format("%.0f", it.azimuthDeg)) + "°" } ?: "—"))
        col.addView(B2.statRow(ctx, "إضاءة القمر", moon?.let { com.daftari.app.U.digits(String.format("%.0f", it.illumination * 100)) + "٪ · " + it.phaseName } ?: "—"))
        col.addView(B2.statRow(ctx, "تحت الأفق", listOfNotNull(
            sun?.let { if (it.aboveHorizon) null else "الشمس" },
            moon?.let { if (it.aboveHorizon) null else "القمر" }
        ).joinToString(" · ").ifBlank { "لا شيء" }))

        col.addView(B2.section(ctx, "طريقة الحساب"))
        col.addView(B2.t(ctx,
            "الشمس: معادلة الوقت والميل (تقريب NOAA). القمر: عناصر مدارية متوسطة (تقريب Meeus) " +
            "ونسبة الإضاءة من زاوية الاستطالة. الدقة المتوقعة: أقل من درجة للشمس وحوالي ثلث درجة للقمر.",
            11f, B2.SUB).apply { setLineSpacing(0f, 1.5f) })
        if (!hasPlace) col.addView(B2.note(ctx, "موقعك مش متسجل، فالقبة فاضية والأرقام «—». سجّل الموقع من إعدادات الصلاة."))
        col.addView(B2.note(ctx, "السماء بتتحسب عند فتح الشاشة."))
        return sc.root
    }
}

/** قبة نصف دائرية: الشمال فوق، والجسم على إسقاطه السمتي. */
class DomeView(ctx: Context, private val sun: Astro.Body?, private val moon: Astro.Moon?) : View(ctx) {

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF10203A.toInt(); style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55C9A227; style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF2C14E.toInt(); style = Paint.Style.FILL }
    private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDCE3F0.toInt(); style = Paint.Style.FILL }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFA8B0C4.toInt(); textSize = 10f * resources.displayMetrics.density
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = 0.46f * minOf(w, h)
        canvas.drawCircle(cx, cy, r, bg)
        canvas.drawCircle(cx, cy, r, line)
        canvas.drawCircle(cx, cy, r * 0.66f, line)
        canvas.drawCircle(cx, cy, r * 0.33f, line)
        // **الخط الأفقي اتشال بقصد.** محور الشرق-الغرب المار بالسمت كان بيتقرا كأفق،
        // والمحيط هو الأفق الحقيقي في الإسقاط ده. نقطة صغيرة في المركز بتحمل الدلالة بدله.
        canvas.drawCircle(cx, cy, 3f * resources.displayMetrics.density, line)

        val sunSize = 11f * resources.displayMetrics.density
        val moonSize = 8f * resources.displayMetrics.density
        sun?.let {
            if (it.altitudeDeg >= 0) {
                val p = Astro.project(it.altitudeDeg, it.azimuthDeg)
                // المركز عند ٠٫٩٢ من الارتفاع ونص القطر ٠٫٨٠ منه، فالجسم القريب من الأفق
                // جنوبًا بينزل تحت الحافة (٠٫٩٢ + ٠٫٨٠ = ١٫٧٢ من الارتفاع) ويختفي.
                // القص هنا بيخلّي العلامة تلتصق بالحافة بدل ما تختفي — مش إعادة تصميم للقبة.
                val px = (cx + (p.first * r).toFloat()).coerceIn(sunSize, w - sunSize)
                val py = (cy + (p.second * r).toFloat()).coerceIn(sunSize, h - sunSize)
                canvas.drawCircle(px, py, sunSize, sunPaint)
            }
        }
        moon?.let {
            if (it.altitudeDeg >= 0) {
                val p = Astro.project(it.altitudeDeg, it.azimuthDeg)
                val px = (cx + (p.first * r).toFloat()).coerceIn(moonSize, w - moonSize)
                val py = (cy + (p.second * r).toFloat()).coerceIn(moonSize, h - moonSize)
                canvas.drawCircle(px, py, moonSize, moonPaint)
            }
        }

        canvas.drawText("ش", cx - 6f, cy - r - 6f, label)
        canvas.drawText("ج", cx + r + 6f, cy + 4f, label)
        canvas.drawText("ق", cx - 4f, cy + r - 6f, label)
        canvas.drawText("غ", cx - r - 18f, cy + 4f, label)
    }
}
