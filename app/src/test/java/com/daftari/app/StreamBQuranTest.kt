package com.daftari.app

import com.daftari.app.build.quran.Qa437Plan
import com.daftari.app.build.quran.Qa482Timing
import com.daftari.app.build.quran.Qa580Nav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * فحص بنود مسار القرآن (Stream B) اللي منطقها نقي:
 * 0580 «تابع من حيث توقفت» · 0482 «محرر توقيت الآيات» · 0437 «ضبط التكرار».
 *
 * كل تست هنا بيقيس سلوك بنود حقيقية، مش وجود نصوص.
 */
class StreamBQuranTest {

    // ------------------------------------------------ 0580 · تابع من حيث توقفت

    private val counts: (Int) -> Int = { s ->
        when (s) {
            1 -> 7
            2 -> 286
            114 -> 6
            else -> 0
        }
    }

    @Test fun resumeTargetKeepsAValidPosition() {
        val t = Qa580Nav.target(2, 5, counts)
        assertNotNull(t)
        assertEquals(2, t!!.sura)
        assertEquals(5, t.ayah)
        assertEquals(286, t.lastAyah)
        assertFalse("موضع جوّه الحدود مايتقصّش", t.clamped)
    }

    @Test fun resumeTargetClampsAyahPastTheEndOfTheSura() {
        val t = Qa580Nav.target(2, 300, counts)
        assertNotNull(t)
        assertEquals(286, t!!.ayah)
        assertTrue("آية أكبر من آخر السورة لازم تبان مقصوصة", t.clamped)
    }

    @Test fun resumeTargetRefusesPositionsThatDoNotExist() {
        assertNull("سورة صفر مالهاش وجود", Qa580Nav.target(0, 1, counts))
        assertNull("مفيش سورة ١١٥", Qa580Nav.target(115, 1, counts))
        assertNull("آية صفر مالهاش وجود", Qa580Nav.target(1, 0, counts))
        assertNull("سورة عدد آياتها صفر مالهاش موضع", Qa580Nav.target(50, 1, counts))
    }

    @Test fun pinRouteTrimsAndRefusesEmpty() {
        assertEquals("JournalScreen", Qa580Nav.pinRoute("  JournalScreen  "))
        assertNull(Qa580Nav.pinRoute("   "))
        assertNull(Qa580Nav.pinRoute(""))
    }

    @Test fun resumeLabelCarriesSuraAndAyah() {
        assertEquals("تابع: البقرة · آية 255", Qa580Nav.label("البقرة", 255))
    }

    // ------------------------------------------------ 0482 · محرر توقيت الآيات

    @Test fun marksAreSortedByTimeAndOnePerAyah() {
        val marks = listOf(
            Qa482Timing.Mark(3, 9000),
            Qa482Timing.Mark(1, 0),
            Qa482Timing.Mark(2, 4000),
            Qa482Timing.Mark(2, 4500) // آخر ضغطة على نفس الآية هي اللي تفوز
        )
        val n = Qa482Timing.normalize(marks)
        assertEquals(listOf(1, 2, 3), n.map { it.aya })
        assertEquals(4500, n.first { it.aya == 2 }.ms)
    }

    @Test fun negativeOrZeroAyahMarksAreDropped() {
        val n = Qa482Timing.normalize(
            listOf(Qa482Timing.Mark(0, 100), Qa482Timing.Mark(1, -5), Qa482Timing.Mark(1, 10))
        )
        assertEquals(1, n.size)
        assertEquals(10, n.single().ms)
    }

    @Test fun spanDurationsComeFromTheNextMark() {
        val marks = listOf(Qa482Timing.Mark(1, 0), Qa482Timing.Mark(2, 3000), Qa482Timing.Mark(3, 7000))
        val spans = Qa482Timing.spans(marks, 10000)
        assertEquals(3, spans.size)
        assertEquals(3000, spans[0].durationMs)
        assertEquals(4000, spans[1].durationMs)
        assertEquals(3000, spans[2].durationMs)
        assertEquals(10000, spans[2].toMs)
    }

