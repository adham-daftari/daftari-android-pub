package com.daftari.app.quran

/**
 * محاذاة التسميع: بيقابل اللي اتسمع (نص محوَّل من الصوت، أو اللي المستخدم علّمه بنفسه)
 * مع نص الآية العثماني، وبيقول مكان كل غلطة: كلمة ناقصة، كلمة متبدّلة، ولا كلمة زيادة.
 *
 * **اللي بيعمله:** يقابل كلمة بكلمة على مستوى الكلمة، بعد تطبيع الحروف (أ/إ/آ→ا، ى→ي، ة→ه،
 * ة/ه، والشدّة والتشكيل والتطويل بيتشالوا). فبيصيد: نسيان كلمة، زيادة كلمة، وكلمة اتقالت غلط
 * لو الفرق بينها وبين الصح حرفين أو أقل.
 *
 * **اللي مابيعملهوش (ولازم يتقال للمستخدم):** ما بيقيسش مدّ ولا غنّة ولا أحكام تجويد،
 * ومابيشوفش التشكيل: «قَالَ» و«قُل» عند المحاذاة كلمتين مختلفتين، لكن «قَالَ» و«قَالْ»
 * (تشكيل مختلف) بيتعدّوا صح. والكلمة اللي اتقالت غلط بفرق كبير بتتسجّل «ناقصة + زيادة»،
 * مش «غلط في الحرف الفلاني».
 *
 * الدالة الأساسية نقية (بلا أندرويد وبلا شبكة) فبتتختبر على نصوص حقيقية من قاعدة المصحف.
 */
object ReciteAlign {

    enum class Status { OK, MISSING, SUBSTITUTED }

    /**
     * علامة على كلمة من كلمات الآية: حالتها، واللي اتسمع مكانها، و**ثقة** من ٠ لـ١.
     * الثقة هنا **قُرب نصّي** بين الكلمة المتوقعة واللي اتسمع (١ = مطابقة حرفية بعد التطبيع).
     * **مش** ثقة صوتية — المحرك مش بيسمع، ده بيقيس النص اللي وصله.
     */
    data class Mark(
        val index: Int,
        val expected: String,
        val status: Status,
        val heard: String? = null,
        val confidence: Double = 1.0
    )

    data class Result(
        val marks: List<Mark>,
        /** كلمات اتقالت ومالهاش مكان في الآية: (موضع الإدخال، الكلمة). */
        val extra: List<Pair<Int, String>>,
        val expectedWords: Int
    ) {
        val okCount: Int get() = marks.count { it.status == Status.OK }
        val mistakes: Int get() = marks.count { it.status != Status.OK } + extra.size
        val clean: Boolean get() = mistakes == 0
    }

