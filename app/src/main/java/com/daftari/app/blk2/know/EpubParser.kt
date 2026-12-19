package com.daftari.app.blk2.know

import org.w3c.dom.Element
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * محلل EPUB حقيقي: zip → META-INF/container.xml → OPF (manifest + spine) → فصول XHTML.
 *
 * بيستخدم `java.util.zip` و`javax.xml.parsers` بس — الاتنين موجودين في أندرويد من غير أي مكتبة،
 * وفي نفس الوقت بيشتغل على الـJVM فالاختبار بيه حقيقي مش تقديري.
 *
 * اللي بيطلع: عنوان الكتاب، وكل فصل بعنوانه ونصه.
 * **اللي مش بيطلع:** تنسيق CSS ولا الصور ولا الخطوط — دي محتاجة محرك عرض، وإحنا بنعرض نص.
 */
class EpubBook(val title: String, val chapters: List<EpubChapter>, val skippedImages: Int, val hasCss: Boolean)
class EpubChapter(val title: String, val text: String)

object EpubParser {

    fun parse(file: File): EpubBook {
        if (!file.exists() || file.length() == 0L) throw IllegalArgumentException("الملف فاضي أو مش موجود")
        val zip = try { ZipFile(file) } catch (e: Throwable) {
            throw IllegalArgumentException("الملف مش EPUB صالح (مش أرشيف zip مقروء)")
        }
        zip.use { zip ->
            val rootPath = rootFilePath(zip) ?: throw IllegalArgumentException("ملف EPUB مش صالح — التغليف الداخلي ناقص")
            val opf = readText(zip, rootPath) ?: throw IllegalArgumentException("ملف OPF مش موجود")
            val baseDir = rootPath.substringBeforeLast('/', "")

            val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }.newDocumentBuilder().parse(opf.byteInputStream())
            val root = doc.documentElement

            val title = textOf(root, "dc:title").ifBlank { textOf(root, "title") }.ifBlank { file.nameWithoutExtension }

            val manifest = HashMap<String, String>()   // id -> href
            val mediaTypes = HashMap<String, String>() // id -> media-type
            val items = root.getElementsByTagName("item")
            for (i in 0 until items.length) {
                val el = items.item(i) as? Element ?: continue
                val id = el.getAttribute("id")
                manifest[id] = el.getAttribute("href")
                mediaTypes[id] = el.getAttribute("media-type")
            }

            var skippedImages = 0
            var hasCss = false
            for ((id, type) in mediaTypes) {
                if (type.startsWith("image/")) skippedImages++
                if (type == "text/css") hasCss = true
                if (id.isEmpty()) continue
            }

            val chapters = ArrayList<EpubChapter>()
            val spine = root.getElementsByTagName("itemref")
            for (i in 0 until spine.length) {
                val el = spine.item(i) as? Element ?: continue
                val idref = el.getAttribute("idref")
                val href = manifest[idref] ?: continue
                val type = mediaTypes[idref] ?: ""
                if (!type.contains("html")) continue
                val path = resolve(baseDir, href)
                val raw = readText(zip, path) ?: continue
                val body = extractText(raw)
                if (body.isBlank()) continue
                val heading = firstHeading(raw).ifBlank { "باب " + com.daftari.app.U.digits((chapters.size + 1).toString()) }
                chapters.add(EpubChapter(heading, body))
            }
            return EpubBook(title, chapters, skippedImages, hasCss)
        }
    }

    /** مسار الـOPF من container.xml. */
    private fun rootFilePath(zip: ZipFile): String? {
        val entry = zip.getEntry("META-INF/container.xml") ?: return null
        val xml = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }.newDocumentBuilder().parse(xml.byteInputStream())
        val roots = doc.getElementsByTagName("rootfile")
        if (roots.length == 0) return null
        val el = roots.item(0) as? Element ?: return null
        return el.getAttribute("full-path")
    }

    private fun readText(zip: ZipFile, path: String): String? {
        val entry = zip.getEntry(path) ?: zip.getEntry(path.replace('\\', '/')) ?: return null
        return try {
            zip.getInputStream(entry).use { input: InputStream -> input.readBytes().toString(Charsets.UTF_8) }
        } catch (e: Throwable) { null }
    }

    private fun resolve(baseDir: String, href: String): String {
        val clean = href.substringBefore('#')
        if (baseDir.isBlank()) return clean
        return if (clean.startsWith("/")) clean.trimStart('/') else baseDir + "/" + clean
    }

    private fun textOf(root: Element, tag: String): String {
        val list = root.getElementsByTagName(tag)
        if (list.length > 0) {
            val v = list.item(0)?.textContent?.trim() ?: ""
            if (v.isNotBlank()) return v
        }
        val all = root.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val el = all.item(i) as? Element ?: continue
            val local = el.localName ?: el.nodeName.substringAfter(':')
            if (local == tag.substringAfter(':')) {
                val v = el.textContent?.trim() ?: ""
                if (v.isNotBlank()) return v
            }
        }
        return ""
    }

    private fun firstHeading(html: String): String {
        for (tag in listOf("h1", "h2", "h3", "title")) {
            val m = Regex("<" + tag + "[^>]*>(.*?)</" + tag + ">", RegexOption.DOT_MATCHES_ALL).find(html)
            if (m != null) {
                val t = stripTags(m.groupValues[1]).trim()
                if (t.isNotBlank()) return t
            }
        }
        return ""
    }

    /** نص الفصل: بلا وسوم، بفواصل فقرات وعناوين. */
    fun extractText(html: String): String {
        var s = html
        // الرأس كله بره: عنوان الملف والستايل والوصف مش جزء من نص الفصل
        s = Regex("<head[^>]*>.*?</head>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).replace(s, " ")
        s = Regex("<(script|style)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).replace(s, " ")
        s = Regex("</(p|div|h1|h2|h3|h4|h5|h6|li|blockquote|tr)>", RegexOption.IGNORE_CASE).replace(s, "\n")
        s = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE).replace(s, "\n")
        s = stripTags(s)
        s = s.replace("\r", "")
        s = s.split("\n").joinToString("\n") { line -> line.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
        s = s.replace(Regex("\n{3,}"), "\n\n")
        return s.trim()
    }

    private fun stripTags(s: String): String {
        var out = s.replace(Regex("<[^>]+>"), "")
        out = out.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
            .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        out = out.replace(Regex("&#(\\d+);")) { m ->
            val code = m.groupValues[1].toIntOrNull() ?: 0
            if (code > 0) String(Character.toChars(code)) else ""
        }
        return out
    }
}
