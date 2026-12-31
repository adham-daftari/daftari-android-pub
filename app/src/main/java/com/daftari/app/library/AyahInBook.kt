package com.daftari.app.library

import android.content.Context
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.TajweedStore

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **الآية جوّه الكتاب تتعرض آية، مش نص عادي.**
 *
 * المشكلة: `BookReaderFragment` بيعرض نص السجل زي ما هو. النص اللي جوّه الكتب مكتوب
 * بلا علامات تجويد (الكتب بتكتب الآية بتشكيل عادي أو بلا تشكيل أصلًا)، وألوان التجويد
 * في المصحف بتشتغل على **نص `quran-tajweed` المعلَّم** — فالآية في الكتاب ما كانش
 * ينفع تتلوّن حتى لو مفتاح الألوان صح.
 *
 * الحل: مطابقة كلمات الآية في نص الكتاب مع `quran.db`، ولو المطابقة أكيدة بنعرض
 * **نص المصحف** (من [TajweedStore] اللي هو نفس نص شاشات المصحف، بعلاماته) بعلامة
 * (سورة، آية) من القاعدة. ولو المطابقة مش أكيدة: **النص يفضل زي ما هو، بلا لون.**
 *
 * القواعد اللي الكود مبني عليها (قرار صاحب التطبيق):
 * - **آية غلط أوسخ من آية بلا لون.** أي شك = مفيش تلوين.
 * - مطابقة تامة (الآية كلها موجودة) أو بادئة طويلة **٨ كلمات على الأقل**.
 * - **مفيش مطابقة تقريبية** ولا مسافة تحرير ولا تخمين.
 * - **علامات التجويد ما تتكتبش من عندنا** — تيجي من نفس مصدر المصحف.
 * - الرقم من `quran.db`، مش محسوب بالتقريب.
 * - المطابقة بتتحسب **مرة واحدة وقت الفهرسة وتتخزن** في `ayah_hits` — مش كل فتح صفحة.
 *
 * حالات حقيقية مقيسة على القاعدة (٢٤ ديسمبر): الآيات المتكررة حرفيًا (مثل
 * «فبأي آلاء ربكما تكذبان» ٣١ مرة، و«ولقد يسرنا القرآن للذكر» ٤ مرات) **مش بتتلوّن**:
 * مفيش طريقة تعرف الكتاب قصد أي واحدة، والتخمين ممنوع.
 */
object AyahInBook {

    /** مطابقة واحدة: [start]..[end] إزاحة في **النص الأصلي** (مش المطبَّع). */
    data class Hit(
        val sura: Int,
        val ayah: Int,
        val start: Int,
        val end: Int,
        val words: Int,
        val exact: Boolean
    )

    /** أقل عدد كلمات لبادئة مقبولة (قرار صاحب التطبيق). */
    const val MIN_PREFIX = 8

    /** أقل عدد كلمات لمطابقة تامة — آية من كلمة أو كلمتين بتتكرر في كلام عادي كتير. */
    const val MIN_EXACT = 3

    private val BASMALA = arrayOf("بسم", "الله", "الرحمن", "الرحيم")

    private class Ay(val sura: Int, val ayah: Int, val words: Array<String>, val basmala: Boolean)

    @Volatile private var ayahs: List<Ay>? = null
    @Volatile private var longIndex: HashMap<String, MutableList<Int>>? = null
    @Volatile private var shortIndex: HashMap<String, MutableList<Int>>? = null

    /**
     * بصمة النص — مفتاح `ayah_hits`. المطابقة متخزّنة **بالنص نفسه** مش برقم السجل،
     * فالقراءة المباشرة والبحث والقراءة من الفهرس كلهم بيلاقوا نفس السطور.
     * FNV-1a ٦٤ بت: رخيص (سطر واحد لكل حرف) وتصادمه بعيد.
     */
    fun hash(text: String): Long {
        var h = -3750763034362895579L
        for (ch in text) {
            h = h xor ch.code.toLong()
            h *= 1099511628211L
        }
        return h
    }

