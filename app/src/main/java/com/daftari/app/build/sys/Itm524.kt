package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ITM-0524 — تصدير كل شيء بصيغ مفتوحة موثّقة (JSON · CSV · Markdown · iCal)
 * مع ملف مخطط (Schema) يشرح كل حقل.
 *
 * اللي كان: تصدير JSON بس. اللي هنا: أربع صيغ + **مخطط حقول** مكتوب في الكود
 * ومطبوع في الشاشة، فأي مطوّر يقدر يقرا البيانات من غير ما يسأل.
 */
object SysBOpenExport {

    /** (المجموعة، الحقل، النوع، المعنى) */
    val schema: List<List<String>> = listOf(
        listOf("program", "title", "نص", "عنوان البند في البرنامج اليومي"),
        listOf("program", "at", "HH:mm", "ساعة البند (24 ساعة)"),
        listOf("program", "d", "yyyy-MM-dd", "تاريخ البند"),
        listOf("program", "done", "بوليان", "اتعمل ولا لأ"),
        listOf("cards", "front", "نص", "وجه البطاقة (السؤال)"),
        listOf("cards", "back", "نص", "ظهر البطاقة (الجواب)"),
        listOf("cards", "interval", "صحيح", "الفاصل بالأيام (SM-2)"),
        listOf("cards", "ease", "عشري", "معامل السهولة (SM-2، ≥ 1.3)"),
        listOf("cards", "due", "مللي ثانية", "موعد الاستحقاق (epoch)"),
        listOf("materials", "name", "نص", "اسم المادة"),
        listOf("materials", "state", "نص", "مسودة · قيد المراجعة · معتمدة"),
        listOf("materials", "reviewer", "نص", "اسم المراجع"),
        listOf("rights", "person", "نص", "اسم صاحب الحق"),
        listOf("rights", "type", "نص", "حق · أمانة · دين · وديعة"),
        listOf("rights", "docs", "نص", "مكان الوثائق"),
        listOf("licences", "file", "نص", "اسم الملف الصوتي"),
        listOf("licences", "licence", "نص", "نوع الترخيص")
    )

    fun json(c: Context): JSONObject {
        val o = JSONObject()
        o.put("format", "daftari-open-export/1")
        o.put("at", System.currentTimeMillis())
        val program = JSONArray()
        for (p in S.store(c, SysBProgram.STORE).list()) {
            val r = JSONObject()
            r.put("title", p.optString("title", ""))
            r.put("at", p.optString("at", ""))
            r.put("d", p.optString("d", ""))
            r.put("done", p.optBoolean("done", false))
            program.put(r)
        }
        o.put("program", program)
        val cards = JSONArray()
        for (b in SysBSm2.all(c)) {
            val r = JSONObject()
            r.put("front", b.front)
            r.put("back", b.back)
            r.put("interval", b.interval)
            r.put("ease", b.ease)
            r.put("due", b.due)
            cards.put(r)
        }
        o.put("cards", cards)
        val materials = JSONArray()
        for (m in S.store(c, SysBStatus.STORE).list()) {
            val r = JSONObject()
            r.put("name", m.optString("name", ""))
            r.put("state", m.optString("state", ""))
            r.put("reviewer", m.optString("reviewer", ""))
            materials.put(r)
        }
        o.put("materials", materials)
        val rights = JSONArray()
        for (rr in SysBRights.load(c)) {
            val r = JSONObject()
            r.put("person", rr.optString("person", ""))
            r.put("type", rr.optString("type", ""))
            r.put("docs", rr.optString("docs", ""))
            rights.put(r)
        }
        o.put("rights", rights)
        val lic = JSONArray()
        for (l in SysBAudio.list(c)) {
            val r = JSONObject()
            r.put("file", l.optString("file", ""))
            r.put("licence", l.optString("licence", ""))
            lic.put(r)
        }
        o.put("licences", lic)
        val sch = JSONArray()
        for (row in schema) {
            val r = JSONObject()
            r.put("group", row[0])
            r.put("field", row[1])
            r.put("type", row[2])
            r.put("meaning", row[3])
            sch.put(r)
        }
        o.put("schema", sch)
        return o
    }

