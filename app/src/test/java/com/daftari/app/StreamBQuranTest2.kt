package com.daftari.app

import com.daftari.app.build.quran.Qa032Mask
import com.daftari.app.build.quran.Qa082Series
import com.daftari.app.build.quran.Qa436Plan
import com.daftari.app.build.quran.Qa446A11y
import com.daftari.app.build.quran.Qa515Math
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * الدفعة الثانية من فحص بنود القرآن: ٠٥١٥ · ٠٠٨٢ · ٠٤٣٦ · ٠٤٤٦ · ٠٠٣٢.
 * كل تست بيقيس سلوك بند حقيقي على منطق نقي (بلا أندرويد).
 */
class StreamBQuranTest2 {

    // ------------------------------------------------ 0515 · زكاة الفطر

    @Test fun fitrIsSaaTimesPeople() {
        assertEquals(10.0, Qa515Math.fitr(2.5, 4), 0.0001)
        assertEquals(0.3, Qa515Math.fitr(0.1, 3), 0.0001)
    }

    @Test fun fitrRefusesInvalidInput() {
        assertEquals(0.0, Qa515Math.fitr(2.5, 0), 0.0001)
        assertEquals(0.0, Qa515Math.fitr(2.5, -3), 0.0001)
        assertEquals(0.0, Qa515Math.fitr(-1.0, 4), 0.0001)
        assertEquals(0.0, Qa515Math.fitr(Double.NaN, 4), 0.0001)
    }

    @Test fun fitrTotalAddsRoundedRows() {
        val rows = listOf(2.5 to 2, 1.75 to 3)
        assertEquals(10.25, Qa515Math.fitrTotal(rows), 0.0001)
        assertEquals(0.0, Qa515Math.fitrTotal(emptyList()), 0.0001)
    }

    @Test fun moneyAlwaysHasTwoDecimals() {
        assertEquals("7.50", Qa515Math.money(7.5))
        assertEquals("0.00", Qa515Math.money(0.0))
        assertEquals("10.25", Qa515Math.money(10.25))
    }

    // ------------------------------------------------ 0082 · ميزان الحسنات

    private val today = LocalDate.of(2026, 12, 20)

    @Test fun seriesEndsTodayAndStartsOldest() {
        val d = Qa082Series.days(3, today)
        assertEquals(listOf("2026-12-18", "2026-12-19", "2026-12-20"), d)
        assertTrue(Qa082Series.days(0, today).isEmpty())
    }

    @Test fun missingDayIsZeroNotInvented() {
        val v = mapOf("2026-12-20" to 5, "2026-12-18" to 2)
        val s = Qa082Series.series(v, 3, today)
        assertEquals(3, s.size)
        assertEquals(0, s[1].second)
        assertEquals(7, Qa082Series.total(v, 3, today))
    }

    @Test fun bestDayIsNullWhenEverythingIsZero() {
        assertNull(Qa082Series.best(emptyMap(), 7, today))
        assertEquals("2026-12-19" to 9, Qa082Series.best(mapOf("2026-12-19" to 9), 7, today))
    }

    @Test fun deltaComparesWithThePreviousWindow() {
        val v = mapOf(
            "2026-12-20" to 4, "2026-12-19" to 2,   // الحالية = 6
            "2026-12-18" to 1, "2026-12-17" to 1, "2026-12-16" to 1 // اللي قبلها = 3
        )
        // النافذة الحالية = 19+20 = 6 · اللي قبلها = 17+18 = 2 · الفرق = 4
        assertEquals(2, Qa082Series.previous(v, 2, today))
        assertEquals(4, Qa082Series.delta(v, 2, today))
    }

    // ------------------------------------------------ 0436 · تشغيل وصمت

    @Test fun everyAyahPlaysThenSilences() {
        val ayahs = listOf(Qa436Plan.Ayah(1, 0, 3000), Qa436Plan.Ayah(2, 3000, 5000))
        val steps = Qa436Plan.steps(ayahs, repeat = 2, silenceFactor = 1)
        assertEquals(6, steps.size)
        assertEquals(Qa436Plan.Kind.PLAY, steps[0].kind)
        assertEquals(Qa436Plan.Kind.PLAY, steps[1].kind)
        assertEquals(Qa436Plan.Kind.SILENCE, steps[2].kind)
        assertEquals(3000, steps[2].lengthMs)
        assertEquals("آيتين تانيتين بنفس الطول", 4000, Qa436Plan.playMs(listOf(steps[3], steps[4])))
    }

