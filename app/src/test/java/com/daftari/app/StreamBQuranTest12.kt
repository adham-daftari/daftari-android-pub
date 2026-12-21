package com.daftari.app

import com.daftari.app.build.quran.Qa030Cycle
import com.daftari.app.build.quran.Qa034Budget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢١ ديسمبر ٢٠٢٦ — دورة الحافظ وميزانية الحفظ.
 *
 * كل تست هنا بيقفل عيبًا مقيسًا في الشاشة، والصيغة القديمة مكتوبة جنبه عشان لو حد
 * رجّعها التست يفشل ويقول ليه.
 */
class StreamBQuranTest12 {

    // ── ميزانية الحفظ: مجموع الأقسام = الطاقة ────────────────────────────
    @Test fun oldFormulaLostOneAyah() {
        // الصيغة القديمة: 21*40/100 = 8 و 21*40/100 = 8 و 21*20/100 = 4 → 20
        val old = 21 * 40 / 100 + 21 * 40 / 100 + 21 * 20 / 100
        assertEquals("الصيغة القديمة كانت بتضيّع آية", 20, old)
        assertEquals("الجديدة بتحافظ على الطاقة", 21, Qa034Budget.split(21, 40, 40).total)
    }

    @Test fun splitSumsToBudgetAlways() {
        for (total in listOf(0, 1, 7, 21, 60, 90, 123, 600)) {
            for (n in listOf(0, 10, 33, 40, 50, 70, 100)) {
                for (r in listOf(0, 10, 33, 40, 50, 70, 100)) {
                    val s = Qa034Budget.split(total, n, r)
                    assertEquals("total=$total n=$n r=$r", total, s.total)
                    assertTrue("مفيش قسم سالب", s.newAyahs >= 0 && s.nearAyahs >= 0 && s.farAyahs >= 0)
                }
            }
        }
    }

    @Test fun percentagesOverHundredAreNormalized() {
        val (n, r, f) = Qa034Budget.normalize(70, 50)
        assertEquals("المجموع ١٠٠ بعد التطبيع", 100, n + r + f)
        assertTrue("الجديد أكبر من القريب", n > r)
        assertTrue("البعيد مش سالب", f >= 0)
    }

    @Test fun zeroPercentagesFallBackToNew() {
        assertEquals(Triple(100, 0, 0), Qa034Budget.normalize(0, 0))
        assertEquals(21, Qa034Budget.split(21, 0, 0).newAyahs)
    }

    @Test fun daysPerJuzRoundsUp() {
        assertEquals(6, Qa034Budget.daysPerJuz(200, 36))   // 5.5 → 6
        assertEquals(0, Qa034Budget.daysPerJuz(200, 0))
        assertEquals(200, Qa034Budget.daysPerJuz(200, 1))
    }

    // ── دورة الحافظ: صف لكل يوم ─────────────────────────────────────────
    @Test fun oldPlanDroppedADay() {
        // القديمة: perDay = ceil(604/30) = 21 → عدد الصفوف = ceil(604/21) = 29
        val perDay = (604 + 30 - 1) / 30
        val oldRows = (604 + perDay - 1) / perDay
        assertEquals("الصيغة القديمة كانت بتعرض ٢٩ يوم من ٣٠", 29, oldRows)
        assertEquals("الجديدة ٣٠", 30, Qa030Cycle.plan(604, 30).size)
    }

    @Test fun planCoversEveryPageOnce() {
        for (days in listOf(1, 7, 15, 30, 60, 90)) {
            val plan = Qa030Cycle.plan(604, days)
            assertEquals("days=$days", days, plan.size)
            assertEquals("البداية من ١", 1, plan.first().fromPage)
            assertEquals("النهاية ٦٠٤", 604, plan.last().toPage)
            assertEquals("مجموع الصفحات", 604, plan.sumOf { it.pages })
            for (i in 1 until plan.size) {
                assertEquals("مفيش فجوة عند اليوم ${i + 1}", plan[i - 1].toPage + 1, plan[i].fromPage)
            }
        }
    }

    @Test fun planHandlesMoreDaysThanPages() {
        val plan = Qa030Cycle.plan(5, 10)
        assertEquals(10, plan.size)
        assertEquals(5, plan.sumOf { it.pages })
        assertTrue("في أيام فاضية", plan.count { it.empty } > 0)
        assertFalse("مش كلها فاضية", plan.all { it.empty })
    }

    @Test fun planTruncatesWithoutLying() {
        val plan = Qa030Cycle.plan(604, 900, maxRows = 400)
        assertEquals(400, plan.size)
        assertTrue("الصفوف المعروضة ما بتتجاوزش الإجمالي", plan.sumOf { it.pages } <= 604)
        assertTrue("فيها صفحات", plan.sumOf { it.pages } > 0)
    }

    @Test fun perDayMatchesCeiling() {
        assertEquals(21, Qa030Cycle.perDay(604, 30))
        assertEquals(604, Qa030Cycle.perDay(604, 1))
        assertEquals(1, Qa030Cycle.perDay(604, 604))
    }

    @Test fun emptyInputsDoNotCrash() {
        assertEquals(1, Qa030Cycle.plan(0, 1).size)
        assertEquals(0, Qa030Cycle.plan(0, 1).sumOf { it.pages })
        assertEquals(1, Qa030Cycle.plan(604, 0).size.coerceAtLeast(1))
    }
}
