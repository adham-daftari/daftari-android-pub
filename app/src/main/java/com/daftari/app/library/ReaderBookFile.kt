package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONArray
import org.json.JSONObject

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **الكتاب كملفاته، مقروء من الحزمة بلا فهرس وبلا قاعدة بيانات.**
 *
 * ليه: القارئ القديم كان بيسأل الفهرس (`library-fts.db`، ٦٦ ألف سجل بيتبني على الجهاز
 * في أول تشغيل) قبل ما يرسم أي سطر. النتيجة اللي المستخدم شافها: يفتح الكتاب فيلاقي
 * «الفهرس لسه ما بدأش» أو شاشة فاضية. والكتاب نفسه ملف `assets/library/books/<file>.jsonl`
 * مستقل — سطر ترويسة + سطر لكل سجل. فالقراءة من الملف مباشرة بتشيل الاعتماد كله.
 *
 * **الكتاب ممكن يكون أكتر من ملف:** فتح الباري ٤ ملفات، والبداية والمغني والمجموع
 * ملفين لكل واحد (`<id>.001.jsonl` · `<id>.002.jsonl` …). القارئ بيقراهم كتاب واحد
 * بترتيب المجلدات، وكل مجلد بيبان كباب «المجلد ٢» في الفهرس — مش مجلدات ضايعة.
 *
 * الذاكرة: مش بنحتفظ بنص الكتاب. بنحتفظ بـ**فهرس مواضع** بس:
 *   `fileIdx`/`offs` = الملف وإزاحة البايت لبداية كل سجل · `chapters` = باب + رقم سجله.
 * صفحة بحجم ٣٠ سجل بتتقرا من الملفات عند الطلب (skip + قراءة ٣٠ سطر).
 */
