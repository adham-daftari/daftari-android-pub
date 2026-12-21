package com.daftari.app.build.quran

/**
 * ٢١ ديسمبر ٢٠٢٦ — دورة الحافظ (`Quran30`).
 *
 * العيب اللي الوحدة دي بتقفله: الشاشة كانت بتحسب `perDay = ceil(total/days)` وتلف
 * `while (cur <= total)`، فعدد صفوف الجدول = ceil(total/perDay) **مش** عدد الأيام.
 * مثال مقيس: ٦٠٤ صفحة في ٣٠ يوم → perDay = ٢١ → الجدول ٢٩ يوم، والشاشة فوق بتقول
 * «أيام الدورة ٣٠». يعني الدورة بتخلص قبل معادها بيوم.
 *
 * القاعدة هنا: **الجدول = عدد الأيام بالظبط**، والصفحات متوزعة عليه بلا فجوة ولا تكرار،
 * ومجموعها = إجمالي الصفحات.
 */
object Qa030Cycle {

    data class Day(val index: Int, val fromPage: Int, val toPage: Int) {
        /** يوم فاضي (الصفحات أقل من الأيام): مفيش وِرد. */
        val empty: Boolean get() = toPage < fromPage
        val pages: Int get() = if (empty) 0 else toPage - fromPage + 1
    }

    /** المتوسط المعلن في الشاشة — سقف القسمة، مش أساس التوزيع. */
    fun perDay(total: Int, days: Int): Int =
        if (days <= 0) total.coerceAtLeast(0) else (total.coerceAtLeast(0) + days - 1) / days

    /**
     * جدول الدورة: صف لكل يوم، من غير فجوة ولا تكرار.
     * [maxRows] سقف آمن للرسم (الجدول في شاشة) — لو الأيام أكتر منه الصفوف بتتقصّر
     * واللي بينادي عليه بيقول للمستخدم إن الجدول اتقصّر.
     */
    fun plan(total: Int, days: Int, maxRows: Int = 400): List<Day> {
        val t = total.coerceAtLeast(0)
        val d = days.coerceAtLeast(1)
        val rows = d.coerceAtMost(maxRows.coerceAtLeast(1))
        if (rows != d) {
            // تقصير: الصفحات بتتوزع على الأيام المعروضة زي ما هي على كل الأيام،
            // فاللي بيفضل في الجدول ما بيكدبش على الإجمالي.
            return (0 until rows).map { i ->
                val from = (t.toLong() * i / d).toInt() + 1
                val to = (t.toLong() * (i + 1) / d).toInt()
                Day(i + 1, from, to)
            }
        }
        return (0 until d).map { i ->
            val from = (t.toLong() * i / d).toInt() + 1
            val to = (t.toLong() * (i + 1) / d).toInt()
            Day(i + 1, from, to)
        }
    }
}
