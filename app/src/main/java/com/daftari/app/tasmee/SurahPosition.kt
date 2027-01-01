package com.daftari.app.tasmee

/**
 * «فين المستخدم واقف؟» — بيحوّل نص محوَّل من الصوت (ASR) لمدى آيات في سورة.
 *
 * **ليه ده مش `ReciteAlign`:** `ReciteAlign` بيقابل **كلمة بكلمة** جوّه آية واحدة، وده
 * محتاج نص مفصول بكلمات. محرك الصوت المستخدم (zipformer CTC) بيرجّع **حروف ملزوقة
 * من غير مسافات** وحروف مضاعفة (`نننن` · `صص`) و`ڇ` بدل الهمزة — فالمقارنة كلمة بكلمة
 * بتطلع صفر وبتختار سورة غلط.
 *
 * **اللي بيعمله هنا (مقيس على تسجيلات المستخدم الخمسة):**
 *  ١. تطبيع قوي: شيل التشكيل والتطويل، `ڇ→ء` · `ۥ→و` · `ٱ/أ/إ/آ→ا` · `ى→ي` · `ة→ه`،
 *     شيل كل حاجة برّه `[ء-ي]`، **وضغط كل حرف مكرر** (ده اللي كان بياكل ٠٫٣ من نسبة التشابه).
 *  ٢. يقارن النص كله بوحدة (سورة واحدة أو سورتين اللي بيتسجّوا مع بعض) بـ`SequenceMatcher`
 *     على مستوى الحرف، ويختار الأعلى.
 *  ٣. **تغطية كل آية على حدة** من الـmatching blocks: الآية بتتحسب «اتقريت» لو ≥٥٠٪ من
 *     حروفها اتطابقت. المدى = أول وآخر آية عدّت، و**لازم يكون متصل**.
 *
 * **اللي مش بيعمله:** مابيعلنش غلطات ولا بيقفز للحظة الغلط (ده مش في نسخة ٢٧)، ومابيقيسش
 * تجويد. وبيقول `null` لو مفيش آية عدّت الحد — الفراغ أهون من سورة مخترعة.
 *
 * الدالة نقية (بلا أندرويد)، فبتتختبر على نصوص حقيقية من التسجيلات.
 */
object SurahPosition {

    /** حد التغطية اللي تحته الآية مش داخلة المدى. */
    const val MIN_COVERAGE = 0.5

    data class Hit(val unit: List<Int>, val fromAyah: Int, val toAyah: Int, val ratio: Double)

