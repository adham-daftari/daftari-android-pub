package com.daftari.app.tasmee

import com.daftari.app.quran.ReciteAlign

/**
 * كاشف الشك في التسميع: **كشفين منفصلين**، والاتنين بيوصلوا للمستخدم.
 *
 *  ١) **فرق النص** ([ReciteAlign]): الكلمة مش موجودة أو اتقالت كلمة تانية.
 *     ده اللي بيصيد الكلمة المحذوفة — اتقاس إن المحرك ما بيطلعش توكن لها خالص، فالدرجة تفضل عالية.
 *  ٢) **درجة الثقة** لكل كلمة: الكلمة اللي اتطلعت بثقة واطية — ده اللي بيبان لما الكلمة تكون متشوّهة.
 *
 * **ليه مفيش رقم ثابت:** جرّبنا عتبة مطلقة (٠.٧٠) وفشلت بين المتحدثين. على تسجيل المالك من
 * الموبايل أقل توكن ٠.٤١٨، وعلى تسجيل استوديو للقارئ أقل توكن ٠.٥٥٧، والوسيط في الاتنين ~٠.٩٩.
 * عتبة واطية تنبّه على تسميعه السليم، وعتبة عالية تسيب غلطاته. **متُرجّعش الرقم المطلق.**
 * فالحكم بقى **نسبة من توزيع الجلسة نفسها** ([sessionCut]) — كل تسجيل بيتقاس على حالته.
 *
 * **وده شك مش حكم:** كل علامة بتتشال بضغطة، والكارت بيقول إنه ممكن يغلط في الاتجاهين.
 */
object TasmeeDetector {

    /** الكشفين منفصلين — كل واحد بيظهر لوحده، ومش شرط الاتنين مع بعض. */
    enum class Kind { TEXT_DIFF, LOW_SCORE }

    data class Doubt(
        val index: Int,
        val expected: String,
        val heard: String?,
        val status: ReciteAlign.Status,
        /** درجة الكلمة من الجلسة (مجمّعة على الكلمة، مش على التوكن)، أو null لو مش متاحة. */
        val score: Double?,
        val kinds: Set<Kind>
    )

    /**
     * تجميع درجات التوكنات على الكلمة: النموذج بيقسّم الكلمة قطع، وأقل قطعة **مش** ثقة الكلمة.
     * بناخد متوسط القطع كتقدير للكلمة.
     */
    fun wordScore(pieceScores: List<Double>): Double? =
        if (pieceScores.isEmpty()) null else pieceScores.average()

    /**
     * حد الشك للجلسة: **نسبة من وسيط الجلسة نفسها**.
     * 0.80 معناه: الكلمة اللي درجتها أقل من ٨٠٪ من وسيط درجات نفس التسجيل تستاهل نظرة.
     * الوسيط (مش المتوسط) عشان كلمة وحشة واحدة ما تسحبش الحد معاها.
     */
    const val SESSION_FRACTION = 0.80

    /**
     * قواعد الحكم على السقط — **العتبات كلها هنا، ومفيش رقم سحري في أي مكان تاني**.
     *
     *  ١) **قاعدة النص**: كلمة مرجعية مالهاش كلمة متحاذية = سقط.
     *  ٢) **قاعدة التغطية**: [COVERAGE_RUN_MIN] كلمات ناقصة متتالية أو أكتر = فشل تغطية، مش سقط.
     *     السبب: قارئ ما بيسيبش أربع كلمات ويكمّل تمام؛ الشكل ده معناه إن المحرك ما طلّعش حاجة.
     *  ٣) **قاعدة البداية**: الكلمات المرجعية اللي قبل أول توكن طلّعه المحرك **مش محكومة** —
     *     لا سقط ولا صح. الفرق قبل أول توكن فجوة تغطية، والفجوة مش دليل على سقط.
     *     متعرّفة من مخرَج المحرك نفسه، مش من عدد كلمات ولا مدة، فمش ممكن تتظبط على تسجيل.
     *
     * **قاعدة الطاقة مرفوضة بقياس**: صادت واحدة زيادة وكلّفت ٤ إنذارات كاذبة. متُرجّعش.
     */
    const val COVERAGE_RUN_MIN = 3

    enum class Verdict { CLEAN, SKIP, COVERAGE_FAILURE, UNJUDGED }