    @Test fun silenceFactorMultipliesTheAyahLength() {
        val steps = Qa436Plan.steps(listOf(Qa436Plan.Ayah(1, 0, 4000)), repeat = 1, silenceFactor = 3)
        assertEquals(4000, steps[0].lengthMs)
        assertEquals(12000, steps[1].lengthMs)
        assertEquals(16000, Qa436Plan.totalMs(steps))
    }

    @Test fun unknownLengthIsSkippedNotGuessed() {
        val steps = Qa436Plan.steps(listOf(Qa436Plan.Ayah(1, 500, 500), Qa436Plan.Ayah(2, 0, 1000)), 1, 1)
        assertEquals(2, steps.size)
        assertEquals(2, steps[0].aya)
    }

    @Test fun clockShowsMinutesAndPaddedSeconds() {
        assertEquals("1:05", Qa436Plan.clock(65000))
        assertEquals("0:05", Qa436Plan.clock(5000))
        assertEquals("0:00", Qa436Plan.clock(0))
    }

    // ------------------------------------------------ 0446 · قارئ الشاشة

    // ٢٤ ديسمبر ٢٠٢٦ — **الوصف المسموع مش شاشة.** التست كان بيفترض إن رقم الآية في الوصف
    // بيتحوّل للهندي لما الإعداد مفعّل. القرار المسجّل (١٠ ديسمبر): «الأرقام تبقى 11:42
    // و1448 … مش ١١:٤٢»، والوصف الصوتي بيتولد من النص فالنظام بيقرا «٢» غلط في جملة عربية.
    // العقد الجديد: رقم الآية لاتيني في الوصف **دايمًا**، والإعداد مش بيغيّره.
    @Test fun ayahNumberInTheSpokenLabelIsAlwaysLatin() {
        // ٢٤ ديسمبر ٢٠٢٦ — `Qa446A11y.digits` والجدول الهندي بتاعها اتشالوا: دالة بتولّد
        // أرقام ممنوعة ومش بتتنادى = فخ. التحقق بقى على الوصف نفسه.
        assertTrue(Qa446A11y.label("الطلاق", 2, "نص", true).contains("2"))
        assertTrue(Qa446A11y.label("الطلاق", 2, "نص", false).contains("2"))
        assertTrue(!Qa446A11y.label("الطلاق", 2, "نص", true).contains("٢"))
    }

    @Test fun longTextIsCutAtTheLimit() {
        val long = "ا".repeat(200)
        val l = Qa446A11y.label("البقرة", 255, long, false)
        assertTrue(l.endsWith("…"))
        assertEquals(80, l.removePrefix("آية 255 من سورة البقرة. ").length - 1)
    }

    @Test fun gestureThresholdIsOneSided() {
        assertEquals("السابق", Qa446A11y.gesture(61f))
        assertEquals("التالي", Qa446A11y.gesture(-61f))
        assertEquals("", Qa446A11y.gesture(60f))
        assertEquals("", Qa446A11y.gesture(0f))
    }

    // ------------------------------------------------ 0032 · التسميع الذاتي

    private val ayah = "بسم الله الرحمن الرحيم"

    @Test fun hideWholeAyahShowsNoWords() {
        assertEquals(Qa032Mask.HIDDEN, Qa032Mask.masked(ayah, Qa032Mask.MODE_AYAH, false, 0))
        assertEquals(ayah, Qa032Mask.masked(ayah, Qa032Mask.MODE_AYAH, true, 0))
    }

    @Test fun wordModeHidesEveryThirdWordStartingSecond() {
        val out = Qa032Mask.masked(ayah, Qa032Mask.MODE_WORDS, false, 0)
        val w = out.split(" ")
        assertEquals(4, w.size)
        assertEquals(Qa032Mask.WORD, w[1])
        assertEquals("بسم", w[0])
        assertEquals("الرحمن", w[2])
    }

    @Test fun progressiveRevealStopsAtTheWordCount() {
        assertEquals("", Qa032Mask.masked(ayah, Qa032Mask.MODE_STEP, false, -5))
        assertEquals("بسم الله", Qa032Mask.masked(ayah, Qa032Mask.MODE_STEP, false, 2))
        assertEquals(ayah, Qa032Mask.masked(ayah, Qa032Mask.MODE_STEP, false, 99))
        assertEquals(4, Qa032Mask.wordCount(ayah))
    }

    @Test fun emptyTextStaysEmpty() {
        assertEquals("", Qa032Mask.masked("", Qa032Mask.MODE_AYAH, false, 0))
        assertEquals("", Qa032Mask.masked("   ", Qa032Mask.MODE_WORDS, true, 3))
        assertEquals(0, Qa032Mask.wordCount("   "))
    }
}
