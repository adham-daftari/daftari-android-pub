package com.daftari.app

import com.daftari.app.build.quran.Qa014Contrast
import com.daftari.app.build.quran.Qa173Lesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة العاشرة: ٠٠١٤ نسبة التباين (WCAG) · ٠١٧٣ نموذج تحضير الدرس. */
class StreamBQuranTest11 {

    // ------------------------------------------------ 0014 · التباين

    @Test fun blackOnWhiteIsTwentyOneToOne() {
        assertEquals(21.0, Qa014Contrast.ratio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, Qa014Contrast.ratio(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()), 0.001)
    }

    @Test fun ratioIsSymmetric() {
        val a = 0xFF12402F.toInt()
        val b = 0xFFFFFFFF.toInt()
        assertEquals(Qa014Contrast.ratio(a, b), Qa014Contrast.ratio(b, a), 0.0001)
    }

    @Test fun deepGreenOnWhitePassesNormalText() {
        val green = 0xFF12402F.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertTrue("الأخضر الغامق على الورق لازم يعدّي ٤٫٥", Qa014Contrast.passesAA(green, white))
    }

    @Test fun goldOnWhiteFailsNormalTextButMayPassLarge() {
        // 0xC9A227 على الأبيض: النسبة أقل من ٤٫٥ (ده سبب تغيير gold_text في الشجرة)
        val gold = 0xFFC9A227.toInt()
        val white = 0xFFFFFFFF.toInt()
        val r = Qa014Contrast.ratio(gold, white)
        assertFalse("ذهب على أبيض ما يعدّيش النص العادي", r >= 4.5)
        assertEquals(r >= 3.0, Qa014Contrast.passesAA(gold, white, largeText = true))
    }

    @Test fun labelIsOneDecimal() {
        assertEquals("21.0:1", Qa014Contrast.label(0xFF000000.toInt(), 0xFFFFFFFF.toInt()))
        assertEquals("1.0:1", Qa014Contrast.label(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()))
    }

    @Test fun channelsAreClamped() {
        assertEquals(Qa014Contrast.channel(0), Qa014Contrast.channel(-20), 0.0001)
        assertEquals(Qa014Contrast.channel(255), Qa014Contrast.channel(400), 0.0001)
    }

    // ------------------------------------------------ 0173 · تحضير الدرس

    private fun lesson(subject: String = "التجويد", goal: String = "أحكام المد", steps: String = "تمهيد · عرض · تقويم") =
        Qa173Lesson.Lesson(subject, "2026-12-20", goal, "سبورة", steps, "أسئلة شفوية")

    @Test fun subjectGoalAndStepsAreRequired() {
        assertNull(Qa173Lesson.validate(lesson()))
        assertEquals("المادة مطلوبة.", Qa173Lesson.validate(lesson(subject = "  ")))
        assertEquals("الهدف مطلوب.", Qa173Lesson.validate(lesson(goal = "")))
        assertEquals("الخطوات مطلوبة.", Qa173Lesson.validate(lesson(steps = "")))
    }

    @Test fun exportHasEveryFieldInOrder() {
        val out = Qa173Lesson.export(lesson())
        val lines = out.split("\n")
        assertEquals("تحضير درس", lines[0])
        assertEquals("المادة: التجويد", lines[1])
        assertEquals("التاريخ: 2026-12-20", lines[2])
        assertEquals("الهدف: أحكام المد", lines[3])
        assertEquals("الوسائل: سبورة", lines[4])
        assertEquals("الخطوات: تمهيد · عرض · تقويم", lines[5])
        assertEquals("التقويم: أسئلة شفوية", lines[6])
    }

    @Test fun exportKeepsEmptyFieldsSoThePrintedPageIsWhole() {
        val l = Qa173Lesson.Lesson("التوحيد", "", "معنى الشهادة", "", "شرح", "")
        val out = Qa173Lesson.export(l)
        assertTrue(out.contains("التاريخ: "))
        assertTrue(out.contains("الوسائل: "))
        assertEquals(7, out.split("\n").size)
    }

    @Test fun filledCountsTheFields() {
        assertEquals(6, Qa173Lesson.filled(lesson()))
        assertEquals(3, Qa173Lesson.filled(Qa173Lesson.Lesson("ت", "", "ه", "", "خ", "")))
    }
}
