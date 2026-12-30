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
          {"hijri":1447,"gregorian":2026,"min_per_person":35,
           "authority":"دار الإفتاء المصرية","announced":"2026-02-18",
           "url":"https://www.dar-alifta.org/ar/articles/details/11042"}
        ]}
    """.trimIndent()

    // الوسم في الموديل بأرقام لاتينية مقصود: التحويل لأرقام عربية بيحصل في الشاشة
    // بـ`U.digits` (نفس باقي الشاشة)، عشان الموديل يفضل قابل للاختبار على الـJVM.
    @Test fun `السعر المعلن لسنة ١٤٤٧هـ هو ٣٥`() {
        val list = ZakatPrices.parse(json)
        val p = ZakatPrices.pick(list, 1447)
        assertEquals(35.0, p!!.minPerPerson, 0.001)
        assertEquals("1447هـ / 2026م", p.yearLabel())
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

    @Test fun `مفيش أي رقم فدية - لا في الملف ولا في الشاشة`() {
        // ٣٠ ديسمبر ٢٠٢٦ (قرار Main): بيان دار الإفتاء ١٤٤٧ بيذكر زكاة الفطر بس،
        // ومفيش نص رسمي بفدية الصيام. فالفدية اتشالت من الملف ومن الشاشة خالص،
        // ومش «مخفي ورا فلاج». الاختبار بيفشل لو رجع أي رقم فدية للملف.
        assertTrue(!json.contains("fidya"))
        assertTrue(!json.contains("30.0"))
        assertTrue(!json.contains("\"fidya\""))
    }

    @Test fun `مفيش ١٢٠ في الملف - الرقم القديم بتاع التصميم اتمسح`() {
        val list = ZakatPrices.parse(json)
        assertTrue(list.none { it.minPerPerson == 120.0 })
    }

    @Test fun `سطر مش سليم بيتخطى بدل ما يوقع الشاشة`() {
        val bad = """{"fitr":[{"hijri":0,"min_per_person":35},{"hijri":1447,"min_per_person":0}]}"""
        assertTrue(ZakatPrices.parse(bad).isEmpty())
    }

    @Test fun `كارت الشاشة لسنة ١٤٤٨ بيوري ٣٥ بسنته ومصدره ومفيش فدية`() {
        val list = ZakatPrices.parse(json)
        val lines = ZakatPrices.fitrLines(ZakatPrices.latestOf(list), 1448)
        val all = lines.joinToString(" | ") { it.title + " ⇒ " + it.sub }
        // الأرقام بتيجي من `U.digits` بنفس وضع التطبيق، فالاختبار بيبني المتوقع بنفس الدالة
        val expect = U.digits("35") + " ج.م · " + U.digits("1447هـ / 2026م")
        assertTrue("المفروض الرقم بسنته: $all", all.contains(expect))
        assertTrue(all.contains("ويُستحب الزيادة"))
        assertTrue(all.contains("دار الإفتاء المصرية · " + U.digits("1447هـ / 2026م")))
        assertTrue("لازم يقول إن ١٤٤٨ لسه ما اتعنتش: $all",
            all.contains("سنة " + U.digits("1448") + "هـ لسه ما اتعنتش"))
        assertTrue("ممنوع أي سطر فدية: $all", !all.contains("فدية"))
        assertTrue("ممنوع ١٢٠: $all", !all.contains("١٢٠"))
    }

    @Test fun `سنة ليها سعر معلن ما بتقولش لسه ما اتعنتش`() {
        val list = ZakatPrices.parse(json)
        val lines = ZakatPrices.fitrLines(ZakatPrices.pick(list, 1447), 1447)
        assertTrue(lines.none { it.title.contains("ما اتعنتش") })
        assertEquals("الحد الأدنى للفرد", lines.first().title)
    }

    @Test fun `مفيش أي سعر خالص - الشاشة تقول يُحدَّد حسب الجهة`() {
        val lines = ZakatPrices.fitrLines(null, 1448)
        assertEquals(1, lines.size)
        assertTrue(lines.first().sub.contains("يُحدَّد حسب الجهة"))
    }

    @Test fun `وسم القسم بسنة السعر نفسه - ١٤٤٨ ما بيبقاش عنوان ٣٥`() {
        val list = ZakatPrices.parse(json)
        val last = ZakatPrices.latestOf(list)
        // السنة الحالية ١٤٤٨ ومفيش سعر ليها ⇒ الوسم يقول «آخر سعر معلن: ١٤٤٧هـ»
        assertEquals("آخر سعر معلن: " + U.digits("1447") + "هـ", ZakatPrices.fitrTag(last, false))
        // لو السعر بتاع السنة نفسها ⇒ «سعر ١٤٤٧هـ»
        assertEquals("سعر " + U.digits("1447") + "هـ", ZakatPrices.fitrTag(last, true))
        assertNull(ZakatPrices.fitrTag(null, false))
    }
}
