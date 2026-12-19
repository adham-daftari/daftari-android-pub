package com.daftari.app

import com.daftari.app.ui.home.Mihrab
import org.junit.Assert.assertEquals
import org.junit.Test

/** العدّاد: الفرق بالمللي ثانية، والأرقام غربية افتراضيًا. */
class CountdownTest {
    private fun strip(s: String) = s.replace("\u2066", "").replace("\u2069", "")

    @Test fun fiftySixMinutes() {
        assertEquals("باقي 56 دقيقة", strip(Mihrab.leftText(56L * 60_000L, false)))
    }
    @Test fun hoursAndMinutes() {
        assertEquals("باقي ساعتان و3 دقائق", strip(Mihrab.leftText((2 * 60 + 3) * 60_000L, false)))
    }
    @Test fun oneHourOneMinute() {
        assertEquals("باقي ساعة ودقيقة", strip(Mihrab.leftText(61L * 60_000L, false)))
    }
    @Test fun lessThanMinute() {
        assertEquals("أقل من دقيقة", strip(Mihrab.leftText(30_000L, false)))
    }
    @Test fun arabicDigitsWhenAsked() {
        // U.digits بيحترم المفتاح العام U.arabicMode، فالتحويل لازم يتفعّل الأول
        val old = U.arabicMode
        U.arabicMode = true
        try { assertEquals("باقي ٥٦ دقيقة", strip(Mihrab.leftText(56L * 60_000L, true))) } finally { U.arabicMode = old }
    }
    @Test fun secondsNotTreatedAsMilliseconds() {
        // الحالة اللي كشفت العيب: 56 دقيقة محسوبة كأنها ثوانٍ كانت تطلع «00 دقيقة»
        assertEquals("أقل من دقيقة", strip(Mihrab.leftText(56L * 60L, false)))
    }

    @Test fun thirtyEightMinutes() {
        // الحالة اللي اتشافت على الجهاز: «38g دقيقة»
        assertEquals("باقي 38 دقيقة", strip(Mihrab.leftText(38L * 60_000L, false)))
    }

    @Test fun noIsolateMarksInAnyCountdown() {
        // علامات العزل U+2066/U+2069 كانت بتطلع شكل حرف g ملزوق في الدقات الصغيرة
        for (m in listOf(1L, 38L, 56L, 59L, 60L, 61L, 125L, 600L)) {
            for (ar in listOf(false, true)) {
                val t = Mihrab.leftText(m * 60_000L, ar)
                assertEquals("عزل في «$t»", -1, t.indexOf('\u2066'))
                assertEquals("عزل في «$t»", -1, t.indexOf('\u2069'))
            }
        }
    }
}
