package com.daftari.app.review.fsrs

/**
 * محرّك FSRS-6 (٢١ معاملًا) كما في المواصفة §٥، والمعادلات المنشورة في
 * open-spaced-repetition/awesome-fsrs (The Algorithm · FSRS-6) وتنفيذ ts-fsrs.
 *
 * - `ease` لا يدخل أي معادلة هنا؛ يُخزَّن في البطاقة للمقارنة فقط.
 * - `Easy` لا يُنتجه أي مسار آلي: التقييم يصل من الواجهة صراحةً (§٥.٣).
 */
object Fsrs6 {

    const val S_MIN = 0.001
    const val S_MAX = 36_500.0
    const val INIT_S_MAX = 100.0
    const val MAX_INTERVAL_DEFAULT = 180

    /** المعاملات الافتراضية (§٥.١)، وتُقرأ من setting في التشغيل لا من هنا. */
    val DEFAULT_W = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722,
        0.1666, 0.796, 1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425,
        0.0912, 0.0658, 0.1542
    )

    enum class Rating(val code: Int) {
        AGAIN(1), HARD(2), GOOD(3), EASY(4);

        companion object {
            fun of(code: Int): Rating = values().first { it.code == code }
        }
    }

    /** وسم العرض (§٥.٤) — يُحسب ولا يُخزَّن. */
    enum class Tag { STRONG, MEDIUM, WEAK }

    data class State(val stability: Double, val difficulty: Double)

    data class Next(val state: State, val intervalDays: Int, val lapsed: Boolean)

    private fun clamp(v: Double, lo: Double, hi: Double): Double =
        if (v < lo) lo else if (v > hi) hi else v

    private fun pow(base: Double, exp: Double): Double = Math.pow(base, exp)

    /** decay = -w20 (سالب). */
    fun decay(w: DoubleArray = DEFAULT_W): Double = -w[20]

    /** factor = 0.9 ^ (1/decay) - 1 — يضمن R(S,S) = 90%%. */
    fun factor(w: DoubleArray = DEFAULT_W): Double = Math.exp(Math.log(0.9) / decay(w)) - 1.0

    /** R(t,S) = (1 + factor·t/S)^decay */
    fun retrievability(elapsedDays: Double, stability: Double, w: DoubleArray = DEFAULT_W): Double {
        if (stability < S_MIN) return 0.0
        val t = if (elapsedDays < 0.0) 0.0 else elapsedDays
        return pow(1.0 + factor(w) * t / stability, decay(w))
    }

    /** I(r,S) = (S/factor)·(r^(1/decay) - 1) — مضاعف الفاصل عند احتمال الاسترجاع r. */
    fun intervalModifier(retention: Double, w: DoubleArray = DEFAULT_W): Double =
        (pow(retention, 1.0 / decay(w)) - 1.0) / factor(w)

    /** الفاصل بالأيام: clamp(round(I), 1, maxInterval) (§٥.٢). */
    fun intervalDays(
        stability: Double,
        retention: Double,
        maxInterval: Int = MAX_INTERVAL_DEFAULT,
        w: DoubleArray = DEFAULT_W
    ): Int {
        val raw = stability * intervalModifier(retention, w)
        val bounded = raw.coerceIn(1.0, maxInterval.toDouble())
        return Math.round(bounded).toInt()
    }

    /** S0(G) = clamp(w[G-1], S_MIN, INIT_S_MAX) · D0(G) = clamp(w4 - exp(w5·(G-1)) + 1, 1, 10) */
    fun initial(rating: Rating, w: DoubleArray = DEFAULT_W): State = State(
        stability = clamp(w[rating.code - 1], S_MIN, INIT_S_MAX),
        difficulty = clamp(w[4] - Math.exp(w[5] * (rating.code - 1)) + 1.0, 1.0, 10.0)
    )

    /** D' = D - w6(G-3) · تخميد خطّي · ارتداد نحو D0(4) · clamp [1,10] */
    fun nextDifficulty(d: Double, rating: Rating, w: DoubleArray = DEFAULT_W): Double {
        val delta = -w[6] * (rating.code - 3)
        val damped = delta * (10.0 - d) / 9.0
        val moved = d + damped
        // D0(4) بلا clamp، كما في التنفيذ المرجعي: الارتداد يجرى على القيمة الخام.
        val d0Easy = w[4] - Math.exp(w[5] * 3.0) + 1.0
        return clamp(w[7] * d0Easy + (1.0 - w[7]) * moved, 1.0, 10.0)
    }

    /** الاستقرار بعد نجاح (G ≥ 2) — §٥.٢. */
    private fun recallStability(
        d: Double,
        s: Double,
        r: Double,
        rating: Rating,
        w: DoubleArray
    ): Double {
        val hardPenalty = if (rating == Rating.HARD) w[15] else 1.0
        val easyBonus = if (rating == Rating.EASY) w[16] else 1.0
        val inc = Math.exp(w[8]) * (11.0 - d) * pow(s, -w[9]) *
            (Math.exp((1.0 - r) * w[10]) - 1.0) * hardPenalty * easyBonus
        return clamp(s * (1.0 + inc), S_MIN, S_MAX)
    }

    /** الاستقرار بعد نسيان (G = 1). */
    private fun forgetStability(d: Double, s: Double, r: Double, w: DoubleArray): Double {
        val v = w[11] * pow(d, -w[12]) * (pow(s + 1.0, w[13]) - 1.0) * Math.exp((1.0 - r) * w[14])
        return clamp(v, S_MIN, S_MAX)
    }

    /**
     * مراجعة في نفس اليوم (elapsed < 1):
     * S' = S·exp(w17(G-3+w18))·S^(-w19)، مع ضمان SInc ≥ 1 عند G ≥ 2
     * (قاعدة FSRS-6 المنشورة؛ المواصفة ذكرت المعادلة وأسقطت هذا الضمان، وهو لا يخالفها).
     */
    private fun shortTermStability(s: Double, rating: Rating, w: DoubleArray): Double {
        var sinc = pow(s, -w[19]) * Math.exp(w[17] * (rating.code - 3 + w[18]))
        if (rating.code >= Rating.HARD.code) sinc = maxOf(sinc, 1.0)
        return clamp(s * sinc, S_MIN, S_MAX)
    }

    /**
     * تقييم واحد: يحسب الحالة الجديدة والفاصل التالي.
     * current = null يعني بطاقة بلا تقييم بعد. elapsedDays = أيام منذ آخر مراجعة (كسرية).
     */
    fun review(
        current: State?,
        rating: Rating,
        elapsedDays: Double,
        retention: Double,
        maxInterval: Int = MAX_INTERVAL_DEFAULT,
        w: DoubleArray = DEFAULT_W
    ): Next {
        if (current == null || current.stability < S_MIN) {
            val st = initial(rating, w)
            return Next(st, intervalDays(st.stability, retention, maxInterval, w), rating == Rating.AGAIN)
        }
        val s = current.stability
        val d = current.difficulty
        val r = retrievability(elapsedDays, s, w)
        val newS = when {
            elapsedDays < 1.0 -> shortTermStability(s, rating, w)
            rating == Rating.AGAIN -> {
                val sFail = forgetStability(d, s, r, w)
                clamp(minOf(s, sFail), S_MIN, S_MAX)
            }
            else -> recallStability(d, s, r, rating, w)
        }
        return Next(State(newS, nextDifficulty(d, rating, w)), intervalDays(newS, retention, maxInterval, w), rating == Rating.AGAIN)
    }

    /** الوسم (§٥.٤): lapses ≥ 2 → ضعيف · S ≥ 21 → راسخ · S ≥ 7 → متوسط · وإلا ضعيف. */
    fun tag(stability: Double, lapses: Int): Tag = when {
        lapses >= 2 -> Tag.WEAK
        stability >= 21.0 -> Tag.STRONG
        stability >= 7.0 -> Tag.MEDIUM
        else -> Tag.WEAK
    }
}
