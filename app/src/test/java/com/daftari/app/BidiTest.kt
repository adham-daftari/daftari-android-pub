package com.daftari.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * اختبار `U.bidi` — بيثبت الحالات اللي الإصلاح بيتعامل معاها.
 *
 * **مفيش عزل على نص عربي خالص أو أرقام خالص.** **فيه عزل على أي مقطع فيه حرف لاتيني،
 * أو رقم + محرف محايد (`/` · `%` · `.` · `-`).** العزل بـU+2066 (LRI) وU+2069 (PDI).
 */
class BidiTest {
    private val L = "\u2066"
    private val P = "\u2069"

    @Test fun `تاريخ هجري - أرقام وعربي بلا عزل`() =
        assertEquals("1447 هـ", U.bidi("1447 هـ"))

    @Test fun `رقم خالص بلا عزل`() =
        assertEquals("1447", U.bidi("1447"))

    @Test fun `نسبة بلا حرف لاتيني - بلا عزل`() =
        assertEquals("45%", U.bidi("45%"))

    @Test fun `كسر بلا حرف لاتيني - بلا عزل`() =
        assertEquals("1/8", U.bidi("1/8"))

    @Test fun `رقم إصدار بلا حرف لاتيني - بلا عزل`() =
        assertEquals("3.65.0", U.bidi("3.65.0"))

    @Test fun `مقطع لاتيني بحت بيتعزل`() =
        assertEquals("$L Al-Fatiha $P".replace(" ", ""), U.bidi("Al-Fatiha"))

    @Test fun `مختلط - المقطع اللاتيني والأرقام اللي معاه بيتعزلوا مع بعض`() =
        assertEquals("الإصدار ${L}3.65.0 build 122$P", U.bidi("الإصدار 3.65.0 build 122"))

    @Test fun `مسار فيه شرطة سفلية بيتعزل كمقطع واحد`() =
        assertEquals("$L pages/quran_page_map.sqlite3$P".replace(" ", ""), U.bidi("pages/quran_page_map.sqlite3"))

    @Test fun `بصمة سداسية عشرية بتتعزل`() =
        assertEquals("$L f51d0c6b $P".replace(" ", ""), U.bidi("f51d0c6b"))

    @Test fun `عربي خالص بلا عزل`() =
        assertEquals("سورة الفاتحة", U.bidi("سورة الفاتحة"))

    @Test fun `عربي بأرقام عربية بلا عزل`() =
        assertEquals("سورة ٢، آية ٣", U.bidi("سورة ٢، آية ٣"))

    @Test fun `النص ما بيتغيّرش - العزل علامات عرض بس`() {
        val src = "الإصدار 3.65.0 build 122 · pages/quran_page_map.sqlite3"
        val out = U.bidi(src)
        assertTrue("العزل شال حروف", out.replace(L, "").replace(P, "") == src)
    }
}