    // ------------------------------------------------------------------ تطبيع

    private fun isMark(ch: Char): Boolean {
        val c = ch.code
        return (c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 || c == 0x0640 ||
            (c in 0x06D6..0x06ED) || c == 0x06DD || c == 0x06DE || c == 0x06E9 ||
            c == 0xFD3E || c == 0xFD3F
    }

    private fun fold(ch: Char): Char = when (ch) {
        'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
        'ى', 'ی' -> 'ي'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        'ة', 'ۀ' -> 'ه'
        else -> ch
    }

    /** تطبيع + خريطة رجوع لمواضع النص الأصلي. */
    fun normWithMap(s: String): Pair<String, IntArray> {
        val sb = StringBuilder(s.length)
        var map = IntArray(s.length + 1)
        var k = 0
        for (i in s.indices) {
            val ch = s[i]
            if (isMark(ch)) continue
            if (ch.isWhitespace()) {
                if (k > 0 && sb[k - 1] == ' ') continue
                sb.append(' '); map[k++] = i; continue
            }
            sb.append(fold(ch)); map[k++] = i
        }
        return sb.substring(0, k) to map.copyOf(k)
    }

    private fun normWords(s: String): List<String> = normWithMap(s).first.split(' ').filter { it.isNotEmpty() }

    // ------------------------------------------------------------------ الفهرس

    private fun ensureIndex(ctx: Context) {
        if (longIndex != null && ayahs != null) return
        synchronized(this) {
            if (longIndex != null && ayahs != null) return
            val list = ArrayList<Ay>(6236)
            try {
                QuranDb.get(ctx).rawQuery("SELECT sura, ayah, text FROM ayahs", null).use { c ->
                    while (c.moveToNext()) {
                        val sura = c.getInt(0)
                        val ayah = c.getInt(1)
                        val t = c.getString(2) ?: ""
                        var w = normWords(t)
                        // `quran.db` شايل البسملة جوّه أول آية في كل سورة، والكتاب لما
                        // يقتبس «الم» ما بيكتبش البسملة قبلها. بنشيلها للمطابقة بس
                        // (النص المعروض بيرجع لها لو الكتاب نفسه كتبها).
                        var bas = false
                        if (w.size > BASMALA.size && w[0] == BASMALA[0] && w[1] == BASMALA[1] &&
                            w[2] == BASMALA[2] && w[3] == BASMALA[3]
                        ) { w = w.drop(4); bas = true }
                        if (w.size < MIN_EXACT) continue
                        // ٢٤ ديسمبر ٢٠٢٦ — **الفاتحة ١:١ مستثناة.** «بسم الله الرحمن
                        // الرحيم» في كتاب غالبًا بسملة المؤلف مش اقتباس آية، والإسناد
                        // لما يكون صح تقنيًا وغلط في القصد، القارئ بيشوف لون آية على
                        // كلام مؤلف. نفس القاعدة: آية غلط أوسخ من آية بلا لون.
                        if (sura == 1 && ayah == 1) continue
                        list.add(Ay(sura, ayah, w.toTypedArray(), bas))
                    }
                }
            } catch (e: Throwable) { CrashGuard.log(e) }

            // ٣١ ديسمبر ٢٠٢٦ — **الباتش الأصلي بيستعمل `lg` و`sh` من غير ما يعرّفهم.**
            // الكومپايل رفض: `Unresolved reference: lg` (سطر 170) و`sh` (172).
            // التعريفين دول مش موجودين في الباتش خالص — مش في هنكة تانية ولا في ملف تاني.
            val lg = HashMap<String, MutableList<Int>>()
            val sh = HashMap<String, MutableList<Int>>()

            // الآيات القصيرة (أقل من ٨ كلمات) بتتطابق بالكامل، والخطر إنها تكون **جزء**
            // من آية أطول: «عما كانوا يعملون» آية (١٥:٩٣) وبرضه آخر آيات تانية — تلوينها
            // في غير موضعها = آية غلط. فبنقبلها بس لو تسلسل كلماتها مذكور **مرة واحدة**
            // في القرآن كله.
            val firstWord = HashMap<String, MutableList<Int>>(8192)
            for (i in list.indices) firstWord.getOrPut(list[i].words[0]) { ArrayList(2) }.add(i)
            fun occurrences(a: Ay): Int {
                var n = 0
                val js = firstWord[a.words[0]] ?: return 0
                for (j in js) {
                    val w2 = list[j].words
                    var p0 = 0
                    while (p0 + a.words.size <= w2.size) {
                        var k = 0
                        while (k < a.words.size && w2[p0 + k] == a.words[k]) k++
                        if (k == a.words.size) n++
                        p0++
                    }
                }
                return n
            }
            for (i in list.indices) {
                val ay = list[i]
                if (ay.words.size >= MIN_PREFIX) {
                    lg.getOrPut(ay.words.take(MIN_PREFIX).joinToString(" ")) { ArrayList(2) }.add(i)
                } else if (occurrences(ay) == 1) {
                    sh.getOrPut(ay.words[0]) { ArrayList(2) }.add(i)
                }
            }
            ayahs = list
            longIndex = lg
            shortIndex = sh
        }
    }

    /**
     * المطابقات في نص واحد. [ctx] لازم يكون متاح (قاعدة المصحف).
     * النتيجة مرتّبة بالموضع وغير متداخلة.
     */
    fun hits(ctx: Context, text: String): List<Hit> {
        if (text.length < 12) return emptyList()
        ensureIndex(ctx)
        val list = ayahs ?: return emptyList()
        val lg = longIndex ?: return emptyList()
        val sh = shortIndex ?: return emptyList()
        if (list.isEmpty()) return emptyList()

        val (n, map) = normWithMap(text)
        if (n.length < 8) return emptyList()
        // كلمات النص المطبَّع + مواضعها (مطبَّع وجوهري)
        val words = ArrayList<String>(n.length / 4 + 4)
        val wStart = ArrayList<Int>(words.size)
        val wEnd = ArrayList<Int>(words.size)
        var i = 0
        while (i < n.length) {
            while (i < n.length && n[i] == ' ') i++
            if (i >= n.length) break
            val s0 = i
            while (i < n.length && n[i] != ' ') i++
            words.add(n.substring(s0, i)); wStart.add(s0); wEnd.add(i)
        }
        val count = words.size
        if (count < MIN_EXACT) return emptyList()

        val out = ArrayList<Hit>(4)
        var p = 0
        while (p < count) {
            var cands: List<Int>? = null
            if (p + MIN_PREFIX <= count) {
                val key = StringBuilder(words[p])
                for (j in 1 until MIN_PREFIX) key.append(' ').append(words[p + j])
                cands = lg[key.toString()]
            }
            val shorts = sh[words[p]]
            if (shorts != null) cands = if (cands == null) shorts else cands + shorts
            if (cands == null) { p++; continue }

            var bestK = 0
            var bestExact = false
            var bestSura = 0
            var bestAyah = 0
            var ambig = false
            for (id in cands) {
                val ay = list[id]
                val aw = ay.words
                var k = 0
                while (k < aw.size && p + k < count && words[p + k] == aw[k]) k++
                val exact = k == aw.size
                if (!exact && k < MIN_PREFIX) continue
                if (k > bestK) {
                    bestK = k; bestExact = exact; bestSura = ay.sura; bestAyah = ay.ayah; ambig = false
                } else if (k == bestK && (ay.sura != bestSura || ay.ayah != bestAyah)) {
                    ambig = true
                }
            }
            if (bestK == 0 || ambig) { p++; continue }
            val from = map[wStart[p]]
            val last = wEnd[p + bestK - 1].coerceAtMost(map.size) - 1
            val to = (if (last >= 0) map[last] else from) + 1
            out.add(Hit(bestSura, bestAyah, from, to.coerceAtMost(text.length), bestK, bestExact))
            p += bestK
        }
        return out
    }

    // ------------------------------------------------------------------ العرض

    /**
     * يبني النص المعروض: كل مطابقة بتتحول لنص المصحف بعلامات التجويد وألوانها،
     * وبعدها علامة (سورة، آية). الباقي بيفضل زي ما هو بلون [base].
     */
    fun render(ctx: Context, text: String, base: Int, hits: List<Hit>): CharSequence {
        if (hits.isEmpty()) return text
        val out = SpannableStringBuilder()
        val label = try { ctx.getColor(R.color.muted) } catch (e: Throwable) { base }
        var cursor = 0
        for (h in hits.sortedBy { it.start }) {
            if (h.start < cursor || h.end > text.length || h.end <= h.start) continue
            if (h.start > cursor) out.append(plain(ctx, text.substring(cursor, h.start), base))
            appendAyah(ctx, out, h, base, label)
            cursor = h.end
        }
        if (cursor < text.length) out.append(plain(ctx, text.substring(cursor), base))
        return out
    }

    private fun plain(ctx: Context, s: String, base: Int): CharSequence =
        try { TextKinds.marked(ctx, s, base) } catch (e: Throwable) { s }

    private fun appendAyah(ctx: Context, out: SpannableStringBuilder, h: Hit, base: Int, label: Int) {
        val taj = try { TajweedStore.ayah(ctx, h.sura, h.ayah) } catch (e: Throwable) { null }
        val shown = taj?.text?.takeIf { it.isNotBlank() }
            ?: try { QuranDb.ayahText(ctx, h.sura, h.ayah) } catch (e: Throwable) { null }
        if (shown.isNullOrBlank()) return
        // البسملة: لو الكتاب ما كتبهاش، ما نضيفهاش من عندنا.
        val skip = if (taj != null && !taj.basmala) stripBasmala(shown) else 0
        val body = if (skip > 0) shown.substring(skip) else shown
        val at = out.length
        out.append(body)
        val end = out.length
        if (taj != null && skip < shown.length) {
            for (sp in taj.spans) {
                val color = TajweedStore.RULES[sp.rule]?.second ?: continue
                val s = at + (sp.start - skip).coerceAtLeast(0)
                val e = at + (sp.end - skip).coerceAtMost(body.length)
                if (e > s && s >= at && e <= end) {
                    out.setSpan(ForegroundColorSpan(color), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        } else {
            // مفيش نص معلَّم للآية دي: تتلوّن بلون الآية العادي، مش بلون المتن.
            val c = try { ctx.getColor(R.color.reader_ayah) } catch (e: Throwable) { base }
            out.setSpan(ForegroundColorSpan(c), at, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        // علامة الموضع: اسم السورة ورقم الآية من القاعدة نفسها (أرقام غربية — قرار التطبيق).
        val name = QuranDb.SURA_NAMES.getOrNull(h.sura - 1) ?: ""
        if (name.isNotEmpty()) {
            val l0 = out.length
            out.append("  ").append(name).append(" ").append(h.ayah.toString())
            out.setSpan(ForegroundColorSpan(label), l0, out.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            out.setSpan(RelativeSizeSpan(0.78f), l0, out.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /** عدد الحروف اللي بتغطي البسملة في أول النص (٠ لو مش بسملة). */
    private fun stripBasmala(s: String): Int {
        val words = normWithMap(s)
        val parts = words.first.split(' ')
        if (parts.size < 5) return 0
        if (parts[0] != BASMALA[0] || parts[1] != BASMALA[1] || parts[2] != BASMALA[2] || parts[3] != BASMALA[3]) return 0
        // آخر حرف في الكلمة الرابعة (الرحيم) في النص الأصلي
        var seen = 0
        var idx = 0
        var lastChar = -1
        for (k in words.first.indices) {
            if (words.first[k] == ' ') { seen++; if (seen == 4) break }
            lastChar = k
        }
        if (lastChar < 0 || lastChar >= words.second.size) return 0
        idx = words.second[lastChar] + 1
        return idx.coerceIn(0, s.length)
    }
}
