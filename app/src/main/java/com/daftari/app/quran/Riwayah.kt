package com.daftari.app.quran

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONArray
import org.json.JSONObject

/**
 * نص رواية واحدة من `assets/riwayat/mushaf/<id>.json`.
 *
 * البيانات **مش نصوص صفحات**: `words` مصفوفة كلمات مسطّحة، و`page_starts` و`line_starts`
 * مؤشرات على مواضع الكلمات فيها. فالسطر والصفحة بيتقروا من المؤشرات، مش بيتعاد بناؤهم.
 *
 * قاعدة مقيسة على الملف: `page_starts` فيها ٦٠٤ مؤشر لبدايات الصفحات ١…٦٠٤، **مفيش مؤشر ٦٠٥**.
 * فآخر صفحة بتنتهي عند `words.size` مش عند `page_starts[603]` — الفرق ٥٨ كلمة في حفص،
 * وهي آخر الإخلاص والمعوذتين.
 */
class Riwayah(
    val id: String,
    val fontFile: String,
    private val words: Array<String>,
    private val pageStarts: IntArray,
    private val lineStarts: IntArray,
    /** فهرس الكلمة ← علاماتها الملزوقة **بعدها** (وقفة/سجدة) كنص جاهز للصق. */
    private val marksAfter: Map<Int, String>,
    /** فهرس الكلمة ← علاماتها اللي **بتتكتب قبلها** (۞ ربع الحزب، side=before في الملف). */
    private val marksBefore: Map<Int, String>,
    /** فهرس الكلمة الأولى في كل آية (٦٢٣٦ مؤشر). */
    private val ayahStarts: IntArray,
    /** فهرس أول آية في كل سورة — منه رقم الآية داخل السورة. */
    private val surahFirstAyah: IntArray,
    /** أسماء السور بالعربي من نفس الملف (`surahs[].name_ar`). */
    private val surahNames: Array<String>,
    /** `surahs[].revelation` — «makki» أو «madani». */
    private val surahRevelation: Array<String>,
    /** `surahs[].ayah_count` — عدد آيات السورة. */
    private val surahAyahCount: IntArray,
    /** بدايات الأحزاب الستين (فهرس كلمة) — رقم الحزب بيتغيّر مع الصفحة. */
    private val hizbStarts: IntArray,
    /** `surahs[].has_basmalah` — التوبة بس بلا بسملة. */
    private val surahHasBasmalah: BooleanArray,
    val pageCount: Int
) {
    val wordCount: Int get() = words.size

    /**
     * الطبعة ليها أسطر مطبوعة؟ **قنبل عندها `line_starts: null`** لأن مصدرها بيقول
     * «غير موافق للمطبوع». فالكود لازم يشتغل في الحالتين: أسطر مطبوعة، أو تقطيع بالـfit.
     */
    val hasPrintedLines: Boolean get() = lineStarts.isNotEmpty()

    /** أول كلمة في الصفحة (١…pageCount). */
    fun pageFirstWord(page: Int): Int =
        if (page <= 1 || pageStarts.isEmpty()) 0
        else pageStarts[(page - 1).coerceIn(0, pageStarts.size - 1)]

    /**
     * رقم السورة (١…١١٤) اللي فيها الكلمة.
     * ⚠ `surahs[].first_ayah` فهارس **آيات** (٦٢٣٦)، مش كلمات — فبنحوّل الكلمة لآية الأول
     * عن طريق `ayah_starts`، وبعدها ندوّر على السورة. مقارنة فهرس كلمة بمصفوفة آيات
     * بترجّع سورة غلط بصمت (وقعت هنا فعلًا: صفحة ٥٠ طلعت العاديات بدل آل عمران).
     */
    fun surahAtWord(wordIndex: Int): Int =
        AyahMarkers.surahOfWord(ayahStarts, surahFirstAyah, wordIndex)

    fun surahNameAr(s: Int): String = surahNames.getOrNull(s - 1) ?: ""

    /** «مَكِّيَّة» أو «مَدَنِيَّة» — من `revelation` في الملف، مش من عندنا. فاضي لو مش معروف. */
    fun surahKind(s: Int): String = when (surahRevelation.getOrNull(s - 1)) {
        "makki" -> "مَكِّيَّة"
        "madani" -> "مَدَنِيَّة"
        else -> ""
    }

    fun surahAyahs(s: Int): Int = surahAyahCount.getOrNull(s - 1) ?: 0

    /** رقم الحزب (١…٦٠) اللي فيه الكلمة — بيتغيّر مع الصفحة. */
    fun hizbAtWord(wordIndex: Int): Int {
        if (hizbStarts.isEmpty()) return 0
        return AyahMarkers.indexAtOrBefore(hizbStarts, wordIndex) + 1
    }

    /** نهاية صفحة: الأخيرة عند عدد الكلمات. */
    private fun pageEnd(page: Int): Int =
        if (page >= pageCount) words.size else pageStarts[page]

    /**
     * أسطر الصفحة كنطاقات كلمات [من، إلى).
     * أول سطر في الصفحة ممكن يكون بدايته قبل بداية الصفحة لو الصفحة بتقطع سطرًا،
     * فبنقصّ النطاق على حدود الصفحة.
     */
    fun linesOf(page: Int): List<IntRange> {
        if (page < 1 || page > pageCount) return emptyList()
        val from = pageStarts[page - 1]
        val to = pageEnd(page)
        if (to <= from) return emptyList()
        // مفيش أسطر مطبوعة: الصفحة كلها نطاق واحد، والتقطيع بيحصل عند الرسم بالقياس.
        if (lineStarts.isEmpty()) return listOf(from until to)
        val out = ArrayList<IntRange>()
        var i = 0
        while (i + 1 < lineStarts.size && lineStarts[i + 1] <= from) i++
        while (i < lineStarts.size && lineStarts[i] < to) {
            val s = maxOf(lineStarts[i], from)
            val e = if (i + 1 < lineStarts.size) minOf(lineStarts[i + 1], to) else to
            if (e > s) out.add(s until e)
            i++
        }
        return out
    }

    /** كلمات سطر واحد بعلاماتها — الرسم بيوزّعها على العرض، فمحتاج كلمات مش نص. */
    fun lineWords(r: IntRange): List<String> {
        val out = ArrayList<String>(r.last - r.first + 1)
        for (i in r) out.add(wordWithMarks(i))
        return out
    }

    /**
     * الكلمة وعلاماتها. **قاعدة الملف نفسه** (`layers.text.reattach` في hafs.json):
     * العلامة اللي `side` بتاعها «after» بتتلزق بالكلمة **من غير مسافة**، واللي «before»
     * (۞) بتتكتب **قبل** الكلمة. فالعلامة جزء من الكلمة، ومش عنصر منفصل بيتزحزح.
     */
    private fun wordWithMarks(i: Int): String =
        (marksBefore[i] ?: "") + words[i] + (marksAfter[i] ?: "")

    /**
     * ١٩ ديسمبر ٢٠٢٦ — علامة نهاية الآية ورقمها، زي المطبوع.
     *
     * الرقم من بيانات الرواية نفسها: `ayah_starts` (٦٢٣٦ مؤشر لبدايات الآيات) و
     * `surahs[].first_ayah`. **مفيش رقم مكتوب بالإيد ولا متخمَّن** — والعدد الكلي
     * بيتحقق منه في `RiwayahTest`: عدد علامات الآية في المصحف كله = ٦٢٣٦ = عدد آيات
     * `quran.db`، ومجموع `ayah_count` في السور = ٦٢٣٦ كمان.
     *
     * ورقم الآية **داخل السورة** (١…٧ للفاتحة) مش رقمها في المصحف كله.
     */
    private fun ayahEndNumber(wordIndex: Int): Int =
        AyahMarkers.numberEndingAt(ayahStarts, surahFirstAyah, words.size, wordIndex)

    /**
     * نص رقم الآية جوه العلامة. **قرار صاحبه ١٩ ديسمبر ٢٠٢٦: عربية هندية ١٢٣ جوه العلامة بس** —
     * باقي التطبيق كله لاتيني. الصيغة كلها في `AyahMarkers.arabicNumber` (دالة واحدة)،
     * فالرجوع عنها سطر واحد ومكان واحد.
     */
    private fun ayahNumberText(n: Int): String = AyahMarkers.arabicNumber(n)

    /**
     * كلمات السطر بعلامة نهاية الآية جواها رقمها — العلامة جزء من الكلمة المرسومة،
     * فالقياس (`MushafLineView.measure`) و`max_line_w` بيحسبوها من غير أي حساب زيادة.
     * `U+06DD` بيتكتب قبل الأرقام (ده ترتيب Unicode للعلامة)، والخط بيحط الأرقام جوه الدايرة.
     */
    fun lineWordsMarked(r: IntRange): List<String> {
        val out = ArrayList<String>(r.last - r.first + 1)
        for (i in r) {
            val base = wordWithMarks(i)
            val n = ayahEndNumber(i)
            out.add(if (n > 0) base + "\u06DD" + ayahNumberText(n) else base)
        }
        return out
    }

    /** أول كلمة في السورة (١…١١٤). */
    fun surahFirstWord(s: Int): Int {
        val ai = surahFirstAyah.getOrNull(s - 1) ?: return -1
        return ayahStarts.getOrNull(ai) ?: -1
    }

    /**
     * أسطر الصفحة للرسم: أسطر الطبعة زي ما هي، **وقبل أي سطر بتبدأ عنده سورة شريط عنوان**.
     *
     * **مقيس على الملف:** ١١٤ بداية سورة كلها بدايات أسطر، وعدد أسطر الصفحة بيتحدد بعدد
     * بدايات السور فيها:
     * ```
     * ٠ بداية → ١٥ سطر (٥٠٦ صفحة) · ١ بداية → ١٣ (٨٣) · ٢ → ١١ (٨) · ٣ → ٩ (٤)
     * ```
     * يعني الطبعة بتحجز **سطرين** لكل بداية سورة: سطر العنوان وسطر البسملة. فالشريط
     * **مش بياخد من سطور النص** — الصفحة أصلًا ناقصة السطرين دول.
     */
    fun pageLinesWithSurahHeads(page: Int): List<List<String>> {
        val out = ArrayList<List<String>>()
        // ٢٦ ديسمبر ٢٠٢٦ — **البسملة مرتين في صفحة ورش.** في ملفات ورش وقالون والسوسي
        // والدوري `ayah_starts[0] = 4`: البسملة مش محسوبة آية، فهي كلمات ٠..٣ وبتتسحب
        // كسطر نص عادي. والكود كان بيضيف سطر بسملة تاني بعد شريط العنوان لأن
        // firstAyahIsBasmalah(1) بيرجّع false (آية ١ عندهم «الحمد لله» مش البسملة).
        // النتيجة: بسملة بخط الرواية + بسملة تانية تحتها (لقطة ورش).
        // القاعدة: لو السطر اللي فات هو البسملة نفسها، مش بنضيف سطر بسملة تاني.
        var prevWasBasmalah = false
        val bwords = basmalahWords()
        for (r in linesOf(page)) {
            val sn = surahAtWord(r.first)
            if (sn > 0 && r.first == surahFirstWord(sn)) {
                out.add(listOf(AyahMarkers.HEAD + surahNameAr(sn)))
                // البسملة من **نفس الملف**: `words[0..3]` هي بسملة الفاتحة (آية ١)، وهي
                // نفس السلسلة بالحرف اللي المطبوع بيحطها أول ١١٣ سورة. مفيش حرف جديد.
                // ١٩ ديسمبر ٢٠٢٦ — في الفاتحة البسملة **هي الآية الأولى**، فسطر البسملة
                // الزيادة بيكرّرها. الشرط مش «has_basmalah» لوحدها: لازم نتأكد إن أول آية
                // في السورة **مش** هي البسملة نفسها. مقيس من البيانات مش من قايمة أسماء.
                if (surahHasBasmalah.getOrNull(sn - 1) == true && !firstAyahIsBasmalah(sn) &&
                    !prevWasBasmalah) {
                    if (bwords.isNotEmpty()) out.add(listOf(AyahMarkers.BASMALAH + bwords.joinToString(" ")))
                }
            }
            val raw = ArrayList<String>(r.last - r.first + 1)
            for (i in r) if (i in words.indices) raw.add(words[i])
            prevWasBasmalah = bwords.isNotEmpty() && raw == bwords
            out.add(lineWordsMarked(r))
        }
        return out
    }

    /**
     * هل أول آية في السورة هي البسملة نفسها؟ (الفاتحة: آية ١ = البسملة).
     * بيتقاس بمقارنة كلمات أول آية بكلمات البسملة في نفس الملف — مفيش اسم سورة مكتوب هنا.
     */
    fun firstAyahIsBasmalah(sn: Int): Boolean {
        val ai = surahFirstAyah.getOrNull(sn - 1) ?: return false
        val w = surahFirstWord(sn)
        if (w < 0) return false
        val end = if (ai + 1 < ayahStarts.size) ayahStarts[ai + 1] else words.size
        val b = basmalahWords()
        if (b.isEmpty() || end - w != b.size) return false
        for (k in b.indices) if (w + k >= words.size || words[w + k] != b[k]) return false
        return true
    }

    /** كلمات البسملة من الملف (بسملة الفاتحة). فاضية لو الملف ناقص. */
    fun basmalahWords(): List<String> =
        if (words.size >= 4) listOf(words[0], words[1], words[2], words[3]) else emptyList()

    /** نص سطر واحد، والعلامة ملزوقة بالكلمة اللي بعدها (side=after). */
    fun lineText(r: IntRange): String {
        val sb = StringBuilder()
        for (i in r) {
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(wordWithMarks(i))
        }
        return sb.toString()
    }

    companion object {
        private val cache = HashMap<String, Riwayah>()

        // كل الروايات المتاحة في الحزمة (ملفات riwayat/mushaf بصيغة json).
        // ملاحظة: ماينفعش تكتب "mushaf/*.json" جوّه تعليق بلوك — كوتلن بتعشّش تعليقات
        // البلوك، فـ"/*" جوه الـKDoc بتفتح تعليقًا جوّه تعليق ومبيتقفلش، والملف كله يقع.
        fun available(ctx: Context): List<String> = try {
            ctx.assets.list("riwayat/mushaf")?.mapNotNull { it.removeSuffix(".json") }?.sorted() ?: emptyList()
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

        fun load(ctx: Context, id: String): Riwayah? = cache[id] ?: synchronized(cache) {
            cache[id] ?: try {
                val js = JSONObject(
                    ctx.assets.open("riwayat/mushaf/$id.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                )
                val wa = js.getJSONArray("words")
                val words = Array(wa.length()) { wa.getString(it) }
                val ps = toInts(js.getJSONArray("page_starts"))
                // optJSONArray مش getJSONArray: قنبل عندها line_starts = null،
                // والـget كان بيرمي استثناء ويقفل الرواية كلها.
                val ls = js.optJSONArray("line_starts")?.let { toInts(it) } ?: IntArray(0)
                val types = js.optJSONArray("mark_types")
                val sides = ArrayList<String>()
                val signs = ArrayList<String>()
                if (types != null) for (i in 0 until types.length()) {
                    val o = types.optJSONObject(i)
                    sides.add(o?.optString("side") ?: "after")
                    signs.add(o?.optString("sign") ?: "")
                }
                // ١٩ ديسمبر ٢٠٢٦ — العلامات في `marks` (٤٥١٧ علامة) والكلمات مفيهاش ولا علامة،
                // وده مقصود في الملف. فبنفصلها: after بتتلزق بالكلمة، before بتتكتب قبلها.
                val after = HashMap<Int, String>()
                val before = HashMap<Int, String>()
                val ma = js.optJSONArray("marks")
                if (ma != null) for (i in 0 until ma.length()) {
                    val pair = ma.optJSONArray(i) ?: continue
                    val w = pair.optInt(0, -1)
                    val t = pair.optInt(1, -1)
                    if (w < 0 || t < 0) continue
                    val sign = signs.getOrNull(t) ?: continue
                    if (sign.isBlank()) continue
                    if (sides.getOrNull(t) == "before") {
                        if (w < words.size) before[w] = (before[w] ?: "") + sign
                    } else {
                        if (w < words.size) after[w] = (after[w] ?: "") + sign
                    }
                }
                val font = js.optJSONObject("font")?.optString("file")?.takeIf { it.isNotBlank() }
                    ?: "UthmanicHafs-v-3.0.ttf"
                // ١٩ ديسمبر ٢٠٢٦ — بدايات الآيات: منها رقم الآية داخل السورة.
                val ast = js.optJSONArray("ayah_starts")?.let { toInts(it) } ?: IntArray(0)
                val sa = js.optJSONArray("surahs")
                val firsts = if (sa == null) IntArray(0) else IntArray(sa.length()) { i ->
                    sa.optJSONObject(i)?.optInt("first_ayah", -1) ?: -1
                }
                // ١٩ ديسمبر ٢٠٢٦ — رأس الصفحة: اسم السورة وطبيعتها وعدد آياتها + رقم الحزب.
                // كله من `surahs[]` و`hizb_starts`، مفيش حاجة مكتوبة بالإيد.
                val sn = sa?.length() ?: 0
                val names = Array(sn) { "" }
                val rev = Array(sn) { "" }
                val cnt = IntArray(sn)
                for (i in 0 until sn) {
                    val o = sa?.optJSONObject(i) ?: continue
                    names[i] = o.optString("name_ar", "")
                    rev[i] = o.optString("revelation", "")
                    cnt[i] = o.optInt("ayah_count", 0)
                }
                val hz = js.optJSONArray("hizb_starts")?.let { toInts(it) } ?: IntArray(0)
                val basm = BooleanArray(sn) { i -> sa?.optJSONObject(i)?.optBoolean("has_basmalah", true) ?: true }
                Riwayah(id, font, words, ps, ls, after, before, ast, firsts, names, rev, cnt, hz, basm, ps.size)
                    .also { cache[id] = it }
            } catch (e: Throwable) { CrashGuard.log(e); null }
        }

        private fun toInts(a: JSONArray): IntArray = IntArray(a.length()) { a.optInt(it) }
    }
}

/**
 * منطق علامة نهاية الآية كدالة **نقية** — من غير `Context`، فبيتختبر من `app/src/test`
 * على نفس ملف الرواية. الحساب كله من بيانات الرواية: `ayah_starts` و`surahs[].first_ayah`.
 */
object AyahMarkers {

    /** أول حرف في سطر عنوان سورة — بيفرّقه عن سطر نص عادي. */
    const val HEAD = '\u0001'

    fun isSurahHead(line: List<String>): Boolean =
        line.size == 1 && line[0].isNotEmpty() && line[0][0] == HEAD

    /** أول حرف في سطر البسملة اللي بيتحط تحت شريط عنوان السورة. */
    const val BASMALAH = '\u0002'

    fun isBasmalah(line: List<String>): Boolean =
        line.size == 1 && line[0].isNotEmpty() && line[0][0] == BASMALAH

    /** سطر عنوان أو بسملة: مش سطر نص، بيتحسب في الـfit بنسبة من ارتفاع السطر. */
    fun isDecorative(line: List<String>): Boolean = isSurahHead(line) || isBasmalah(line)

    /**
     * آخر مؤشر ≤ `wordIndex` في مصفوفة بدايات مرتبة. منها رقم الجزء والحزب والسورة:
     * المصفوفة بتقول بداية كل وحدة، ورقم الوحدة = موضعها + ١.
     */
    /**
     * رقم السورة اللي فيها الكلمة: كلمة ← آية (`ayahStarts`) ← سورة (`surahFirstAyah`).
     * المصفوفتين بمقياسين مختلفين، وخلطهم بيدّي رقم سورة غلط من غير أي خطأ.
     */
    fun surahOfWord(ayahStarts: IntArray, surahFirstAyah: IntArray, wordIndex: Int): Int =
        indexAtOrBefore(surahFirstAyah, indexAtOrBefore(ayahStarts, wordIndex)) + 1

    fun indexAtOrBefore(starts: IntArray, wordIndex: Int): Int {
        if (starts.isEmpty()) return -1
        var lo = 0
        var hi = starts.size - 1
        var ans = 0
        while (lo <= hi) {
            val m = (lo + hi) / 2
            if (starts[m] <= wordIndex) { ans = m; lo = m + 1 } else hi = m - 1
        }
        return ans
    }

    /**
     * رقم الآية بالأرقام العربية الهندية (٠١٢٣٤٥٦٧٨٩) — جوه علامة الآية بس.
     * الترتيب: '0' → U+0660 (٠)، '1' → U+0661 (١) … '9' → U+0669 (٩).
     * ١٠ → «١٠» · ٧ → «٧» · ١١٤ → «١١٤». أي حرف مش رقم بيتساب زي ما هو.
     */
    fun arabicNumber(n: Int): String {
        val s = n.toString()
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in '0'..'9') (0x0660 + (c - '0')).toChar() else c)
        return sb.toString()
    }

    /**
     * رقم الآية **داخل السورة** لو [wordIndex] هو آخر كلمة في آية، وإلا ٠.
     * الرقم مش متخمَّن: بيتحسب من مواضع بدايات الآيات، وعدد الآيات الكلي بيتحقق منه في
     * `AyahMarkersTest` (٦٢٣٦ علامة في المصحف كله).
     */
    fun numberEndingAt(ayahStarts: IntArray, surahFirstAyah: IntArray, wordCount: Int, wordIndex: Int): Int {
        if (ayahStarts.isEmpty() || surahFirstAyah.isEmpty()) return 0
        var lo = 0
        var hi = ayahStarts.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (ayahStarts[mid] <= wordIndex) lo = mid else hi = mid - 1
        }
        if (ayahStarts[lo] > wordIndex) return 0
        val end = if (lo + 1 < ayahStarts.size) ayahStarts[lo + 1] - 1 else wordCount - 1
        if (wordIndex != end) return 0
        var a = 0
        var b = surahFirstAyah.size - 1
        while (a < b) {
            val mid = (a + b + 1) / 2
            if (surahFirstAyah[mid] <= lo) a = mid else b = mid - 1
        }
        return lo - surahFirstAyah[a] + 1
    }
}
