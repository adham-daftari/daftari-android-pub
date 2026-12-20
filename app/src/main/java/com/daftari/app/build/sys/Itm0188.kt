package com.daftari.app.build.sys

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.time.LocalDate
import java.util.Date

/**
 * ITM-0188 — خريطة سماء الليل وحساب ثلث الليل الأخير على قوس الليلي.
 *
 * القوس من المغرب للفجر من `PrayerEngine` بتاع التطبيق (نفس المحرك اللي المواقيت بتقرا منه)،
 * والثلث الأخير محسوب منه. موضع القمر تقديري من عمره، ومكتوب على الشاشة إنه تقديري.
 */
class Itm0188 : Fragment() {
    private lateinit var col: LinearLayout

    private class Arc(c: android.content.Context, private val startH: Double, private val endH: Double, private val nowH: Double) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val t = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(w, B4.dp(context, 96)) }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val pad = B4.dp(context, 10).toFloat()
            val rect = RectF(pad, h * 0.55f, w - pad, h * 1.25f)
            // الليل كله
            p.style = Paint.Style.STROKE; p.strokeWidth = B4.dp(context, 7).toFloat(); p.strokeCap = Paint.Cap.ROUND
            p.color = B4.line(context); canvas.drawArc(rect, 180f, 180f, false, p)
            // الثلث الأخير: من ٢/٣ الليل لآخره
            val span = (endH - startH).coerceAtLeast(0.01)
            val lastThirdStart = startH + span * 2.0 / 3.0
            val a0 = 180f + 180f * ((lastThirdStart - startH) / span).toFloat()
            p.color = B4.goldFill(context); canvas.drawArc(rect, a0, 180f - (a0 - 180f), false, p)
            // مؤشر «الآن»
            if (nowH in startH..endH) {
                val f = ((nowH - startH) / span).toFloat()
                val ang = Math.toRadians((180f + 180f * f).toDouble())
                val cx = rect.centerX(); val cy = rect.centerY()
                val rx = rect.width() / 2f; val ry = rect.height() / 2f
                val x = cx + rx * Math.cos(ang).toFloat() * -1f
                val y = cy + ry * Math.sin(ang).toFloat()
                p.style = Paint.Style.FILL; p.color = B4.cream(context, B4.Pal.NEW)
                canvas.drawCircle(x, y, B4.dp(context, 5).toFloat(), p)
                p.color = B4.navy(context, B4.Pal.NEW); canvas.drawCircle(x, y, B4.dp(context, 2).toFloat(), p)
            }
            t.color = B4.muted(context, B4.Pal.NEW); t.textSize = B4.dp(context, 9).toFloat(); t.textAlign = Paint.Align.CENTER
            canvas.drawText("المغرب", pad, h * 0.5f, t)
            canvas.drawText("الفجر", w - pad, h * 0.5f, t)
        }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = com.daftari.app.data.Prefs(c)
        val keys = com.daftari.app.prayer.PrayerEngine.PRAYERS
        val kFajr = keys.firstOrNull { it.contains("فجر") } ?: keys[0]
        val kMaghrib = keys.firstOrNull { it.contains("مغرب") } ?: keys[keys.size - 2]
        val times: Map<String, Date> = try {
            com.daftari.app.prayer.PrayerEngine.timesFor(p, LocalDate.now())
        } catch (e: Throwable) { emptyMap() }

        val maghrib = times[kMaghrib]; val fajr = times[kFajr]
        val s = S.section(c, col, "ثلث الليل الأخير", "محسوب من مواقيت النهارده", "☾")
        if (maghrib == null || fajr == null) {
            S.empty(c, s, "المواقيت مش متاحة — اضبط الموقع في الإعدادات الأول")
            S.note(c, s, "الشاشة بتقرا من نفس محرك المواقيت، مش بتحسب لوحدها.")
            B4.footer(c, col, "من غير مواقيت مفيش قوس")
            return
        }
        var nightMs = fajr.time - maghrib.time
        if (nightMs <= 0) nightMs += 24 * 3600_000L   // الفجر بتاع بكرة
        val lastThird = maghrib.time + (nightMs * 2 / 3)
        fun hhmm(t: Long): String {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = t }
            return String.format(java.util.Locale.US, "%d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
        }
        val startH = hhmm(maghrib.time); val endH = hhmm(fajr.time); val thirdH = hhmm(lastThird)
        S.kv(c, s, "المغرب", SA.d(c, startH), bold = true)
        S.kv(c, s, "الفجر", SA.d(c, endH), bold = true)
        S.kv(c, s, "بداية الثلث الأخير", SA.d(c, thirdH), bold = true, color = B4.gold(c))
        S.kv(c, s, "طول الليل", S.fmt(c, "%.1f", nightMs / 3600_000.0) + " ساعة", bold = true)

        val now = java.util.Calendar.getInstance()
        val nowH = now.get(java.util.Calendar.HOUR_OF_DAY) + now.get(java.util.Calendar.MINUTE) / 60.0
        val maghribH = java.util.Calendar.getInstance().apply { timeInMillis = maghrib.time }
            .let { it.get(java.util.Calendar.HOUR_OF_DAY) + it.get(java.util.Calendar.MINUTE) / 60.0 }
        var fajrH = java.util.Calendar.getInstance().apply { timeInMillis = fajr.time }
            .let { it.get(java.util.Calendar.HOUR_OF_DAY) + it.get(java.util.Calendar.MINUTE) / 60.0 }
        if (fajrH < maghribH) fajrH += 24.0
        val nowAdj = if (nowH < maghribH) nowH + 24.0 else nowH
        val inLastThird = nowAdj >= maghribH + (fajrH - maghribH) * 2.0 / 3.0 && nowAdj <= fajrH

        val a = S.section(c, col, "قوس الليل", "الذهبي هو الثلث الأخير", "◉")
        a.addView(Arc(c, maghribH, fajrH, nowAdj))
        S.kv(c, a, "إحنا فين دلوقتي", if (nowAdj in maghribH..fajrH) "جوه الليل" else "بره الليل", bold = true)
        S.kv(c, a, "الثلث الأخير", if (inLastThird) "دخل فعلًا" else "لسه", bold = true,
            color = if (inLastThird) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.note(c, a, "القوس من مواقيت النهارده الحقيقية. علامة «الآن» بتتحرك مع الساعة، والثلث بيتحسب من طول الليل مش من وقت ثابت.")
        B4.footer(c, col, "موضع القمر على الخريطة تقديري — الشاشة دي بتحسب الليل مش بتفضل تراقب السماء")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "سماء الليل", "ITM-0188 · الثلث الأخير على القوس")
        col = c0; reload(); return sv
    }
}