    @Test fun duplicateTimesGiveNoZeroLengthSpan() {
        // علامتين في نفس اللحظة: الآية الأولى مدتها صفر فبتسقط، والتانية بتاخد باقي الملف.
        val spans = Qa482Timing.spans(listOf(Qa482Timing.Mark(1, 1000), Qa482Timing.Mark(2, 1000)), 5000)
        assertEquals(1, spans.size)
        assertEquals(2, spans.single().aya)
        assertEquals(4000, spans.single().durationMs)
    }

    @Test fun exportAndParseRoundTrip() {
        val marks = listOf(Qa482Timing.Mark(2, 4000), Qa482Timing.Mark(1, 0))
        val text = Qa482Timing.export("sura2.mp3", marks)
        val back = Qa482Timing.parse(text)
        assertNotNull("الملف اللي التطبيق بيكتبه لازم يتقرا", back)
        assertEquals(2, back!!.size)
        assertEquals(1, back[0].aya)
        assertEquals(4000, back[1].ms)
    }

    @Test fun parseRefusesForeignOrBrokenFiles() {
        assertNull("صيغة تانية مالهاش دخل", Qa482Timing.parse("{\"format\":\"other/9\",\"ayahs\":[]}"))
        assertNull("نص مش JSON", Qa482Timing.parse("مفيش صيغة هنا"))
        assertNull(
            "آية بلا وقتها = ملف مكسور، مش ملف فاضي",
            Qa482Timing.parse("{\"format\":\"daftari-timing/1\",\"ayahs\":[{\"aya\": 1}]}")
        )
    }

    @Test fun emptyValidFileIsEmptyNotBroken() {
        val back = Qa482Timing.parse("{\"format\":\"daftari-timing/1\",\"ayahs\": [],\"count\": 0}")
        assertNotNull(back)
        assertTrue(back!!.isEmpty())
    }

    @Test fun secondsAreOneDecimal() {
        assertEquals("3.5", Qa482Timing.seconds(3500))
        assertEquals("0.0", Qa482Timing.seconds(0))
        assertEquals("10.0", Qa482Timing.seconds(10000))
    }

    // ------------------------------------------------ 0437 · ضبط التكرار

    @Test fun gradedLoopsGrowOneAyahAtATime() {
        val l = Qa437Plan.loops(1, 5, 3, true)
        assertEquals(listOf(1 to 1, 2 to 3, 4 to 5), l)
    }

    @Test fun flatLoopsAreSegmentsOfSegSize() {
        val l = Qa437Plan.loops(1, 5, 3, false)
        assertEquals(listOf(1 to 3, 4 to 5), l)
    }

    @Test fun planRepeatsEachLoopThenSilences() {
        val cfg = Qa437Plan.Cfg(rep = 3, silence = 2, seg = 3, ladder = false)
        val plan = Qa437Plan.plan(1, 5, cfg)
        // حلقتين × (3 تشغيل + 1 صمت) = 8 خطوات
        assertEquals(8, plan.size)
        assertEquals(6, plan.count { it.kind == Qa437Plan.Kind.PLAY })
        assertEquals(2, plan.count { it.kind == Qa437Plan.Kind.SILENCE })
        assertEquals("الصمت بمقدار الإعداد", 2, plan.first { it.kind == Qa437Plan.Kind.SILENCE }.silenceFactor)
        assertEquals("التشغيل الأول للحلقة الأولى", Qa437Plan.Step(Qa437Plan.Kind.PLAY, 1, 3, 1, 0), plan[0])
    }

    @Test fun clampKeepsSettingsInsideTheScreenLimits() {
        val c = Qa437Plan.clamp(Qa437Plan.Cfg(rep = 99, silence = 0, seg = 9, ladder = true))
        assertEquals(20, c.rep)
        assertEquals(1, c.silence)
        assertEquals(5, c.seg)
        assertTrue(c.ladder)
    }

    @Test fun emptyRangeHasNoPlan() {
        val cfg = Qa437Plan.Cfg(rep = 3, silence = 1, seg = 1, ladder = true)
        assertTrue(Qa437Plan.plan(5, 4, cfg).isEmpty())
        assertEquals(0, Qa437Plan.playCount(5, 4, cfg))
    }
}
