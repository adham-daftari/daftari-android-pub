package com.daftari.app.build.quran

import java.time.LocalDate

/**
 * ITM-0082 — سلاسل «ميزان الحسنات» بلا أندرويد، عشان تتّختبر على الـJVM.
 *
 * الشاشة كانت بتبني الأيام جوّاها وبتخلط بين «مفيش لقطة» و«صفر». هنا القاعدة واحدة:
 * اليوم اللي مفيش له لقطة قيمته صفر، مش رقم مخترع، ومفيش يوم بيتكرر في السلسلة.
 */
object Qa082Series {

    /** أيام السلسلة من الأقدم للأحدث، آخرها `today`. */
    fun days(count: Int, today: LocalDate): List<String> {
        if (count <= 0) return emptyList()
        val out = ArrayList<String>(count)
        for (back in count - 1 downTo 0) out.add(today.minusDays(back.toLong()).toString())
        return out
    }

    /** (التاريخ، القيمة) لكل يوم في السلسلة؛ اليوم الغايب = صفر. */
    fun series(values: Map<String, Int>, count: Int, today: LocalDate): List<Pair<String, Int>> =
        days(count, today).map { it to (values[it] ?: 0) }

    fun total(values: Map<String, Int>, count: Int, today: LocalDate): Int =
        series(values, count, today).sumOf { it.second }

    /** أحسن يوم في السلسلة — أو null لو كلها أصفار (مش «أول يوم بصفر»). */
    fun best(values: Map<String, Int>, count: Int, today: LocalDate): Pair<String, Int>? =
        series(values, count, today).maxByOrNull { it.second }?.takeIf { it.second > 0 }

    /** مجموع الفترة اللي قبل السلسلة الحالية بنفس الطول. */
    fun previous(values: Map<String, Int>, count: Int, today: LocalDate): Int {
        if (count <= 0) return 0
        var sum = 0
        for (back in (2 * count - 1) downTo count) {
            sum += values[today.minusDays(back.toLong()).toString()] ?: 0
        }
        return sum
    }

    /** الفرق بين الفترة الحالية واللي قبلها (موجب = تحسّن). */
    fun delta(values: Map<String, Int>, count: Int, today: LocalDate): Int =
        total(values, count, today) - previous(values, count, today)
}
