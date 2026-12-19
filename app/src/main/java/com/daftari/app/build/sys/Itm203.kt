package com.daftari.app.build.sys

import android.content.Context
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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * ITM-0203 — مركز الطباعة والتصدير.
 *
 * اللي كان: تصدير JSON واحد من شاشة الإدارة. اللي هنا: تصدير بصيغ مفتوحة
 * (JSON · CSV · Markdown) + **PDF حقيقي** بيتولد على الجهاز (PdfDocument)،
 * وطباعة نظام أندرويد عبر PrintManager.
 *
 * مفيش سيرفر ومفيش مكتبة خارجية: الملف بيتكتب في مجلد التطبيق، والطباعة بتروح
 * لطابعة النظام أو «حفظ كـPDF».
 */
object SysBExport {

    fun dir(c: Context): File = SB.sub(c, "export")

    /** بيانات الباب اللي بتتصدّر — من المخازن نفسها. */
    fun data(c: Context): JSONObject {
        val o = JSONObject()
        o.put("format", "daftari-export/1")
        o.put("at", System.currentTimeMillis())
        o.put("program", S.store(c, SysBProgram.STORE).list().size)
        o.put("materials", S.store(c, SysBStatus.STORE).list().size)
        o.put("cards", S.store(c, SysBSm2.STORE).list().size)
        o.put("licences", SysBAudio.list(c).size)
        val arr = JSONArray()
        for (card in SysBSm2.all(c)) {
            val r = JSONObject()
            r.put("front", card.front)
            r.put("back", card.back)
            r.put("interval", card.interval)
            r.put("ease", card.ease)
            arr.put(r)
        }
        o.put("cardsData", arr)
        return o
    }

    fun json(c: Context): File {
        val f = File(dir(c), "daftari-" + System.currentTimeMillis() + ".json")
        try { f.writeText(data(c).toString(2)) } catch (e: Throwable) { }
        return f
    }

    fun csv(c: Context): File {
        val sb = StringBuilder()
        sb.append("front,back,interval,ease\n")
        for (card in SysBSm2.all(c)) {
            sb.append(esc(card.front)).append(',').append(esc(card.back)).append(',')
                .append(card.interval).append(',').append(card.ease).append('\n')
        }
        val f = File(dir(c), "daftari-" + System.currentTimeMillis() + ".csv")
        try { f.writeText(sb.toString()) } catch (e: Throwable) { }
        return f
    }

    private fun esc(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

    fun markdown(c: Context): File {
        val sb = StringBuilder()
        sb.append("# تصدير دفتري\n\n")
        sb.append("- التاريخ: ").append(SB.stamp(System.currentTimeMillis())).append('\n')
        sb.append("- بطاقات: ").append(SysBSm2.all(c).size).append('\n')
        sb.append("- مواد: ").append(S.store(c, SysBStatus.STORE).list().size).append('\n')
        sb.append("- بنود البرنامج: ").append(S.store(c, SysBProgram.STORE).list().size).append("\n\n")
        sb.append("## البطاقات\n\n")
        for (card in SysBSm2.all(c)) {
            sb.append("### ").append(card.front).append("\n\n")
            sb.append(card.back).append("\n\n")
            sb.append("- الفاصل: ").append(card.interval).append(" يوم · EF: ").append(card.ease).append("\n\n")
        }
        val f = File(dir(c), "daftari-" + System.currentTimeMillis() + ".md")
        try { f.writeText(sb.toString()) } catch (e: Throwable) { }
        return f
    }

    /** PDF بصفحات A4 (٥٩٥×٨٤٢ نقطة). */
    fun pdf(c: Context, title: String, lines: List<String>): File {
        val doc = PdfDocument()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = 13f
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var canvas = page.canvas
        var y = 46f
        p.textSize = 17f
        canvas.drawText(title, 40f, y, p)
        y += 28f
        p.textSize = 13f
        for (line in lines) {
            if (y > 800f) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
                canvas = page.canvas
                y = 46f
            }
            canvas.drawText(line, 40f, y, p)
            y += 22f
        }
        doc.finishPage(page)
        val f = File(dir(c), "daftari-" + System.currentTimeMillis() + ".pdf")
        try { FileOutputStream(f).use { doc.writeTo(it) } } catch (e: Throwable) { }
        try { doc.close() } catch (e: Throwable) { }
        return f
    }

