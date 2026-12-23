package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — المسابقة العائلية (`QItm0324`).
 *
 * العيوب المقيسة في الشاشة:
 * ١) **الجولة العائلية (١٠ أسئلة) كانت بتقفل «تحدّي النهارده» (٥ أسئلة)**: `finishRound`
 *    بيكتب في نفس المخزن `q324d` بنفس اليوم، فاللي بيلعب جولة عائلية بيخسر تحدّي اليوم.
 * ٢) **الشهادة كانت بتقبل «٧ من ٥»**: الدرجة والإجمالي بيتكتبوا بالإيد من غير أي تحقق.
 * ٣) الفايز ماكانش له تعريف واحد — النتيجة كانت بتتعرض كنص بس.
 */
object Qa324Match {

    /** تبديل الدور: فريقين بس، والدور بيلف. */
    fun nextTeam(team: Int): Int = if (team == 0) 1 else 0

    fun winner(scoreA: Int, scoreB: Int): String? = when {
        scoreA > scoreB -> "الفريق أ"
        scoreB > scoreA -> "الفريق ب"
        else -> null // تعادل
    }

    fun resultLine(scoreA: Int, scoreB: Int): String {
        val w = winner(scoreA, scoreB)
        return "الفريق أ: " + scoreA + " · الفريق ب: " + scoreB + (if (w == null) " · تعادل" else " · الفايز: " + w)
    }

    /**
     * تحدّي النهارده متاح؟ **الجولة العائلية ما بتقفلوش** — بيتقفل بس لما حد يخلّص
     * تحدّي اليوم نفسه.
     */
    fun dailyAvailable(dailyDays: Collection<String>, today: String): Boolean =
        !dailyDays.contains(today)

    /** الشهادة مقبولة؟ الاسم مطلوب، والإجمالي موجب، والدرجة بين ٠ والإجمالي. */
    fun certificateError(name: String, got: Int, total: Int): String? = when {
        name.isBlank() -> "الاسم مطلوب."
        total <= 0 -> "النتيجة من كام لازم يكون أكبر من صفر."
        got < 0 || got > total -> "الدرجة لازم تكون بين 0 و" + total + "."
        else -> null
    }

    /** نسبة الجولة — بلا قسمة على صفر. */
    fun percent(got: Int, total: Int): Int =
        if (total <= 0) 0 else (got.coerceIn(0, total) * 100 / total)
}
