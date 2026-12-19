package com.daftari.app

import com.daftari.app.build.money.yearlyFactor
import com.daftari.app.build.money.thirdsOf
import com.daftari.app.build.money.yearlyOf
import org.junit.Assert.*
import org.junit.Test

/**
 * **إجمالي الالتزامات: كل تكرار مدعوم بيتحسب، والمجهول مش بيتخمّن.**
 *
 * العيب اللي الاختبار ده بيحرسه (`Money27`): الإجمالي السنوي كان **الشهري × ١٢ بس**،
 * فالكفالات الربع سنوية والسنوية كانت **بتسقط من الإجمالي بالكامل**.
 *
 * مثال المالك: **٣٠٠ شهري + ١٢٠٠ ربع سنوي + ٦٠٠ سنوي = ٩٠٠٠** في السنة
 * (٣٠٠×١٢ + ١٢٠٠×٤ + ٦٠٠×١ = ٣٦٠٠ + ٤٨٠٠ + ٦٠٠).
 */
class MoneyTotalsTest {

    @Test fun ownerExample() {
        val total = yearlyOf(300.0, "شهري") + yearlyOf(1200.0, "ربع سنوي") + yearlyOf(600.0, "سنوي")
        assertEquals(9000.0, total, 0.001)
    }

    @Test fun fourFactors() {
        assertEquals(12, yearlyFactor("شهري"))
        assertEquals(4, yearlyFactor("ربع سنوي"))
        assertEquals(2, yearlyFactor("نصف سنوي"))
        assertEquals(1, yearlyFactor("سنوي"))
    }

    /** الحقل الفاضي = شهري، لأن ده الافتراضي المسجّل في نفس الشاشة */
    @Test fun blankIsMonthly() {
        assertEquals(12, yearlyFactor(""))
        assertEquals(3600.0, yearlyOf(300.0, ""), 0.001)
    }

    /** **التكرار المجهول = صفر، مش شهري.** الشاشة بتعدّهم وتقول كام واحد مش محسوب. */
    @Test fun unknownIsNotMonthly() {
        assertEquals(0, yearlyFactor("كل خميس"))
        assertEquals(0.0, yearlyOf(500.0, "كل خميس"), 0.001)
    }

    /** الإلتزام الشهري المعادل = السنوي ÷ ١٢ */
    @Test fun monthlyEquivalent() {
        val yearly = yearlyOf(300.0, "شهري") + yearlyOf(1200.0, "ربع سنوي") + yearlyOf(600.0, "سنوي")
        assertEquals(750.0, yearly / 12.0, 0.001)
    }

    /** **الأثلاث المعروضة لازم تجمع على الإجمالي بالقرش** — «333.33» ×٣ = ٩٩٩٫٩٩ والإجمالي ١٠٠٠. */
    @Test fun thirdsAddUpToTotal() {
        for (total in listOf(1000.0, 0.01, 999.99, 100.0, 3.0, 0.0, 1234.56)) {
            val (a, b, c) = thirdsOf(total)
            assertEquals("total=" + total, Math.round(total * 100.0) / 100.0, a + b + c, 1e-9)
        }
    }

    /** والفرق بين التلاتة أقل من قرش — التوزيع مش بيتحايل على الإجمالي */
    @Test fun thirdsAreEvenWithinAPiaster() {
        val (a, b, c) = thirdsOf(1000.0)
        assertEquals(333.33, a, 1e-9)
        assertEquals(333.33, b, 1e-9)
        assertEquals(333.34, c, 1e-9)
    }
}
