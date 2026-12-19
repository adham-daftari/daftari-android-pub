package com.daftari.app.library

import com.daftari.app.mushaf.core.Json
import com.daftari.app.mushaf.core.JsonParser
import java.io.File

/**
 * أداة تغليف: تحوّل ملفات الكتب إلى أسطر JSON فيها النص المطبَّع **بنفس كود التطبيق**
 * ([SearchText])، عشان بناء الفهرس على الكمبيوتر يستخدم نفس التطبيع اللي هيشحن في التطبيق
 * بالحرف — مش تطبيع موازي بلغة تانية ممكن يختلف في حرف واحد.
 *
 * التشغيل: `gradle -q runIndexExport` أو مباشرة من classpath الاختبارات.
 * الاستخدام: IndexExportMain <مجلد الكتب> <ملف الخرج>
 */
object IndexExportMain {

    @JvmStatic
    fun main(args: Array<String>) {
        val src = File(args[0])
        val out = File(args[1])
        var records = 0
        val bookIds = HashSet<String>()
        out.bufferedWriter(Charsets.UTF_8).use { w ->
            for (f in src.listFiles { x -> x.name.endsWith(".jsonl") }!!.sortedBy { it.name }) {
                val id = f.name.substringBefore('.')
                var title = id
                var author = ""
                var first = true
                var inBook = 0
                for (line in f.readLines()) {
                    if (line.isBlank()) continue
                    val o = JsonParser.parse(line).asObj(id)
                    if (first) {
                        first = false
                        title = (o["book"] as? Json.Str)?.value ?: id
                        author = (o["author"] as? Json.Str)?.value ?: ""
                        continue
                    }
                    val body = (o["text"] as? Json.Str)?.value ?: ""
                    if (body.isBlank()) continue
                    inBook++
                    val rec = ExportRecord(
                        bookId = id, bookTitle = title, author = author,
                        volume = str(o["volume"]), page = str(o["page"]),
                        pageLabel = str(o["page_label"]), hadith = str(o["hadith_number"]) ?: str(o["printed_number"]),
                        chapter = LibraryJson.cleanChapter(str(o["chapter"]) ?: ""),
                        recordNo = inBook, body = body, bodyNorm = SearchText.norm(body)
                    )
                    w.write(rec.toJson())
                    w.write("\n")
                    records++
                }
                if (inBook > 0) bookIds.add(id)
            }
        }
        println("EXPORTED books=${bookIds.size} records=$records -> ${out.path} (${out.length()} bytes)")
    }

    private fun str(v: Json?): String? = when (v) {
        null, Json.Null -> null
        is Json.Str -> v.value.trim().ifEmpty { null }
        is Json.Num -> v.value.toLong().toString()
        else -> null
    }

    private data class ExportRecord(
        val bookId: String, val bookTitle: String, val author: String,
        val volume: String?, val page: String?, val pageLabel: String?, val hadith: String?,
        val chapter: String, val recordNo: Int, val body: String, val bodyNorm: String
    ) {
        fun toJson(): String {
            val sb = StringBuilder(body.length + 200)
            sb.append('{')
            fun f(k: String, v: String?, numeric: Boolean = false) {
                sb.append('"').append(k).append("\":")
                if (v == null) sb.append("null") else if (numeric) sb.append(v) else {
                    sb.append('"')
                    for (c in v) when (c) {
                        '"' -> sb.append("\\\"")
                        '\\' -> sb.append("\\\\")
                        '\n' -> sb.append("\\n")
                        '\r' -> sb.append("\\r")
                        '\t' -> sb.append("\\t")
                        else -> if (c < ' ') sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
                    }
                    sb.append('"')
                }
                sb.append(',')
            }
            f("book_id", bookId); f("book_title", bookTitle); f("author", author)
            f("volume", volume); f("page", page); f("page_label", pageLabel); f("hadith", hadith)
            f("chapter", chapter); f("record_no", recordNo.toString(), numeric = true)
            f("body", body); f("body_norm", bodyNorm)
            sb.setLength(sb.length - 1)
            sb.append('}')
            return sb.toString()
        }
    }
}
