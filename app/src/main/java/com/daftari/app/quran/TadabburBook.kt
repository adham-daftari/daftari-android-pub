package com.daftari.app.quran

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONArray
import org.json.JSONObject

/**
 * ٢٧ ديسمبر ٢٠٢٦ — **مصدر شاشة التدبر من ملفات المحتوى المسطّحة.**
 *
 * الكتاب وصل من وكيل المحتوى كملفين في `assets`:
 *  - `tadabbur_book.csv`   `page,section,text,source,note` — ٧٨٥٠ صفًا على ٦٠٤ صفحة.
 *  - `meanings_words.csv`  `page,ayah,word_pos,word,meaning,source,note` — ٦١٠٧ مدخلًا
 *    من «السراج في بيان غريب القرآن» (٥٩٧٣ لهم موضع محدد).
 *
 * الشاشة كانت بتقرأ `tadabbur/pNNN.json` (صفحتين بس: ١ و١١). الكائن ده بيبني **نفس
 * شكل الـJSON** اللي الشاشة عارفه من الملفين، فكل الرسم الموجود (البراويز · جدول
 * المعاني · صناديق الوقفات · خانات الجواب) بيفضل زي ما هو ومفيش نسخة تانية للشاشة.
 *
 * **قاعدة**: مفيش نص ديني مكتوب هنا. كل حرف بييجي من الملف، وأي صف مش موجود ما
 * بيتألّفش — الآية اللي مالهاش مدخل معاني ما بتاخدش صف.
 */
object TadabburBook {

    private const val BOOK = "tadabbur_book.csv"
    private const val WORDS = "meanings_words.csv"

    private var bookRows: List<Row>? = null
    private var wordRows: List<Word>? = null

    private data class Row(val page: Int, val section: String, val text: String, val source: String, val note: String)
    private data class Word(val page: Int, val ayah: String, val word: String, val meaning: String, val source: String)

    /** يقرا الملفين مرة واحدة ويفضلوا في الذاكرة. */
    private fun loadBook(c: Context): List<Row> = bookRows ?: synchronized(this) {
        bookRows ?: read(c, BOOK).mapNotNull { f ->
            if (f.size < 5) return@mapNotNull null
            val page = f[0].trim().toIntOrNull() ?: return@mapNotNull null
            Row(page, f[1], f[2], f[3], f[4])
        }.also { bookRows = it }
    }

    private fun loadWords(c: Context): List<Word> = wordRows ?: synchronized(this) {
        wordRows ?: read(c, WORDS).mapNotNull { f ->
            if (f.size < 5) return@mapNotNull null
            val page = f[0].trim().toIntOrNull() ?: return@mapNotNull null
            Word(page, f[1], f[3], f[4], if (f.size > 5) f[5] else "")
        }.also { wordRows = it }
    }

    /**
     * الصفحة كـJSON بنفس مفاتيح `tadabbur/pNNN.json`:
     * `stops[] {n,text,ayat,source}` · `words[] {word,meaning}` ·
     * `amal[] {parts}` · `tawjihat[] {parts}`.
     * بيرجع `null` لو الصفحة مش في الملف — والشاشة ساعتها بتقول إنها مش موجودة،
     * ومش بتخترع محتوى.
     */
    fun pageJson(c: Context, page: Int): JSONObject? = try {
        val rows = loadBook(c).filter { it.page == page }
        if (rows.isEmpty()) null else {
            val stops = JSONArray(); val amal = JSONArray(); val tw = JSONArray()
            var n = 0
            for (r in rows) {
                val s = r.section.trim()
                when {
                    s.startsWith("الوقفات") -> {
                        n++
                        stops.put(JSONObject().apply {
                            put("n", n)
                            put("text", r.text)
                            ayahOf(r.note, suraOfPage(c, page))?.let { (su, ay) ->
                                put("ayat", JSONArray().put(JSONArray().put(su).put(ay)))
                            }
                            referenceOf(r.note).takeIf { it.isNotBlank() }?.let { put("source", it) }
                        })
                    }
                    s.startsWith("العمل") -> amal.put(JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("t", r.text)))
                    })
                    s.startsWith("التوجيهات") || s.startsWith("توجيه") -> tw.put(JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("t", r.text)))
                    })
                }
            }
            val words = JSONArray()
            for (w in loadWords(c).filter { it.page == page }) {
                words.put(JSONObject().apply { put("word", w.word); put("meaning", w.meaning) })
            }
            JSONObject().apply {
                put("page", page)
                put("stops", stops)
                put("words", words)
                put("amal", amal)
                put("tawjihat", tw)
                // المصدر بيظهر على الشاشة بحرفه — «مينسبهوش للكتاب».
                put("words_source", "المعاني من السراج في بيان غريب القرآن")
            }
        }
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /**
     * «الآية: 2 · المرجع: …» ← (سورة، آية).
     *
     * ٢٧ ديسمبر ٢٠٢٦ — **`note` فيها رقم الآية بس، مش السورة.** السورة بتتجاب من
     * فهرس الصفحات (`PageMap.starts`) لأن الصفحة ممكن تكون في نص سورة. ولو الصفحة
     * بتعدّي على سورتين ورقم الآية أكبر من آيات الأولى، بنجرّب اللي بعدها.
     * ولو الرقم مش منطقي على أي سورة، **ما بنطلعش مرجع** — الشاشة بتعرض نص الوقفة
     * ومصدرها بلا شارة آية، ومش بنخترع رقمًا.
     */
    private fun ayahOf(note: String, sura: Int): Pair<Int, Int>? {
        val ay = Regex("الآية\\s*:\\s*(\\d+)").find(note)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        if (sura !in 1..114) return null
        val inThis = com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS.getOrNull(sura - 1) ?: 0
        if (ay in 1..inThis) return sura to ay
        val next = sura + 1
        val inNext = com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS.getOrNull(next - 1) ?: 0
        if (next <= 114 && ay in 1..inNext) return next to ay
        return null
    }

    /** أول سورة في الصفحة من فهرس الصفحات المضمّن. ٠ = مش معروف. */
    private fun suraOfPage(c: Context, page: Int): Int = try {
        com.daftari.app.library.PageMap.starts(c).getOrNull(page - 1)?.first ?: 0
    } catch (e: Throwable) { CrashGuard.log(e); 0 }

    private fun referenceOf(note: String): String =
        Regex("المرجع\\s*:\\s*([^·]+)").find(note)?.groupValues?.get(1)?.trim() ?: ""

    /**
     * قارئ CSV بسيط: بيحترم علامات التنصيص والفواصل والأسطر الجديدة جوّه الحقل.
     * مش مكتبة — ٢٠ سطر، ومفيش اعتماد جديد على التطبيق.
     */
    private fun read(c: Context, name: String): List<List<String>> = try {
        val raw = c.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
            .removePrefix("\uFEFF")
        val out = ArrayList<List<String>>()
        var field = StringBuilder(); var row = ArrayList<String>(); var q = false; var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            when {
                q && ch == '"' && i + 1 < raw.length && raw[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> q = !q
                !q && ch == ',' -> { row.add(field.toString()); field = StringBuilder() }
                !q && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') i++
                    row.add(field.toString()); field = StringBuilder()
                    if (row.any { it.isNotBlank() }) out.add(row)
                    row = ArrayList()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); if (row.any { it.isNotBlank() }) out.add(row) }
        // أول سطر هيدر — بنشيله لو أول خلية مش رقم صفحة.
        if (out.isNotEmpty() && out[0].firstOrNull()?.trim()?.toIntOrNull() == null) out.drop(1) else out
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
}
