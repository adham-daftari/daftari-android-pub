package com.daftari.app.hifz

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal object PracticeRules {
    enum class Rating(val label: String) {
        SOLID("ثابت"), HESITANT("بتردد"), REPEAT("أحتاج إلى إعادة")
    }

    fun interval(previous: Int, rating: Rating): Int = when (rating) {
        Rating.SOLID -> (2 * previous.coerceIn(1, 60)).coerceIn(2, 60)
        Rating.HESITANT -> (previous.coerceIn(1, 60) / 2).coerceAtLeast(1)
        Rating.REPEAT -> 1
    }

    fun daysLeft(day: LocalDate, end: LocalDate): Int =
        (ChronoUnit.DAYS.between(day, end) + 1).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

    /** Quota for the j-th day (1-based). Calculated with integers, not floating point. */
    fun quota(remaining: Int, days: Int, j: Int): Int {
        require(remaining >= 0 && days > 0 && j in 1..days)
        fun cumulative(k: Int) = (k.toLong() * remaining + days - 1) / days
        return (cumulative(j) - cumulative(j - 1)).toInt()
    }

    fun estimateWorkDays(remaining: Int, daily: Int, frozenRemainder: Int?): Int {
        require(remaining >= 0 && daily > 0 && (frozenRemainder == null || frozenRemainder in 0..remaining))
        if (remaining == 0) return 0
        fun ceil(n: Int) = ((n.toLong() + daily - 1) / daily).toInt()
        return if (frozenRemainder == null) ceil(remaining) else 1 + ceil(remaining - frozenRemainder)
    }
}
