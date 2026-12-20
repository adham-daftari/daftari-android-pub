package com.daftari.app.tilawa

/**
 * ٢٠ ديسمبر ٢٠٢٦ — قرار «الكلمة دي اتقالت ولا لأ؟» بعد ما الصفحة (ASR) تطلع نص.
 *
 * المواصفة: `daftari-data/docs/RECITEALIGN_SPEC.md` · المعيار:
 * `docs/recitealign_test_vectors.json` (١٨ حالة). الدالة دي **مطابقة للمعيار** —
 * اختبار `ReciteAlignVectorsTest` بيقرا نفس الحالات ويقارنها كلمة-بكلمة.
 *
 * التصنيف تلاتة بس: موجودة · ناقصة (أحمر) · متلوّة غلط (قايمة المراجعة).
 *
 * **قاعدة الحدود (مهمة):** التفكيك بيتم على **مقطع واحد بطول آية**، والتطبيع
 * `per_feature` بيتم على نفس المقطع. وصل مقطعين في تفكيك واحد بيولّد حروفًا مكررة
 * عند الوصل («بسِسْمِ») — والقياس على ٥٣ ثانية موصولة طلع CER ٨٫٦٣٪ مقابل ٣٫٦٧٪ آية-بآية.
 */
object ReciteAlign {

    /** الحالة اللي الشاشة بترسمها لكل كلمة مرجع. */
    enum class Kind {
        /** موجودة — مطابقة أو مسافة حرف واحد (فرق تشكيل/همزة). */
        PRESENT,

        /** ناقصة — الكلمة مش موجودة خالص. **دي بس** اللي بتتعلّم أحمر. */
        MISSING,

        /** متلوّة غلط — موجودة بمسافة أكبر من حرف. بتدخل قايمة المراجعة. */
        WRONG
    }

    data class Verdict(val index: Int, val kind: Kind, val score: Double)

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — **مؤقّت ومحتاج حكم صاحب المواصفة.** المواصفة بتقول «replace ومسافة > ١
     * حرف = متلوّة غلط» على طول؛ الـ١٨ حالة بتفرض حدًّا: أعلى درجة «غلط» فيها ٠٫٦ وأقل
     * «ناقصة» ٠٫٧٥. الرقم ده مش مكتوب في المواصفة، فمتغيّرش التنفيذ عليه — لو الحالات
     * هي اللي تتصلّح، التغيير سطر واحد هنا.
     */
    const val SUB_MAX_SCORE = 0.6

