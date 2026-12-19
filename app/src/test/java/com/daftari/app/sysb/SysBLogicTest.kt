package com.daftari.app.sysb

import com.daftari.app.build.sys.SysBGeo
import com.daftari.app.build.sys.SysBLexicon
import com.daftari.app.build.sys.SysBSm2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ITM-0478 — ثلاثة اختبارات على منطق الباب (بلا Context، فبتشتغل في JUnit عادي).
 *
 * **ما اتشغّلتش في بيئة الكاتب** (مفيش gradle هناك) — دي محتاجة تشغيل على جهاز البناء.
 */
class SysBLogicTest {

    @Test
    fun sm2IntervalsGrow() {
        val card = SysBSm2.Card("t", "وجه", "ظهر", 2.5, 0, 0, 0L, 0)
        SysBSm2.review(card, 4, 0L)
        assertEquals("أول مراجعة ناجحة = يوم واحد", 1, card.interval)
        SysBSm2.review(card, 4, 0L)
        assertEquals("تاني مراجعة = ٦ أيام", 6, card.interval)
        val before = card.interval
        SysBSm2.review(card, 4, 0L)
        assertTrue("بعد كده الفاصل يزيد", card.interval > before)
        assertTrue("معامل السهولة ما ينزلش تحت ١٫٣", card.ease >= SysBSm2.MIN_EF)
    }

    @Test
    fun qiblaFromCairo() {
        val bearing = SysBGeo.qibla(30.0444, 31.2357)
        assertTrue("قبلة القاهرة شرق-جنوب (بين ١٢٥ و ١٤٥ درجة)", bearing > 125.0 && bearing < 145.0)
        val d = SysBGeo.distanceKm(30.0444, 31.2357)
        assertTrue("مسافة القاهرة-مكة بين ١٢٠٠ و ١٥٠٠ كم", d > 1200.0 && d < 1500.0)
    }

    @Test
    fun bareStripsDiacritics() {
        assertEquals("سبحان", SysBLexicon.bare("سُبْحَانَ"))
        assertEquals("الله", SysBLexicon.bare("اللَّه"))
        val ws = SysBLexicon.words("سُبْحَانَ اللهِ وَبِحَمْدِهِ")
        assertTrue("الكلمات المجرّدة موجودة", ws.contains("سبحان") && ws.contains("الله"))
    }
}
