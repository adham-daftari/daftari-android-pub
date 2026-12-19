package com.daftari.app.hifz

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PracticeRulesTest {
    @Test fun exactlyDistributesRemainingPagesWithOrWithoutAbsence() {
        for ((days, high, low) in listOf(Triple(30, 4, 26), Triple(27, 10, 17), Triple(90, 64, 26), Triple(83, 23, 60), Triple(365, 239, 126), Triple(330, 274, 56))) {
            val q = (1..days).map { PracticeRules.quota(604, days, it) }
            assertEquals(604, q.sum()); assertEquals(high, q.count { it == q.maxOrNull() }); assertEquals(low, q.count { it == q.minOrNull() })
        }
        assertEquals(34, PracticeRules.quota(503, 15, 1))
        assertEquals(listOf(24, 23, 24), (1..3).map { PracticeRules.quota(468, 20, it) })
        assertEquals(listOf(1, 0, 0, 0), (1..4).map { PracticeRules.quota(1, 4, it) })
    }

    @Test fun neverExpandsFrozenWirdAfterPartialOrCompleteConfirmation() {
        assertEquals(5, PracticeRules.estimateWorkDays(15, 3, null))
        assertEquals(5, PracticeRules.estimateWorkDays(14, 3, 2))
        assertEquals(5, PracticeRules.estimateWorkDays(12, 3, 0))
        assertEquals(0, PracticeRules.estimateWorkDays(0, 3, 0))
    }

    @Test fun reviewUsesActualCalendarDayAndBoundedInterval() {
        val start = LocalDate.of(2026, 12, 12)
        val solid = PracticeRules.Rating.SOLID
        val hesitant = PracticeRules.Rating.HESITANT
        assertEquals(2, PracticeRules.interval(1, solid)); assertEquals(4, PracticeRules.interval(2, solid)); assertEquals(60, PracticeRules.interval(60, solid))
        assertEquals(start.plusDays(19), start.plusDays(17).plusDays(PracticeRules.interval(4, hesitant).toLong()))
        assertEquals(1, PracticeRules.interval(4, PracticeRules.Rating.REPEAT))
        assertEquals(1, PracticeRules.daysLeft(start, start)); assertEquals(0, PracticeRules.daysLeft(start.plusDays(1), start))
    }
}