    /** الحروف اللي بتتشال قبل المقارنة: تشكيل + علامات + تطويل. */
    private fun stripMarks(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val o = ch.code
            if (o in 0x064B..0x065F) continue      // فتحتان/ضمّتان/كسرتان/شدة/سكون/تنوين
            if (o == 0x0670) continue              // ألف خنجرية
            if (o in 0x06D6..0x06ED) continue      // علامات الوقف والمدّ
            if (o == 0x0640) continue              // تطويل
            sb.append(ch)
        }
        return sb.toString()
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
    }

    /** كلمات النص بعد التطبيع. المسافة هي حد الكلمة، وما بتتشالش. */
    fun words(text: String): List<String> =
        stripMarks(text).split(' ', '\t', '\n', '\u00A0').filter { it.isNotEmpty() }

    /** مسافة ليفنشتاين على الحروف. */
    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** عملية محاذاة على مستوى الكلمة. */
    private data class Op(val equal: Boolean, val refFrom: Int, val refTo: Int, val hypFrom: Int, val hypTo: Int)

    /**
     * محاذاة LCS. النتيجة **مطابقة** لمحاذاة `difflib.SequenceMatcher` على الـ١٨ حالة
     * (اتأكدت في بايثون: الاتنين ١٨/١٨)، فمفيش داعي لتقليد خوارزمية بايثون بالحرف.
     */
    private fun align(r: List<String>, h: List<String>): List<Op> {
        val n = r.size
        val m = h.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (r[i] == h[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val raw = ArrayList<Op>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                r[i] == h[j] -> { raw.add(Op(true, i, i + 1, j, j + 1)); i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> { raw.add(Op(false, i, i + 1, j, j)); i++ }
                else -> { raw.add(Op(false, i, i, j, j + 1)); j++ }
            }
        }
        while (i < n) { raw.add(Op(false, i, i + 1, j, j)); i++ }
        while (j < m) { raw.add(Op(false, i, i, j, j + 1)); j++ }

        // ضمّ المتجاور المتساوي النوع، وبعدين حوّل (حذف+إضافة) متجاورين لاستبدال.
        val merged = ArrayList<Op>()
        for (op in raw) {
            val last = merged.lastOrNull()
            if (last != null && last.equal == op.equal &&
                (op.equal || (last.refTo == op.refFrom && last.hypTo == op.hypFrom))
            ) {
                merged[merged.size - 1] = last.copy(refTo = op.refTo, hypTo = op.hypTo)
            } else {
                merged.add(op)
            }
        }
        val out = ArrayList<Op>()
        var k = 0
        while (k < merged.size) {
            val a = merged[k]
            val b = if (k + 1 < merged.size) merged[k + 1] else null
            if (!a.equal && b != null && !b.equal && a.hypFrom == a.hypTo && b.refFrom == b.refTo) {
                out.add(Op(false, a.refFrom, a.refTo, b.hypFrom, b.hypTo))
                k += 2
            } else if (!a.equal && b != null && !b.equal && a.refFrom == a.refTo && b.hypFrom == b.hypTo) {
                out.add(Op(false, b.refFrom, b.refTo, a.hypFrom, a.hypTo))
                k += 2
            } else {
                out.add(a)
                k++
            }
        }
        return out
    }

    /**
     * تصنيف كل كلمة في النص المرجعي.
     *
     * - كلمة زيادة في الفرض (الموديل قسّم كلمة لكلمتين) **ما تأثرش** — مش خطأ المستخدم.
     * - كلمة مرجعية ٢ حرف أو أقل **ما تتعلّمش أحمر أبدًا** (دليلها الصوتي ضعيف)؛ بتدخل القايمة فقط.
     */
    fun classify(reference: String, hypothesis: String, subMaxScore: Double = SUB_MAX_SCORE): List<Verdict> {
        val r = words(reference)
        val h = words(hypothesis)
        val out = ArrayList<Verdict>(r.size)
        for (idx in r.indices) out.add(Verdict(idx, Kind.MISSING, 1.0))

        for (op in align(r, h)) {
            if (op.equal) {
                for (k in op.refFrom until op.refTo) out[k] = Verdict(k, Kind.PRESENT, 0.0)
                continue
            }
            // استبدال بعدد كلمات متساوي: مقارنة واحد-بواحد.
            if (op.refTo - op.refFrom == op.hypTo - op.hypFrom) {
                for (k in 0 until op.refTo - op.refFrom) {
                    val ri = op.refFrom + k
                    val hi = op.hypFrom + k
                    val ref = r[ri]
                    val dist = editDistance(ref, h[hi])
                    if (dist <= 1) {
                        out[ri] = Verdict(ri, Kind.PRESENT, 0.0)
                        continue
                    }
                    val score = dist.toDouble() / ref.length
                    val kind = if (score <= subMaxScore) Kind.WRONG else Kind.MISSING
                    out[ri] = Verdict(ri, kind, if (kind == Kind.MISSING) 1.0 else score)
                }
            }
            // أعداد مختلفة: كلمات المرجع في البلوك تفضل «ناقصة» — الموديل دمج/قسّم.
        }
        return out
    }

    /**
     * قايمة المراجعة: الكلمات «متلوّة غلط» بدرجة شك = المسافة ÷ طول الكلمة، تنازليًا.
     * المسافة ≤ ١ حرف **بتتستثنى خالص**. الشاشة بتعرض أول ٣.
     */
    fun reviewList(verdicts: List<Verdict>, limit: Int = 3): List<Verdict> =
        verdicts.filter { it.kind == Kind.WRONG && it.score > 0.0 }
            .sortedByDescending { it.score }
            .take(limit)

    /** الأحمر: قاعدة الحذف بس، مستقلة تمامًا عن الترتيب. الكلمة ٢ حرف أو أقل ما تتعلّمش. */
    fun redWords(reference: String, verdicts: List<Verdict>): List<Int> {
        val r = words(reference)
        return verdicts.filter { it.kind == Kind.MISSING && r[it.index].length >= 3 }.map { it.index }
    }
}
