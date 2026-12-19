package com.daftari.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class UtilTest {
    /**
     * التحويل للعربية بيحصل لما المستخدم يفعّل الإعداد (arabicMode). الافتراضي بقى أرقام غربية
     * بقرار المستخدم (10 ديسمبر 2026: «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢»)، فالاختبار بيفعّل
     * الوضع بنفسه عشان يختبر التحويل نفسه مش حالة الإعداد.
     */
    @Test fun digitsToArabic() {
        val before = U.arabicMode
        U.arabicMode = true
        try {
            assertEquals("٠١٢٣٤٥٦٧٨٩", U.digits("0123456789", true))
            assertEquals("١٢:٣٠", U.digits("12:30", true))
        } finally { U.arabicMode = before }
    }
    @Test fun digitsWesternPassthrough() {
        assertEquals("12:30", U.digits("12:30", false))
        assertEquals("", U.digits("", true))
    }
    @Test fun toMinutesValid() {
        assertEquals(90, U.toMinutes("1:30"))
        assertEquals(0, U.toMinutes("0:00"))
        assertEquals(1439, U.toMinutes("23:59"))
    }
    @Test fun toMinutesInvalid() {
        assertNull(U.toMinutes("24:00"))
        assertNull(U.toMinutes("10:60"))
        assertNull(U.toMinutes("abc"))
        assertNull(U.toMinutes(""))
    }
    @Test fun weekdayKnownDate() {
        assertEquals("الثلاثاء", U.weekday(LocalDate.of(2026, 12, 8)))
        assertEquals("الاثنين", U.weekday(LocalDate.of(2026, 6, 1)))
    }
    @Test fun parseRoundTrip() {
        val d = LocalDate.of(2026, 3, 15)
        assertEquals(d, U.parse(U.today().let { d.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd")) }))
    }
    @Test fun gregorianLabel() {
        val before = U.arabicMode
        try {
            U.arabicMode = false
            assertEquals("8 ديسمبر 2026 م", U.gregorian(LocalDate.of(2026, 12, 8), false))
            U.arabicMode = true
            assertEquals("٨ ديسمبر ٢٠٢٦ م", U.gregorian(LocalDate.of(2026, 12, 8), true))
        } finally { U.arabicMode = before }
    }
}
