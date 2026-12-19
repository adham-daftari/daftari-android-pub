package com.daftari.app

import com.daftari.app.quran.KhatmaPlan
import org.junit.Assert.*
import org.junit.Test

class KhatmaPlanTest {
    @Test fun pagesPerDayMath() {
        assertEquals(21, KhatmaPlan.pagesPerDay(30))
        assertEquals(11, KhatmaPlan.pagesPerDay(60))
        assertEquals(87, KhatmaPlan.pagesPerDay(7))
        assertEquals(0, KhatmaPlan.pagesPerDay(0))
    }
    @Test fun planAlwaysCoversMushaf() {
        for (d in listOf(7, 14, 30, 60, 90, 180, 365)) assertTrue("الخطة $d يوم لا تغطي المصحف", KhatmaPlan.coversAll(d))
        assertFalse(KhatmaPlan.coversAll(0))
    }
}
