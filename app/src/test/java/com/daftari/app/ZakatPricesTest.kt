package com.daftari.app

import com.daftari.app.zakat.ZakatPrices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٣٠ ديسمبر ٢٠٢٦ — **سعر زكاة الفطر: ٣٥ جنيهًا حد أدنى (دار الإفتاء المصرية ١٤٤٧هـ/٢٠٢٦م)
 * بيتقرا من ملف الأسعار مش من رقم في الكود.**
 *
 * الاختبار بيقفل الحالتين اللي المستخدم هيشوفهم:
 *  - سنة ليها سعر معلن ⇒ رقمها ومصدرها وسنتها.
 *  - سنة لسه ما اتعنتش (١٤٤٨هـ) ⇒ مفيش سعر، والشاشة بتقول «يُحدَّد حسب الجهة».
 * وبيقفل كمان إن الرقم القديم بتاع التصميم (١٢٠) مش موجود في الملف.
 */
class ZakatPricesTest {
    private val json = """
        {"currency":"EGP","fitr":[
          {"hijri":1447,"gregorian":2026,"min_per_person":35,"fidya":30,"fidya_verified":false,
           "authority":"دار الإفتاء المصرية","announced":"2026-02-18",
           "url":"https://www.dar-alifta.org/ar/articles/details/11042"}
        ]}
    """.trimIndent()

    @Test fun `السعر المعلن لسنة ١٤٤٧هـ هو ٣٥`() {
        val list = ZakatPrices.parse(json)
        val p = ZakatPrices.pick(list, 1447)
        assertEquals(35.0, p!!.minPerPerson, 0.001)
        assertEquals("١٤٤٧هـ / ٢٠٢٦م", p.yearLabel())
        assertEquals("دار الإفتاء المصرية", p.authority)
    }

    @Test fun `سنة ١٤٤٨هـ لسه ما اتعنتش - مفيش سعر`() {
        val list = ZakatPrices.parse(json)
        assertNull(ZakatPrices.pick(list, 1448))
    }

    @Test fun `آخر سعر معلن بيتعرض بسنته مش كإنه سعر السنة الحالية`() {
        val list = ZakatPrices.parse(json)
        val last = ZakatPrices.latestOf(list)!!
        assertEquals(1447, last.hijri)
        assertEquals(2026, last.gregorian)
    }

    @Test fun `فدية السنة دي موجودة بس مش معلّمة كمتأكدة`() {
        val p = ZakatPrices.pick(ZakatPrices.parse(json), 1447)!!
        assertEquals(30.0, p.fidya!!, 0.001)
        assertTrue(!p.fidyaVerified)
    }

    @Test fun `مفيش ١٢٠ في الملف - الرقم القديم بتاع التصميم اتمسح`() {
        val list = ZakatPrices.parse(json)
        assertTrue(list.none { it.minPerPerson == 120.0 })
    }

    @Test fun `سطر مش سليم بيتخطى بدل ما يوقع الشاشة`() {
        val bad = """{"fitr":[{"hijri":0,"min_per_person":35},{"hijri":1447,"min_per_person":0}]}"""
        assertTrue(ZakatPrices.parse(bad).isEmpty())
    }
}