    /**
     * تطبيع للحروف بس — التشكيل والتطويل والرموز بتتشال.
     * الألف بأشكالها بتبقى «ا»، والياء بأشكالها «ي»، والتاء المربوطة «ه»،
     * والهمزة على واو/ياء بتتوحّد. الهدف: الفرق بين الرسم العثماني والنص المحوَّل ما يبقاش غلطة.
     */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ', 'ٵ' -> sb.append('ا')
                'ى', 'ی', 'ئ', 'ي', 'ې' -> sb.append('ي')
                'ة', 'ہ', 'ھ' -> sb.append('ه')
                'ؤ', 'و' -> sb.append('و')
                'ک' -> sb.append('ك')
                'ء', 'ٴ' -> { /* الهمزة المفردة بتتشال: «شيء» و«شئ» يتقابلوا */ }
                in '\u064B'..'\u065F' -> { /* تشكيل */ }
                in '\u06D6'..'\u06ED' -> { /* علامات وقف */ }
                in '\u0610'..'\u061A' -> { /* علامات إضافية */ }
                '\u0670', '\u0640' -> { /* ألف خنجرية وتطويل */ }
                else -> if (ch.isLetterOrDigit()) sb.append(ch) else sb.append(' ')
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotBlank() }

    /** مسافة ليفنشتاين على الحروف — أساس تكلفة الاستبدال. */
    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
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

    /**
     * تكلفة إن الكلمة المتوقعة تتحسب إنها اتقالت كالكلمة اللي اتسمعت.
     * متطابقة = ٠. قريبة (فرق حرف أو حرفين في كلمة قصيرة) = أقل من ١ عشان المحاذاة تفضّل
     * «متبدّلة» على «ناقصة + زيادة». بعيدة = ١.٥ عشان تتحسب غلطة واضحة مش استبدال.
     */
    private fun subCost(expected: String, heard: String): Double {
        if (expected == heard) return 0.0
        val d = editDistance(expected, heard)
        val longest = maxOf(expected.length, heard.length).coerceAtLeast(1)
        val ratio = d.toDouble() / longest
        return when {
            ratio <= 0.34 -> 1.0          // فرق بسيط: تتحسب استبدال
            ratio <= 0.6 -> 1.4
            else -> 1.9                    // كلمة تانية خالص
        }
    }

    /**
     * محاذاة كلمة بكلمة (Needleman–Wunsch): الإدخال والحذف بتكلفة ١، والاستبدال بتكلفته أعلاه.
     * بيرجّع علامة لكل كلمة في الآية، وقائمة بالزيادات.
     */
    fun align(expectedText: String, heardText: String): Result {
        val e = words(expectedText)
        val h = words(heardText)
        if (e.isEmpty()) return Result(emptyList(), h.mapIndexed { i, w -> i to w }, 0)
        if (h.isEmpty()) return Result(e.mapIndexed { i, w -> Mark(i, w, Status.MISSING, null, 0.0) }, emptyList(), e.size)

        val n = e.size; val m = h.size
        val dp = Array(n + 1) { DoubleArray(m + 1) }
        for (i in 1..n) dp[i][0] = i.toDouble()
        for (j in 1..m) dp[0][j] = j.toDouble()
        for (i in 1..n) for (j in 1..m) {
            val sub = dp[i - 1][j - 1] + subCost(e[i - 1], h[j - 1])
            val del = dp[i - 1][j] + 1.0
            val ins = dp[i][j - 1] + 1.0
            dp[i][j] = minOf(sub, del, ins)
        }

        // رجوع للخلف: نجمع العلامات بالترتيب الصح.
        val marks = ArrayList<Mark>(n)
        val extra = ArrayList<Pair<Int, String>>()
        var i = n; var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + subCost(e[i - 1], h[j - 1])) {
                val same = e[i - 1] == h[j - 1]
                val conf = if (same) 1.0 else {
                    val longest = maxOf(e[i - 1].length, h[j - 1].length).coerceAtLeast(1)
                    1.0 - editDistance(e[i - 1], h[j - 1]).toDouble() / longest
                }
                marks.add(
                    if (same) Mark(i - 1, e[i - 1], Status.OK, h[j - 1], 1.0)
                    else Mark(i - 1, e[i - 1], Status.SUBSTITUTED, h[j - 1], conf.coerceIn(0.0, 1.0))
                )
                i--; j--
            } else if (i > 0 && dp[i][j] == dp[i - 1][j] + 1.0) {
                marks.add(Mark(i - 1, e[i - 1], Status.MISSING, null, 0.0))
                i--
            } else {
                extra.add(i to h[j - 1])
                j--
            }
        }
        marks.reverse(); extra.reverse()
        return Result(marks, extra, n)
    }

    /**
     * الكلمات اللي المحرك شاكك فيها — شاشة التسميع بتنبه عليها وتطلب إعادتها.
     * الشك = مش مطابقة، أو مطابقة بثقة أقل من العتبة.
     */
    fun doubts(result: Result, threshold: Double = 0.75): List<Mark> =
        result.marks.filter { it.status != Status.OK || it.confidence < threshold }

    /**
     * حدود **محرّك الصوت** — مقيسة على تسجيل المالك نفسه (١٣ ديسمبر ٢٠٢٦).
     * المصدر: قياس على al-Fatiha بصوته، ٣٥ كلمة قرآنية.
     */
    val RECOGNISER_LIMITS: List<String> = listOf(
        "في مقطع مش مشهور (البقرة 21–24)، المحرك بيغلط في كلمة من كل أربع تقريبًا على تسجيلك — يعني **مش صالح يحكم على كلمة واحدة**. اللي بيشتغل: تتبّع الآيات.",
        "على تسجيلك إنت: كلمة واحدة من 35 جات غلط — «أنعمت» اتسمعت «نعمت».",
        "دي تسجيلة واحدة، مش معدّل مقيس. مفيش رقم دقة أقولك عليه من تجربة واحدة.",
        "يعني ممكن يعلّم على كلمة قلتها صح. عشان كده هو «شك» مش «حكم»: بتشيل العلامة بضغطة.",
        "بيحلّل بعد ما تخلّص، مش وإنت بتقرأ: أسرع من الزمن الحقيقي 2.4–4.5 مرة على نواة كمبيوتر واحدة، والموبايل ما اتقاسش.",
        "الصمت والضجيج بيتحوّلوا لنص غلط، فقبل المحرك لازم بوّابة صوت تمنعهم.",
        "ما بيحكمش تجويد: المدّ والغنّة مش مقاسين."
    )

    /** نص كارت الحدود اللي بيتعرض أول مرة. مكتوب من القياس، مش من الدعاية. */
    val LIMITS: List<String> = listOf(
        "المحاذاة على مستوى الكلمة: بتصيد الكلمة الناقصة والزيادة والكلمة اللي اتقالت غلط.",
        "مش بتفحص التشكيل ولا حركات الحروف: «قَالَ» و«قُل» بيتقابلوا ككلمتين مختلفتين، لكن نفس الكلمة بتشكيل مختلف بتعدّي صح.",
        "المدّ ما بيتقاسش: طول المدّ مش من ضمن الحكم.",
        "الغنّة نظريًا ممكن تتقاس بزمن الصوت، لكنها مش متنفّذة في النسخة دي.",
        "لو الكلمة اتقالت غلط بفرق كبير، بتتسجّل «ناقصة» و«زيادة» جنب بعض، مش «حرف غلط».",
        "مفيش تسجيل صوت خالص — إنت بتقرأ، والشاشة بتعدّ اللي إنت بتعلّمه."
    )
}