    private fun q(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

    fun csv(c: Context): String {
        val sb = StringBuilder()
        sb.append("group,field,value\n")
        for (p in S.store(c, SysBProgram.STORE).list()) {
            sb.append("program,title,").append(q(p.optString("title", ""))).append('\n')
            sb.append("program,at,").append(q(p.optString("at", ""))).append('\n')
        }
        for (b in SysBSm2.all(c)) {
            sb.append("cards,front,").append(q(b.front)).append('\n')
            sb.append("cards,interval,").append(b.interval).append('\n')
        }
        for (m in S.store(c, SysBStatus.STORE).list()) {
            sb.append("materials,name,").append(q(m.optString("name", ""))).append('\n')
            sb.append("materials,state,").append(q(m.optString("state", ""))).append('\n')
        }
        return sb.toString()
    }

    fun markdown(c: Context): String {
        val sb = StringBuilder()
        sb.append("# تصدير دفتري (صيغ مفتوحة)\n\n")
        sb.append("التاريخ: ").append(SB.stamp(System.currentTimeMillis())).append("\n\n")
        sb.append("## المخطط\n\n| المجموعة | الحقل | النوع | المعنى |\n|---|---|---|---|\n")
        for (row in schema) sb.append("| ").append(row[0]).append(" | ").append(row[1]).append(" | ").append(row[2]).append(" | ").append(row[3]).append(" |\n")
        sb.append("\n## البطاقات\n\n")
        for (b in SysBSm2.all(c)) sb.append("- ").append(b.front).append(" → ").append(b.back).append("\n")
        return sb.toString()
    }

    /** iCal للبنود اليومية — صيغة RFC 5545 المبسطة. */
    fun ical(c: Context): String {
        val fmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Daftari//AR//EN\r\n")
        for (p in S.store(c, SysBProgram.STORE).list()) {
            val d = p.optString("d", "")
            val at = p.optString("at", "09:00")
            val stamp = d.replace("-", "") + "T" + at.replace(":", "") + "00"
            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:").append(p.optString("id", stamp)).append("@daftari\r\n")
            sb.append("DTSTAMP:").append(fmt.format(Date())).append("\r\n")
            sb.append("DTSTART:").append(stamp).append("\r\n")
            sb.append("SUMMARY:").append(p.optString("title", "")).append("\r\n")
            sb.append("END:VEVENT\r\n")
        }
        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    fun write(c: Context, name: String, text: String): File {
        val f = File(SB.sub(c, "open"), name)
        try { f.writeText(text) } catch (e: Throwable) { }
        return f
    }
}

class Itm524 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val stamp = System.currentTimeMillis()
        val s = S.section(c, col, "التصدير", "أربع صيغ مفتوحة", "▤")
        SB.action(c, s, "JSON (مع المخطط)", true) {
            val f = SysBOpenExport.write(c, "daftari-$stamp.json", SysBOpenExport.json(c).toString(2))
            note = "JSON: " + f.name + " · " + SB.size(c, f.length()); reload()
        }
        SB.action(c, s, "CSV", false) {
            val f = SysBOpenExport.write(c, "daftari-$stamp.csv", SysBOpenExport.csv(c))
            note = "CSV: " + f.name + " · " + SB.size(c, f.length()); reload()
        }
        SB.action(c, s, "Markdown", false) {
            val f = SysBOpenExport.write(c, "daftari-$stamp.md", SysBOpenExport.markdown(c))
            note = "Markdown: " + f.name + " · " + SB.size(c, f.length()); reload()
        }
        SB.action(c, s, "iCal (بنود اليوم)", false) {
            val f = SysBOpenExport.write(c, "daftari-$stamp.ics", SysBOpenExport.ical(c))
            note = "iCal: " + f.name + " · " + SB.size(c, f.length()); reload()
        }

        val sch = S.section(c, col, "مخطط الحقول", "كل حقل ونوعه ومعناه", "⌘")
        B4.tableHead(c, sch, listOf("الحقل", "النوع", "المعنى"))
        SysBOpenExport.schema.forEach { row ->
            B4.tableRow(c, sch, listOf(row[0] + "." + row[1], row[2], row[3]))
        }
        S.note(c, sch, "المخطط ده جوّه ملف JSON كمان (حقل schema)، فأي مطوّر بيقرا البيانات بيعرف الحقول من الملف نفسه.")

        val l = S.section(c, col, "الملفات", "في sysb/open", "▦")
        val files = try { SB.sub(c, "open").listFiles()?.sortedByDescending { it.name }?.take(8) ?: emptyList() } catch (e: Throwable) { emptyList() }
        if (files.isEmpty()) S.empty(c, l, "مفيش ملفات لسه.")
        files.forEach { f -> SB.kv(c, l, f.name, SB.size(c, f.length())) }

        val r = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, r, "السجل المشفّر (حقوق الناس) بيتصدّر **نصًا مقروءًا** هنا — وده تنازل مقصود: التصدير غرضه القراءة. لو عايزه مشفّر، خده من ملف السجل نفسه (register.enc) — بس ساعتها ما يتقراش على جهاز تاني.")
        B4.footer(c, col, "JSON · CSV · Markdown · iCal + مخطط")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تصدير كل شيء", "صيغ مفتوحة + مخطط حقول")
        col = c0; reload(); return sv
    }
}
