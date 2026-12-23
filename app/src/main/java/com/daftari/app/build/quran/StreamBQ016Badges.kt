package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — الإنجازات (`Quran16`).
 *
 * العيب المقيس: الشاشة كانت بتحسب الفتح بـ`have >= need` مباشرة وبتحسب شريط التقدّم
 * بـ`have / need` من غير حماية، فوسام بـ`need = 0` كان بيقسم على صفر، والتقدّم كان
 * بيتعدّى ١٠٠٪ في العرض لو العدد زاد بعد الفتح. وكمان مفيش تعريف واحد للفتح،
 * فكل صف كان بيكرّر الشرط بإيده.
 */
object Qa016Badges {

    data class Badge(val id: String, val title: String, val target: String, val have: Int, val need: Int) {
        val unlocked: Boolean get() = need > 0 && have >= need
        /** ٠٫٠ – ١٫٠ — محصور، وما بيقسمش على صفر. */
        val progress: Float
            get() = if (need <= 0) 1f else (have.toFloat() / need.toFloat()).coerceIn(0f, 1f)
        /** النص اللي بيتعرض بدل «مفتوح». */
        val label: String
            get() = if (unlocked) "مفتوح" else have.coerceAtLeast(0).toString() + "/" + need
    }

    fun unlockedCount(badges: List<Badge>): Int = badges.count { it.unlocked }

    /** نسبة المفتوح من الكل — ٠ لو مفيش أوسمة (مش قسمة على صفر). */
    fun unlockedPercent(badges: List<Badge>): Int =
        if (badges.isEmpty()) 0 else unlockedCount(badges) * 100 / badges.size

    /**
     * سلسلة الأيام: عدد الأيام المتتابعة اللي فيها نشاط، بنهاية [today] أو اليوم اللي قبله.
     * نفس سلوك `Q2.streak` لكن بحساب معلن وبيتختبر.
     */
    fun streak(days: Collection<String>, today: String): Int {
        if (days.isEmpty()) return 0
        val set = days.toHashSet()
        var d = try { java.time.LocalDate.parse(today) } catch (e: Throwable) { return 0 }
        if (!set.contains(d.toString())) {
            d = d.minusDays(1)
            if (!set.contains(d.toString())) return 0
        }
        var run = 0
        while (set.contains(d.toString()) && run < 4000) { run++; d = d.minusDays(1) }
        return run
    }
}
