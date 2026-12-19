package com.daftari.app

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.daftari.app.data.DayEntry
import java.io.OutputStream

object PdfExporter {
    /**
     * ١٥ ديسمبر ٢٠٢٦ — **`Canvas.drawText` مش بيرسم عربي صح.** بيرسم الحروف زي ما هي
     * في الذاكرة: الحرف ما بيتصلش باللي بعده والاتجاه بيبوظ. الورقة كانت بتطلع حروف
     * مقطّعة. `StaticLayout` هو اللي بيعمل التشكيل والترتيب وكسر السطر.
     * الدالة دي بتحط النص محاذي لليمين [right] وبيبدأ من [baseline] لتحت.
     */
    private fun write(c: Canvas, s: String, right: Float, baseline: Float, p: Paint, width: Float) {
        if (s.isEmpty()) return
        val sl = android.text.StaticLayout.Builder.obtain(
            s, 0, s.length, android.text.TextPaint(p), width.toInt().coerceAtLeast(1))
            .setAlignment(android.text.Layout.Alignment.ALIGN_OPPOSITE)
            .setIncludePad(false)
            .build()
        c.save(); c.translate(right - width, baseline - p.textSize); sl.draw(c); c.restore()
    }

    private const val NAVY = AppColors.c_0e2a47
    private const val GOLD = AppColors.c_c9a227
    private const val INK = AppColors.c_1b2430
    private const val MUTED = AppColors.c_6b7280

    fun exportDay(ctx: Context, out: OutputStream, day: DayEntry, dateLabel: String, weekday: String,
                  tasks: List<Pair<String, Boolean>>, prayers: List<Pair<String, Pair<String, Boolean>>>,
                  hours: List<Triple<String, String, Boolean>>, phrase: String) {
        val doc = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(842, 595, 1).create()
        val page = doc.startPage(info)
        val c: Canvas = page.canvas
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; textSize = 26f; textAlign = Paint.Align.RIGHT }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; textSize = 14f; textAlign = Paint.Align.RIGHT }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 12f; textAlign = Paint.Align.RIGHT }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = 11f; textAlign = Paint.Align.RIGHT }
        val fill = Paint().apply { color = NAVY; style = Paint.Style.FILL }
        c.drawRect(0f, 0f, 842f, 70f, fill)
        write(c, "دفتري", 800f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; textSize = 28f }, 760f)
        write(c, weekday, 640f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f }, 600f)
        var y = 100f
        write(c, dateLabel, 800f, y, gold, 760f); y += 26f
        write(c, "النيّة: " + day.intention, 800f, y, title, 760f); y += 30f
        write(c, "«" + phrase + "»", 800f, y, small, 760f); y += 28f
        write(c, "المهام الثابتة:", 800f, y, gold, 760f); y += 20f
        tasks.forEach { (tt, done) -> write(c, (if (done) "☑ " else "☐ ") + tt, 790f, y, body, 750f); y += 17f }
        y += 8f
        write(c, "الصلوات:", 800f, y, gold, 760f); y += 20f
        prayers.forEach { (pp, st) -> write(c, (if (st.second) "☑ " else "☐ ") + pp + " " + st.first, 790f, y, body, 750f); y += 17f }
        // left column: hours + accounting
        var y2 = 100f
        write(c, "جدول الساعات:", 420f, y2, gold, 380f); y2 += 20f
        hours.filter { it.second.isNotBlank() }.forEach { (h, t, done) ->
            write(c, (if (done) "☑ " else "☐ ") + h + ": " + t, 420f, y2, body, 380f); y2 += 17f
        }
        y2 += 8f
        write(c, "محاسبة النفس:", 420f, y2, gold, 380f); y2 += 20f
        val qs = listOf("أنجزت: " + day.q1, "قصّرت: " + day.q2, "كان يجب: " + day.q3, "الدرس: " + day.q4, "أشكر الله على: " + day.q5, "خطة الغد: " + day.q6)
        qs.forEach { q -> if (q.length > 8) { write(c, if (q.length > 60) com.daftari.app.U.clipAtWord(q, 60) else q, 420f, y2, body, 380f); y2 += 17f } }
        y2 += 6f
        write(c, "التقييم: " + "★".repeat(day.stars) + "    الإنجاز: " + day.progress + "٪", 420f, y2, title, 380f)
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}
