package com.daftari.app.ui.misc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.tools.T
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Ui
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * رسم النص العربي على ورقة (ITM-1184).
 *
 * **ليه `StaticLayout` مش `Canvas.drawText`:** `drawText` بيرسم الحروف زي ما هي في الذاكرة،
 * فالحرف بيتصلش باللي بعده والاتجاه بيبوظ. `StaticLayout` هو اللي بيعمل التشكيل والترتيب
 * وكسر السطر، وده الفرق بين ورقة عربية تتقرا وورقة حروفها مقطّعة.
 */
object ArPrint {
    /** يرسم نصًا من سطر واحد أو أكتر، محاذيًا لليمين، ومن أعلى [baseline] لأسفل. */
    fun draw(c: Canvas, s: String, right: Float, baseline: Float, p: Paint, width: Float) {
        if (s.isEmpty()) return
        val w = width.toInt().coerceAtLeast(1)
        val sl = StaticLayout.Builder.obtain(s, 0, s.length, TextPaint(p), w)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(0f, 1.2f)
            .setIncludePad(false)
            .build()
        c.save()
        c.translate(right - width, baseline - p.textSize)
        sl.draw(c)
        c.restore()
    }
}

/**
 * «قائمة قبل اللقاء» (ITM-1260): المستخدم بيكتب بنوده بنفسه، والشاشة بتطبعها زي ما هي.
 *
 * **قاعدة ثابتة:** مفيش اقتراح جواب، ولا فتوى، ولا مادة بتتضاف من عندنا. اللي بيتطبع
 * هو نص المستخدم + سطر مرجع اختياري هو كاتبه بنفسه.
 */
object MeetingList {
    private const val KEY = "meeting_list"
    private const val KEY_TITLE = "meeting_title"
    private const val KEY_REF = "meeting_ref"

    fun title(ctx: Context): String = T.sp(ctx).getString(KEY_TITLE, "") ?: ""
    fun setTitle(ctx: Context, s: String) { T.sp(ctx).edit().putString(KEY_TITLE, s).apply() }
    fun ref(ctx: Context): String = T.sp(ctx).getString(KEY_REF, "") ?: ""
    fun setRef(ctx: Context, s: String) { T.sp(ctx).edit().putString(KEY_REF, s).apply() }

    fun store(ctx: Context) = T.Store(ctx, KEY)
    fun items(ctx: Context): List<String> = store(ctx).list().map { it.optString("text") }.filter { it.isNotBlank() }

    /** يبني ورقة A4 ويحفظها في الكاش ويرجّع الملف. العدد اللي بيتطبع هو عدد البنود الحقيقي. */
    fun buildPdf(ctx: Context, forShare: Boolean): File {
        val list = items(ctx)
        val t = title(ctx).ifBlank { "قائمة قبل اللقاء" }
        val doc = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(info)
        val c = page.canvas
        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E2A47.toInt() }
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B2430.toInt() }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6B7280.toInt() }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC9A227.toInt() }

        c.drawRect(0f, 0f, 595f, 64f, Paint().apply { color = 0xFF0E2A47.toInt(); style = Paint.Style.FILL })
        ArPrint.draw(c, "دفتري", 555f, 40f, Paint(gold).apply { textSize = 22f }, 200f)
        ArPrint.draw(c, t, 555f, 96f, Paint(navy).apply { textSize = 20f }, 495f)
        val today = LocalDate.now()
        ArPrint.draw(c, U.digits(today.toString()), 555f, 120f, Paint(muted).apply { textSize = 11f }, 495f)
        c.drawLine(40f, 132f, 555f, 132f, Paint().apply { color = 0xFFD8DEE6.toInt(); strokeWidth = 1f })

        var y = 160f
        if (list.isEmpty()) {
            ArPrint.draw(c, "مفيش بنود في القائمة.", 555f, y, Paint(muted).apply { textSize = 12f }, 495f)
        } else {
            list.forEachIndexed { i, s ->
                if (y > 770f) return@forEachIndexed
                ArPrint.draw(c, U.digits((i + 1).toString()) + ".", 555f, y, Paint(gold).apply { textSize = 12f }, 495f)
                ArPrint.draw(c, s, 535f, y, Paint(ink).apply { textSize = 12f }, 470f)
                y += 26f
            }
        }
        val r = ref(ctx)
        if (r.isNotBlank()) {
            y += 14f
            ArPrint.draw(c, "المرجع:", 555f, y, Paint(muted).apply { textSize = 11f }, 495f)
            y += 18f
            ArPrint.draw(c, r, 535f, y, Paint(muted).apply { textSize = 11f }, 470f)
        }
        ArPrint.draw(c, com.daftari.app.ArCount.count(list.size.toLong(), "بند", "بندين", "بنود", "بندًا"), 555f, 800f, Paint(muted).apply { textSize = 10f }, 495f)
        doc.finishPage(page)
        val dir = File(ctx.cacheDir, "shares").apply { mkdirs() }
        val f = File(dir, if (forShare) "meeting.pdf" else "meeting-print.pdf")
        FileOutputStream(f).use { doc.writeTo(it) }
        doc.close()
        return f
    }

    /** يفتح حوار الطباعة في النظام. بيرجّع false لو الجهاز مفيهوش خدمة طباعة. */
    fun print(ctx: Context, file: File, jobName: String): Boolean {
        return try {
            val pm = ctx.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
            val attrs = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
            pm.print(jobName, Adapter(file, jobName), attrs)
            true
        } catch (e: Throwable) {
            CrashGuard.log(e)
            false
        }
    }

    private class Adapter(private val file: File, private val name: String) : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?) {
            if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
            val info = PrintDocumentInfo.Builder(name)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build()
            cb.onLayoutFinished(info, true)
        }

        override fun onWrite(pages: Array<out PageRange>?, dest: ParcelFileDescriptor?, cancel: CancellationSignal?, cb: WriteResultCallback) {
            try {
                if (cancel?.isCanceled == true) { cb.onWriteCancelled(); return }
                FileInputStream(file).use { input ->
                    FileOutputStream(dest!!.fileDescriptor).use { out -> input.copyTo(out) }
                }
                cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Throwable) {
                CrashGuard.log(e)
                cb.onWriteFailed("تعذّر تجهيز الورقة للطباعة")
            }
        }
    }
}