    fun print(c: Context, f: File, name: String) {
        val pm = c.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val bytes = try { f.readBytes() } catch (e: Throwable) { ByteArray(0) }
        pm.print(name, SysBPdfAdapter(bytes, name), null)
    }
}

/** محوّل طباعة بيكتب نفس بايتات الـPDF اللي اتولدت على الجهاز. */
class SysBPdfAdapter(private val bytes: ByteArray, private val name: String) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: PrintDocumentAdapter.LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal != null && cancellationSignal.isCanceled) {
            callback?.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: PrintDocumentAdapter.WriteResultCallback?
    ) {
        try {
            if (destination != null) FileOutputStream(destination.fileDescriptor).use { it.write(bytes) }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Throwable) {
            callback?.onWriteFailed(if (e.message == null) "فشل الكتابة" else e.message)
        }
    }
}

class Itm203 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val d = S.section(c, col, "التصدير", "صيغ مفتوحة على الجهاز", "▤")
        SB.action(c, d, "صدّر JSON", true) { note = saved(c, SysBExport.json(c)); reload() }
        SB.action(c, d, "صدّر CSV", false) { note = saved(c, SysBExport.csv(c)); reload() }
        SB.action(c, d, "صدّر Markdown", false) { note = saved(c, SysBExport.markdown(c)); reload() }
        S.note(c, d, "الملفات بتتكتب في مجلد التطبيق (sysb/export). مفيش رفع لأي مكان.")

        val p = S.section(c, col, "الطباعة", "PDF يتولد على الجهاز ثم يروح لطابعة النظام", "⎙")
        SB.action(c, p, "ولّد PDF واطبع", true) {
            val lines = ArrayList<String>()
            lines.add("تصدير دفتري — " + SB.stamp(System.currentTimeMillis()))
            lines.add("")
            for (card in SysBSm2.all(c)) {
                lines.add(card.front)
                lines.add("  " + card.back)
                lines.add("  الفاصل: " + card.interval + " يوم · EF: " + card.ease)
                lines.add("")
            }
            if (lines.size <= 2) lines.add("مفيش بطاقات للتصدير.")
            val f = SysBExport.pdf(c, "دفتري", lines)
            try {
                SysBExport.print(c, f, "دفتري")
                note = "PDF: " + SB.size(c, f.length()) + " — اتفتحت شاشة الطباعة"
            } catch (e: Throwable) {
                note = SysBErrors.line(e)
            }
            reload()
        }
        S.note(c, p, "لو الجهاز مفيش عليه طابعة، أندرويد بيحوّل الأمر لـ«حفظ كـPDF». الـPDF نفسه بيتولد على الجهاز من Canvas — مفيش خدمة تحويل.")

        val l = S.section(c, col, "الملفات المصدّرة", "آخر 10", "▦")
        val files = try { SysBExport.dir(c).listFiles()?.sortedByDescending { it.name }?.take(10) ?: emptyList() } catch (e: Throwable) { emptyList() }
        if (files.isEmpty()) S.empty(c, l, "مفيش ملفات مصدّرة.")
        files.forEach { f -> SB.kv(c, l, f.name, SB.size(c, f.length())) }

        val r = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, r, "التصدير ده بيغطي بيانات الباب (البطاقات · المواد · بنود البرنامج · التراخيص). «تصدير كل شيء» بمخطط حقول هو بند تاني (ITM-0524) — مش ده.")
        B4.footer(c, col, "JSON · CSV · Markdown · PDF + طباعة النظام")
    }

    private fun saved(c: Context, f: File): String = "اتحفظ: " + f.name + " · " + SB.size(c, f.length())

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الطباعة والتصدير", "JSON · CSV · Markdown · PDF · طباعة")
        col = c0; reload(); return sv
    }
}
