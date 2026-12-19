package com.daftari.app.build.blk6

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.daftari.app.R
import com.daftari.app.ui.design.AppColors
import java.io.OutputStream

/**
 * تصدير وثيقة PDF (MONEY-24).
 *
 * **ليه ملف خاص ومش `PdfExporter`:** `PdfExporter` المشترك فيه دالة واحدة `exportDay` لدفتر اليوم
 * بكل حقوله، ومفيش فيه تصدير مستند عام. بدل ما أعدّل ملف بيستخدمه غيري في نفس الوقت، المصدّر ده
 * مستقل ومكتفي بذاته، وبيستخدم نفس ألوان الهوية.
 *
 * الرسم بـ`StaticLayout` مش `drawText`: النص عربي وفيه لاتيني (أسماء، أرقام)، و`drawText` بيرسم
 * سطر واحد بلا لفّ ولا ترتيب ثنائي الاتجاه. `StaticLayout` بيعمل الاتنين، وبيتظبط على RTL صريح
 * عشان السطر يبدأ من اليمين مهما كان أول حرف.
 */
object DocPdf {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40

    private const val NAVY = AppColors.c_0e2a47
    private const val GOLD = AppColors.c_c9a227
    private const val INK = AppColors.c_1b2430
    private const val MUTED = AppColors.c_6b7280

    private fun font(ctx: Context, id: Int, fallback: Typeface): Typeface =
        try { ctx.resources.getFont(id) } catch (e: Throwable) { fallback }

    private fun paint(ctx: Context, size: Float, color: Int, bold: Boolean): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) font(ctx, R.font.cairo_bold, Typeface.DEFAULT_BOLD)
            else font(ctx, R.font.amiri, Typeface.DEFAULT)
        }

    private fun layout(text: String, p: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.25f)
            .build()

    /**
     * بيكتب الوثيقة في [out] وبيرجع عدد الصفحات.
     * [lines] أزواج (لافتة، قيمة)، و[clauses] بنود ثابتة مرقّمة، و[signatures] سطر التوقيعات.
     */
    fun export(
        ctx: Context,
        out: OutputStream,
        title: String,
        lines: List<Pair<String, String>>,
        clauses: List<String>,
        signatures: String,
        footer: String
    ): Int {
        val doc = PdfDocument()
        val contentW = PAGE_W - 2 * MARGIN
        val titlePaint = paint(ctx, 20f, NAVY, bold = true)
        val labelPaint = paint(ctx, 10.5f, MUTED, bold = true)
        val valuePaint = paint(ctx, 13f, INK, bold = false)
        val clausePaint = paint(ctx, 12.5f, INK, bold = false)
        val footerPaint = paint(ctx, 9f, MUTED, bold = false)
        val rule = Paint().apply { color = GOLD; strokeWidth = 2f }
        val head = Paint().apply { color = NAVY; style = Paint.Style.FILL }

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun footerHeight() = 34f
        fun bottomLimit() = PAGE_H - MARGIN - footerHeight()

        fun drawFooter(c: Canvas) {
            val f = layout(footer, footerPaint, contentW)
            c.save()
            c.translate(MARGIN.toFloat(), (PAGE_H - MARGIN - f.height).toFloat())
            f.draw(c)
            c.restore()
        }

        fun openPage() {
            page?.let { p ->
                canvas?.let { drawFooter(it) }
                doc.finishPage(p)
            }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            val c = page!!.canvas
            canvas = c
            c.drawRect(0f, 0f, PAGE_W.toFloat(), 64f, head)
            val t = layout(title, titlePaint, contentW)
            c.save()
            c.translate(MARGIN.toFloat(), 18f)
            t.draw(c)
            c.restore()
            c.drawRect(0f, 64f, PAGE_W.toFloat(), 66f, rule)
            y = 92f
        }

        openPage()

        fun need(h: Float) {
            if (y + h > bottomLimit()) openPage()
        }

        // بيانات الورقة: لافتة صغيرة فوق القيمة، والاتنين من اليمين.
        lines.forEach { (label, value) ->
            val l = layout(label, labelPaint, contentW)
            val v = layout(value, valuePaint, contentW)
            need(l.height + v.height + 14f)
            canvas!!.save()
            canvas!!.translate(MARGIN.toFloat(), y)
            l.draw(canvas!!)
            canvas!!.restore()
            y += l.height + 2f
            canvas!!.save()
            canvas!!.translate(MARGIN.toFloat(), y)
            v.draw(canvas!!)
            canvas!!.restore()
            y += v.height + 12f
        }

        if (clauses.isNotEmpty()) {
            need(30f)
            val h = layout("البنود", labelPaint, contentW)
            canvas!!.save()
            canvas!!.translate(MARGIN.toFloat(), y + 6f)
            h.draw(canvas!!)
            canvas!!.restore()
            y += h.height + 14f
            clauses.forEachIndexed { index, clause ->
                val c = layout(B6.num(ctx, index + 1) + ". " + clause, clausePaint, contentW)
                need(c.height + 8f)
                canvas!!.save()
                canvas!!.translate(MARGIN.toFloat(), y)
                c.draw(canvas!!)
                canvas!!.restore()
                y += c.height + 8f
            }
        }

        if (signatures.isNotBlank()) {
            val s = layout(signatures, valuePaint, contentW)
            need(s.height + 30f)
            y += 18f
            canvas!!.save()
            canvas!!.translate(MARGIN.toFloat(), y)
            s.draw(canvas!!)
            canvas!!.restore()
            y += s.height
        }

        canvas?.let { drawFooter(it) }
        page?.let { doc.finishPage(it) }
        doc.writeTo(out)
        doc.close()
        return pageNo
    }

    /** لون الحدود في المعاينة على الشاشة، مستخدم في الشاشة كمان عشان الورقة تبان ورقة. */
    fun paperColor(): Int = Color.WHITE
}
