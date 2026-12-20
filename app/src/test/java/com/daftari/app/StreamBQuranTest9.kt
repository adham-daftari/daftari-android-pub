package com.daftari.app

import com.daftari.app.build.quran.Qa388Plan
import com.daftari.app.build.quran.Qa435Retention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة التامنة: ٠٣٨٨ خطة الحفظ الكلاسيكية · ٠٤٣٥ عمر تسجيلات وضع الصدى. */
class StreamBQuranTest9 {

    // ------------------------------------------------ 0388

    @Test fun amountsAreClampedToTheScreenLimits() {
        assertEquals(0, Qa388Plan.sabq(-5))
        assertEquals(20, Qa388Plan.sabq(99))
        assertEquals(40, Qa388Plan.sabqi(99))
        assertEquals(200, Qa388Plan.manzil(999))
    }

    @Test fun dailyTotalIsTheSumOfTheThree() {
        assertEquals(26, Qa388Plan.dailyTotal(1, 5, 20))
        assertEquals(0, Qa388Plan.dailyTotal(0, 0, 0))
        assertEquals(260, Qa388Plan.dailyTotal(999, 999, 999))
    }

    @Test fun weekStartsOnSaturday() {
        // java.time: الاثنين = ١ … الأحد = ٧
        assertEquals("السبت", Qa388Plan.DAYS[Qa388Plan.indexOf(6)])
        assertEquals("الأحد", Qa388Plan.DAYS[Qa388Plan.indexOf(7)])
        assertEquals("الاثنين", Qa388Plan.DAYS[Qa388Plan.indexOf(1)])
        assertEquals(0, Qa388Plan.indexOf(6))
    }

    @Test fun weekPercentCountsOnlyThatDate() {
        val date = "2026-12-20"
        val keys = setOf(Qa388Plan.dayKey("السبت", date), Qa388Plan.dayKey("الأحد", date))
        assertEquals(28, Qa388Plan.weekPercent(keys, date))
        assertEquals(0, Qa388Plan.weekPercent(emptySet(), date))
        assertEquals(0, Qa388Plan.weekPercent(keys, "2026-12-27"))
    }

    // ------------------------------------------------ 0435

    private val now = 1_800_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    @Test fun cutoffIsSevenDaysBack() {
        assertEquals(now - 7 * day, Qa435Retention.cutoff(now))
        assertEquals(7L, Qa435Retention.MAX_AGE_DAYS)
    }

    @Test fun exactlySevenDaysIsStillInsideTheWindow() {
        assertFalse(Qa435Retention.isExpired(now - 7 * day, now))
        assertTrue(Qa435Retention.isExpired(now - 7 * day - 1, now))
        assertFalse("ساعة الجهاز غلط في المستقبل ما تمسحش حاجة", Qa435Retention.isExpired(now + day, now))
    }

    @Test fun expiredIndexesPickOnlyTheOldOnes() {
        val mtimes = listOf(now - 10 * day, now - 3 * day, now - 8 * day)
        assertEquals(listOf(0, 2), Qa435Retention.expiredIndexes(mtimes, now))
        assertEquals(2, Qa435Retention.expiredCount(mtimes, now))
        assertEquals(0, Qa435Retention.expiredCount(emptyList(), now))
    }
}