    /**
     * حكم لكل كلمة مرجعية بالترتيب.
     * [ReciteAlign.Mark.heard] مختلف عن null معناه إن الكلمة اتقابلت بكلمة من المحرك.
     */
    fun verdicts(expected: String, heard: String): List<Verdict> {
        val marks = ReciteAlign.align(expected, heard).marks
        val out = MutableList(marks.size) { Verdict.CLEAN }
        // قاعدة البداية: أول كلمة مرجعية اتقابلت بكلمة من المحرك بتحدّد نهاية المنطقة غير المحكومة.
        val firstAligned = marks.indexOfFirst { it.heard != null }
        for (m in marks) {
            if (m.status == ReciteAlign.Status.MISSING) out[m.index] = Verdict.SKIP
            if (firstAligned >= 0 && m.index < firstAligned) out[m.index] = Verdict.UNJUDGED
        }
        // قاعدة التغطية: تجميع الناقص المتتالي.
        var i = 0
        while (i < out.size) {
            if (out[i] != Verdict.SKIP) { i++; continue }
            var j = i
            while (j < out.size && out[j] == Verdict.SKIP) j++
            if (j - i >= COVERAGE_RUN_MIN) for (k in i until j) out[k] = Verdict.COVERAGE_FAILURE
            i = j
        }
        return out
    }

    /** اللي بيتعرض للقارئ كغلط: السقط المفرد بس. */
    fun skips(expected: String, heard: String): List<Pair<Int, String>> {
        val marks = ReciteAlign.align(expected, heard).marks
        val v = verdicts(expected, heard)
        return marks.filter { v.getOrNull(it.index) == Verdict.SKIP }.map { it.index to it.expected }
    }

    /** فشل التغطية: بيتقرأ لوحده، وعمره ما يتعرض كغلط في التلاوة. */
    fun coverageFailures(expected: String, heard: String): List<IntRange> {
        val v = verdicts(expected, heard)
        val out = ArrayList<IntRange>()
        var i = 0
        while (i < v.size) {
            if (v[i] != Verdict.COVERAGE_FAILURE) { i++; continue }
            var j = i
            while (j < v.size && v[j] == Verdict.COVERAGE_FAILURE) j++
            out.add(i until j)
            i = j
        }
        return out
    }

    fun median(scores: List<Double>): Double {
        if (scores.isEmpty()) return 0.0
        val s = scores.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 0) (s[mid - 1] + s[mid]) / 2.0 else s[mid]
    }

    /** حد الجلسة = وسيطها × [SESSION_FRACTION]. لو مفيش درجات، null (يبقى النص لوحده). */
    fun sessionCut(scores: List<Double>): Double? {
        val valid = scores.filter { it.isFinite() }
        if (valid.isEmpty()) return null
        return median(valid) * SESSION_FRACTION
    }

    /**
     * @param expected نص الآية من المصحف
     * @param heard نص المحرك (فرضية)
     * @param wordScores درجة لكل كلمة من كلمات [expected] بنفس الترتيب؛ null يعني مش متاحة
     */
    fun doubts(expected: String, heard: String, wordScores: List<Double?>): List<Doubt> {
        val result = ReciteAlign.align(expected, heard)
        val verdict = verdicts(expected, heard)
        val cut = sessionCut(wordScores.filterNotNull())
        val out = ArrayList<Doubt>()
        for (m in result.marks) {
            // الكلمة غير المحكومة (قاعدة البداية) وفشل التغطية ما بيتعرضوش كغلط في التلاوة.
            val v = verdict.getOrNull(m.index)
            if (v == Verdict.UNJUDGED || v == Verdict.COVERAGE_FAILURE) continue
            val score = wordScores.getOrNull(m.index)
            val kinds = HashSet<Kind>(2)
            if (m.status != ReciteAlign.Status.OK) kinds.add(Kind.TEXT_DIFF)
            if (cut != null && score != null && score < cut) kinds.add(Kind.LOW_SCORE)
            if (kinds.isEmpty()) continue
            out.add(Doubt(m.index, m.expected, m.heard, m.status, score, kinds))
        }
        return out
    }

    /** نص كارت الحدود — بلغة المستخدم، وبلا أي نسبة. */
    val LIMITS: List<String> = listOf(
        "الشاشة بتعلّم على الكلمات اللي المحرك مش متأكد منها، وإنت اللي بتحكم.",
        "ممكن يعلّم على كلمة قلتها صح، وممكن ما يعلّمش على كلمة غلط — الشك في الاتجاهين.",
        "التحليل بعد ما تخلّص، مش وإنت بتقرأ.",
        "ما بيحكمش تجويد، والمدّ والغنّة مش مقاسين.",
        "اتجرّب على كلمة **اتشالت** من التسجيل. استبدال كلمة بكلمة قريبة منها، وتغيير حركة، **ما اتجرّبوش** — فسلوك الكاشف معاهم مش معروف."
    )
}