class ReaderBookFile(
    /** ملفات الكتاب بترتيب المجلدات. */
    val files: List<String>,
    val title: String,
    val author: String,
    /** لكل سجل: رقم ملفه في [files]. */
    val fileIdx: IntArray,
    /** لكل سجل: إزاحة البايت لبدايته في ملفه. */
    val offs: IntArray,
    /** فهرس الأبواب من الملفات نفسها — مش من الفهرس. */
    val chapters: List<ReaderChapter>
) {
    val count: Int get() = offs.size

    /** اسم الملف الأول — للسجل والتشخيص. */
    val firstFile: String get() = files.firstOrNull().orEmpty()

    /**
     * يقرا `n` سجل من عند السجل `start`، وبيعدّي بين الملفات لو الصفحة وقعت على
     * حدود مجلد. بيرجّع سطور خام، والفك بيحصل في [ReaderRecord.parse].
     */
    fun readLines(ctx: Context, start: Int, n: Int): List<String> {
        val out = ArrayList<String>(n)
        if (n <= 0 || start < 0 || start >= offs.size) return out
        var idx = start
        var guard = 0
        while (out.size < n && idx < offs.size && guard < 8) {
            guard++
            val f = files[fileIdx[idx]]
            val want = n - out.size
            val got = readFrom(ctx, f, offs[idx], want, out)
            if (got <= 0) break
            idx += got
        }
        return out
    }

    /** يقرا لحد `want` سجل من ملف واحد بداية من إزاحة. بيرجّع عدد اللي اتقرا. */
    private fun readFrom(ctx: Context, file: String, offset: Int, want: Int, out: ArrayList<String>): Int {
        val before = out.size
        // ٢٦ ديسمبر ٢٠٢٦ — الطريق الأول: قفزة بالإزاحة (أسرع بكتير).
        if (readAt(ctx, file, offset.toLong(), want, out) && out.size > before) return out.size - before
        // ٢٦ ديسمبر ٢٠٢٦ — **الاحتياطي:** `skip` على أصول مضغوطة ممكن يقف قبل
        // الإزاحة المطلوبة، والقفزة الغلط بترجّع سطور مقطوعة (فك JSON بيفشل → صفحة
        // فاضية في سكوت). فبنقرا من الأول ونعدّ السطور — أبطأ، ومضمون.
        while (out.size > before) out.removeAt(out.size - 1)
        try {
            ctx.assets.open("$DIR/$file").use { s ->
                val r = s.bufferedReader(Charsets.UTF_8)
                var first = true
                var at = 0
                while (out.size - before < want) {
                    val line = r.readLine() ?: break
                    val t = line.trim()
                    if (t.isEmpty()) continue
                    if (first) { first = false; continue }   // سطر ترويسة المجلد
                    if (at >= offset) out.add(t) else at++
                }
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
        }
        return out.size - before
    }

    /** قراءة مباشرة بعد قفزة. بترجع false لو القفزة ما كملتش. */
    private fun readAt(ctx: Context, file: String, skipTo: Long, want: Int, out: ArrayList<String>): Boolean {
        val before = out.size
        var ok = true
        try {
            ctx.assets.open("$DIR/$file").use { s ->
                var toSkip = skipTo
                while (toSkip > 0) {
                    val skipped = s.skip(toSkip)
                    if (skipped <= 0L) { ok = false; break }
                    toSkip -= skipped
                }
                if (ok) {
                    val r = s.bufferedReader(Charsets.UTF_8)
                    while (out.size - before < want) {
                        val line = r.readLine() ?: break
                        val t = line.trim()
                        if (t.isNotEmpty()) out.add(t)
                    }
                }
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            ok = false
        }
        return ok
    }

    /** الباب اللي بيغطي السجل رقم `record` (أو "" لو الكتاب بلا أبواب). */
    fun chapterAt(record: Int): String {
        if (chapters.isEmpty()) return ""
        var lo = 0
        var hi = chapters.size - 1
        var ans = ""
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (chapters[mid].record <= record) { ans = chapters[mid].name; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }

    companion object {
        const val DIR = "library/books"

        /**
         * ٢٦ ديسمبر ٢٠٢٦ — **حلّ ملفات الكتاب.**
         * الترتيب: ملف الكتالوج (وكل مجلداته) → ملفات اسمها `<bookId>.<…>.jsonl` →
         * `<bookId>.jsonl`. مفيش مطابقة بالعنوان: العنوان في الكتالوج مش زي عنوان
         * الفهرس، والمطابقة الغلط بتفتح كتاب تاني — وده أسوأ من «مش موجود».
         */
        fun resolveFiles(ctx: Context, bookId: String, catalogFile: String): List<String> {
            val names = try {
                ctx.assets.list(DIR)?.toList().orEmpty()
            } catch (e: Throwable) {
                CrashGuard.log(e)
                emptyList()
            }
            if (names.isEmpty()) return emptyList()

            fun stemOf(n: String): String {
                var s = n
                if (s.endsWith(".jsonl")) s = s.dropLast(6)
                val dot = s.lastIndexOf('.')
                // `.001` / `.002` … هي رقم المجلد، مش جزء من المعرّف.
                if (dot > 0 && s.substring(dot + 1).toIntOrNull() != null) s = s.substring(0, dot)
                return s
            }

            fun volumesOf(stem: String): List<String> =
                names.filter { it.endsWith(".jsonl") && stemOf(it) == stem }.sorted()

            if (catalogFile.isNotBlank() && names.contains(catalogFile)) {
                val v = volumesOf(stemOf(catalogFile))
                if (v.isNotEmpty()) return v
                return listOf(catalogFile)
            }
            if (bookId.isNotBlank()) {
                val v = volumesOf(bookId)
                if (v.isNotEmpty()) return v
                names.firstOrNull { it == "$bookId.jsonl" }?.let { return listOf(it) }
            }
            return emptyList()
        }

        /**
         * يمشي على ملفات الكتاب مرة واحدة ويبني فهرس المواضع والأبواب.
         * سطر الترويسة في كل ملف (أول سطر) بيتقرا لوحده ومش بيتحسب سجل.
         */
        fun scan(ctx: Context, files: List<String>): ReaderBookFile? {
            if (files.isEmpty()) return null
            var title = ""
            var author = ""
            val fileIdx = ArrayList<Int>(4096)
            val offs = ArrayList<Int>(4096)
            val chapters = ArrayList<ReaderChapter>()
            var lastChapter = ""

            for ((fi, file) in files.withIndex()) {
                var lineStart = 0
                var pos = 0
                var sawHeader = false
                val raw = java.io.ByteArrayOutputStream(1024)

                fun flush() {
                    val s = try { raw.toByteArray().toString(Charsets.UTF_8) } catch (e: Throwable) { "" }
                    raw.reset()
                    val t = s.trim()
                    if (t.isEmpty()) return
                    if (!sawHeader) {
                        sawHeader = true
                        if (fi == 0) {
                            try {
                                val h = JSONObject(t)
                                title = h.optString("title").trim()
                                author = h.optString("author").trim()
                            } catch (e: Throwable) {
                                // ترويسة مش JSON — الملف لسه مقروء، بنكمل بلا عنوان منها.
                            }
                        }
                        return
                    }
                    fileIdx.add(fi)
                    offs.add(lineStart)
                    val recordNo = offs.size - 1
                    // ٢٦ ديسمبر ٢٠٢٦ — كل مجلد بيبدأ بباب اسمه «المجلد N»، عشان
                    // القارئ يبان كتاب واحد متصل ومفيش مجلد يتوه.
                    if (fi > 0 && offs.size > 0 && chapters.none { it.record == recordNo }) {
                        val vol = files.size
                        if (recordNo == 0 || fileIdx[recordNo - 1] != fi) {
                            val name = "المجلد " + (fi + 1) + " من " + vol
                            chapters.add(ReaderChapter(name, recordNo))
                            lastChapter = name
                        }
                    }
                    if (t.contains("\"chapter\"")) {
                        val c = chapterOf(t)
                        if (c.isNotEmpty() && c != lastChapter) {
                            lastChapter = c
                            chapters.add(ReaderChapter(c, recordNo))
                        }
                    }
                }

                try {
                    ctx.assets.open("$DIR/$file").use { ins ->
                        val buf = ByteArray(1 shl 16)
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            var k = 0
                            while (k < n) {
                                val b = buf[k]
                                if (b == '\n'.code.toByte()) {
                                    flush()
                                    lineStart = pos + 1
                                } else {
                                    raw.write(b.toInt())
                                }
                                pos++
                                k++
                            }
                        }
                        if (raw.size() > 0) flush()
                    }
                } catch (e: Throwable) {
                    CrashGuard.log(e)
                    // ملف مجلد واحد بايظ ما يمنعش باقي الكتاب.
                }
            }
            if (offs.isEmpty()) return null
            return ReaderBookFile(files, title, author, fileIdx.toIntArray(), offs.toIntArray(), chapters)
        }

        /**
         * `chapter` في السجلات بييجي نص، أو **قايمة** (وساعات قايمة فاضية في المتون).
         * القايمة الفاضية = مفيش باب، مش نص «[]».
         */
        fun chapterOf(line: String): String = try {
            chapterText(JSONObject(line).opt("chapter"))
        } catch (e: Throwable) {
            ""
        }

        fun chapterText(v: Any?): String = when (v) {
            null, JSONObject.NULL -> ""
            is JSONArray -> (0 until v.length())
                .map { cleanChapter(v.optString(it)) }
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
            else -> cleanChapter(v.toString()).let { if (it == "[]" || it == "null" || it == "{}") "" else it }
        }

        /**
         * ٢٦ ديسمبر ٢٠٢٦ — **وسخ تصدير المصدر، بيتشال وقت العرض بس.**
         * `chapter` في الحزمة بيبدأ بـ`|` (`"| 12 - باب من أعتق شركا له في عبد"`)، و`text`
         * بيبدأ بـ`$ 57 - (1668)` — علامة فاصل تقنية من تصدير OpenITI/الشاملة ورقم باب
         * ورقم حديث في ترقيم الطبعة. المستخدم شاف `$` في اللقطة وسأل عنها، والرمز الغريب
         * في نص ديني بيقلق. **الملف ما بيتلمسش** — التنضيف هنا عند القراءة للعرض، عشان
         * البحث والفهرسة ما يتأثروش. القياس: ٣٠٥٨٧ مرة `$` في ٧ كتب من ٥٢.
         */
        fun cleanChapter(s: String): String {
            var t = s.trim()
            while (t.startsWith("|")) t = t.substring(1).trim()
            return t
        }

        /**
         * البادئة التقنية في أول المتن: `$` ثم `رقم - (رقم)`. الرقم الأول باب والثاني حديث
         * في ترقيم المصدر — و**مش بنأكد ترقيم طبعة معروفة**، فالقاعدة المتفق عليها: ما
         * يتعرضش. اللي بيتعرض للموضع هو `page_label` وسطر المرجع.
         */
        private val TECH_PREFIX = Regex("^\\$?\\s*[\\u0660-\\u0669\\d]+\\s*-\\s*\\([\\u0660-\\u0669\\d]+\\)\\s*")

        fun cleanText(s: String): String {
            var t = s.trim()
            if (t.startsWith("$")) t = t.substring(1).trim()
            val m = TECH_PREFIX.find(t)
            if (m != null && m.range.first == 0) t = t.substring(m.range.last + 1).trim()
            return t
        }
    }
}

/** باب في فهرس الكتاب: اسمه ورقم أول سجل فيه. */
data class ReaderChapter(val name: String, val record: Int)

/** سجل جاهز للعرض، مفكوك من سطر واحد. */
data class ReaderRecord(
    val text: String,
    val sharh: String,
    val chapter: String,
    val cite: String,
    /** ١ يناير ٢٠٢٧ — `hadith_number` من الملف نفسه (مش من اللوحة ولا عدّاد ثابت). */
    val hadithNumber: String = "",
    /** ١ يناير ٢٠٢٧ — `ayah_refs` من الملف: `["25:48"]` ⇒ سورة ٢٥ آية ٤٨. */
    val ayahRefs: List<String> = emptyList()
) {
    val empty: Boolean get() = text.isEmpty() && sharh.isEmpty()

    companion object {
        /** بيفك سطر JSONL لسجل. الحقول الغائبة بتفضل فاضية — مفيش نص بنكتبه من عندنا. */
        fun parse(line: String): ReaderRecord = try {
            val o = JSONObject(line)
            var cite = o.optString("page_label").trim()
            if (cite.isEmpty()) {
                val vol = o.optString("volume").trim()
                val pg = o.optString("page").trim()
                cite = listOf(vol, pg).filter { it.isNotEmpty() }.joinToString(" / ")
            }
            val refs = ArrayList<String>()
            o.optJSONArray("ayah_refs")?.let { a ->
                for (i in 0 until a.length()) {
                    val v = a.optString(i).trim()
                    if (v.isNotEmpty()) refs.add(v)
                }
            }
            ReaderRecord(
                text = ReaderBookFile.cleanText(o.optString("text")),
                sharh = o.optString("sharh").trim(),
                chapter = ReaderBookFile.chapterText(o.opt("chapter")),
                cite = cite,
                hadithNumber = o.optString("hadith_number").trim(),
                ayahRefs = refs
            )
        } catch (e: Throwable) {
            ReaderRecord("", "", "", "")
        }
    }
}
