package com.daftari.app.build.sys

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate

/**
 * ITM-0209 — حديقة هندسية بحتة تنمو بالاستمرار، بلا كائن حي ولا نقاط ولا مقارنة.
 *
 * الرسم زخرفة هندسية (بتلات ومضلعات) مش نبات حقيقي ولا كائن. النمو من عدد أيام
 * الاستمرار، والذبول من الانقطاع — والرجوع بيرجّعها. مفيش نقاط ولا ترتيب ولا مقارنة.
 */
class Itm0209 : Fragment() {
    private lateinit var col: LinearLayout

    private class Garden(c: android.content.Context, private val days: Int, private val wilt: Int) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(w, B4.dp(context, 200)) }
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f; val cy = height / 2f
            val rMax = (minOf(width, height) * 0.44f)
            val grow = (days / 30.0).coerceIn(0.0, 1.0)
            val fade = (1.0 - (wilt / 14.0).coerceIn(0.0, 0.7))
            val petals = (3 + days).coerceAtMost(16)
            // الأرض: قوس ثابت
            p.style = Paint.Style.STROKE; p.strokeWidth = B4.dp(context, 1).toFloat()
            p.color = B4.line(context)
            canvas.drawCircle(cx, cy, rMax, p)
            // البتلات: مضلعات هندسية بتزيد مع الأيام
            for (i in 0 until petals) {
                val ang = Math.toRadians(360.0 / petals * i)
                val r = rMax * (0.35 + 0.6 * grow)
                val x = cx + (Math.cos(ang) * r).toFloat()
                val y = cy + (Math.sin(ang) * r).toFloat()
                val rad = B4.dp(context, 3).toFloat() + B4.dp(context, 9).toFloat() * grow.toFloat()
                p.style = Paint.Style.STROKE
                p.strokeWidth = B4.dp(context, 1).toFloat()
                p.color = withAlpha(B4.gold(context), fade)
                val path = Path()
                path.moveTo(x, y - rad)
                path.lineTo(x + rad, y)
                path.lineTo(x, y + rad)
                path.lineTo(x - rad, y)
                path.close()
                canvas.drawPath(path, p)
                p.style = Paint.Style.FILL
                p.color = withAlpha(B4.soft(context, B4.Pal.NEW), fade)
                canvas.drawPath(path, p)
            }
            // المركز
            p.style = Paint.Style.FILL
            p.color = withAlpha(B4.blue(context, B4.Pal.NEW), fade)
            canvas.drawCircle(cx, cy, B4.dp(context, 6).toFloat() + B4.dp(context, 10).toFloat() * grow.toFloat(), p)
        }
        private fun withAlpha(color: Int, f: Double): Int =
            android.graphics.Color.argb((255 * f).toInt().coerceIn(0, 255),
                android.graphics.Color.red(color), android.graphics.Color.green(color), android.graphics.Color.blue(color))
    }

    private fun dates(c: android.content.Context): Set<String> {
        val out = HashSet<String>()
        S.store(c, "s209_days").list().forEach { val d = it.optString("date"); if (d.isNotBlank()) out.add(d) }
        S.store(c, "s180_log").list().forEach { val d = it.optString("date"); if (d.isNotBlank()) out.add(d) }
        return out
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val set = dates(c)
        val today = LocalDate.now()
        var streak = 0
        var d = today
        while (set.contains(d.toString())) { streak++; d = d.minusDays(1) }
        var wilt = 0
        var w = if (set.contains(today.toString())) today.minusDays(1) else today
        while (!set.contains(w.toString()) && wilt < 30) { wilt++; w = w.minusDays(1) }

        val s = S.section(c, col, "الحديقة", "بتنمو بالاستمرار — مش بالسباق", "❀")
        s.addView(Garden(c, streak, wilt))
        S.kv(c, s, "أيام متصلة", SA.d(c, streak.toString()) + " يوم", bold = true, color = B4.gold(c))
        S.kv(c, s, "أيام انقطاع", SA.d(c, wilt.toString()) + " يوم", bold = true,
            color = if (wilt >= 7) B4.muted(c, B4.Pal.NEW) else B4.ok(c))
        S.kv(c, s, "حالة الحديقة", if (wilt == 0) "مرتوية" else if (wilt < 7) "بتذبل برفق" else "نائمة — ترجع بالرجوع",
            bold = true, color = if (wilt == 0) B4.ok(c) else B4.gold(c))

        val a = S.section(c, col, "اسقي النهارده", "كل عبادة بتسقي", "＋")
        listOf("صلاة", "ذكر", "قراءة", "صيام", "صدقة").forEach { deed ->
            a.addView(B4.button(c, deed, filled = false) {
                val o = JSONObject(); o.put("date", S.today().toString()); o.put("deed", deed)
                S.store(c, "s209_days").add(o); reload()
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } })
        }
        S.note(c, a, "الحديقة بتقرا أيامك المسجّلة (من هنا ومن سجل القراءة). مفيش نقاط ولا ترتيب ولا مقارنة مع حد.")
        S.note(c, a, "لو انقطعت، الحديقة بتذبل برفق وبترجع بالرجوع — مفيش رسالة تأنيب ولا خسارة.")
        B4.footer(c, col, "زخرفة هندسية بحتة — مفيش كائن حي ولا صورة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحديقة", "ITM-0209 · تنمو بالاستمرار")
        col = c0; reload(); return sv
    }
}