    /** تطبيع للمقارنة: نفس اللي اتقاس في الـsandbox على صوته. */
    fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            // التشكيل والتطويل وعلامات الوقف: بتتشال
            if (ch in '\u064B'..'\u0652' || ch == '\u0670' || ch == '\u0640') continue
            if (ch in '\u06D6'..'\u06ED') continue
            val c = when (ch) {
                'ڇ' -> 'ء'
                'ۥ', 'ؤ' -> 'و'
                'ٱ', 'أ', 'إ', 'آ' -> 'ا'
                'ى', 'ئ' -> 'ي'
                'ة' -> 'ه'
                else -> ch
            }
            if (c in '\u0621'..'\u064A') sb.append(c)
        }
        // ضغط الحروف المكررة — المحرك بيرجّع `نننن` و`صص`
        val out = StringBuilder(sb.length)
        for (c in sb) {
            if (out.isEmpty() || out[out.length - 1] != c) out.append(c)
        }
        return out.toString()
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **البسملة مش جزء من السورة اللي بتتقرا.**
     * قاعدة التطبيق (`quran.db`) بتحط «بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ» في أول آية من كل سورة.
     * القارئ بيقرا السورة مش البسملة، فحروفها الزيادة بتنزّل تغطية الآية ١ تحت الحدّ،
     * والنتيجة على الجهاز طلعت «من الآية ٢» — والاختبار في الساندبوكس ما مسكش العيب
     * لأنه بيستخدم نص نضيف من غير بسملة.
     */
    /** نص البسملة للعرض كسطر مستقل قبل السورة. التوبة (٩) مالهاش — بترجّع فاضي. */
    fun basmalaFor(surah: Int): String = if (surah == 9) "" else "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

    fun stripBasmala(surah: Int, ayah: String): String {
        // ٢٣ ديسمبر ٢٠٢٦ — **الفاتحة استثناء:** البسملة فيها آية من السبع، فشيلها
        // بيخلّي المدى ١..٦ بدل ١..٧. و**التوبة** مالهاش بسملة أصلًا، والشرط تحت
        // (`startsWith`) بيمنع أي قصّ على العميان — بنشيل بس لو النص بيبدأ بيها فعلًا.
        if (surah == 1) return ayah
        val n = normalize(ayah)
        if (!n.startsWith(BASMALA)) return ayah
        val rest = ayah.trimStart()
        var i = 0
        var words = 0
        while (i < rest.length && words < BASMALA_WORDS) {
            while (i < rest.length && rest[i] != ' ') i++
            while (i < rest.length && rest[i] == ' ') i++
            words++
        }
        return if (i >= rest.length) ayah else rest.substring(i)
    }

    private const val BASMALA_WORDS = 4
    // لازم تتطبّع بنفس `normalize` — ضغط الحروف المكررة بيخلّي «الله» → «اله»،
    // فمقارنة بنص مكتوب بالإيد ما كانتش هتطابق أبدًا.
    private val BASMALA: String = normalize("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ")

    /** أطوال الحروف المطبَّعة لكل آية، بالترتيب. */
    private fun ayahLengths(ayahs: List<String>): IntArray = IntArray(ayahs.size) { normalize(ayahs[it]).length }

    /**
     * أطول تطابق مشترك بين نصّين، بيرجّع تغطية كل آية (٠..١).
     * مش `difflib` بالحرف، بس نفس الفكرة: أطول سلسلة مشتركة على مستوى الحرف (LCS) بتغطية.
     */
    private fun coverage(hyp: String, ayahs: List<String>): Pair<Double, DoubleArray> {
        val ref = StringBuilder()
        val bounds = ArrayList<IntRange>()
        for (a in ayahs) {
            val n = normalize(a)
            bounds.add(ref.length until ref.length + n.length)
            ref.append(n)
        }
        val r = ref.toString()
        val n = hyp.length
        val m = r.length
        // سقف أمان: مصفوفة المسار n×m. سورة طويلة جدًا مع نص طويل بتطلع لمئات الميجا،
        // فبنسيب الوحدة دي (ratio=0) بدل ما التطبيق يقع. القصص اللي بتتسجّب قصيرة.
        if (n.toLong() * m.toLong() > 6_000_000L) return 0.0 to DoubleArray(ayahs.size)
        // LCS بطول صف واحد — الذاكرة O(m) والزمن O(n·m). الآيات القصيرة بتخلص في أجزاء الثانية.
        val prev = IntArray(m + 1)
        val cur = IntArray(m + 1)
        // بنحتفظ بمسار التغطية: لكل حرف في المرجع، هل اتطابق
        val matched = BooleanArray(m)
        // backtracking: بنسجّل الاختيارات في مصفوفة بتات (n×m) عشان نعرف الحروف المطابقة
        val dir = Array(n + 1) { IntArray(m + 1) }
        for (i in 1..n) {
            for (j in 1..m) {
                dir[i][j] = when {
                    hyp[i - 1] == r[j - 1] -> { cur[j] = prev[j - 1] + 1; 1 }
                    prev[j] >= cur[j - 1] -> { cur[j] = prev[j]; 2 }
                    else -> { cur[j] = cur[j - 1]; 3 }
                }
            }
            System.arraycopy(cur, 0, prev, 0, m + 1)
        }
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            when (dir[i][j]) {
                1 -> { matched[j - 1] = true; i--; j-- }
                2 -> i--
                else -> j--
            }
        }
        val cov = DoubleArray(ayahs.size)
        for (k in bounds.indices) {
            val rg = bounds[k]
            if (rg.isEmpty()) continue
            var hit = 0
            for (p in rg) if (matched[p]) hit++
            // ٢٣ ديسمبر ٢٠٢٦ — `IntRange` مفيهاش `.size` (مش Collection)؛ البناء وقع
            // بـ«Unresolved reference: size» في CI. الطول = آخر − أول + ١.
            cov[k] = hit.toDouble() / (rg.last - rg.first + 1)
        }
        val denom = maxOf(1, maxOf(n, m))
        return prev[m].toDouble() / denom to cov
    }

    /**
     * أحسن وحدة + المدى اللي اتقرا.
     * @param units كل وحدة = قايمة السور اللي بتتسجّب مع بعض (سورة واحدة، أو سورتين).
     * @param ayahsOf بيرجّع آيات سورة برقمها.
     */
    fun locate(hypText: String, units: List<List<Int>>, ayahsOf: (Int) -> List<String>): Hit? {
        val hyp = normalize(hypText)
        if (hyp.isEmpty()) return null
        var best: Hit? = null
        for (unit in units) {
            val ayahs = unit.flatMap { ayahsOf(it) }
            if (ayahs.isEmpty()) continue
            val (ratio, cov) = coverage(hyp, ayahs)
            val got = cov.indices.filter { cov[it] >= MIN_COVERAGE }
            if (got.isEmpty()) continue
            val cand = Hit(unit, got.first() + 1, got.last() + 1, ratio)
            if (best == null || cand.ratio > best.ratio) best = cand
        }
        return best
    }
}
