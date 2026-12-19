package com.daftari.app

import com.daftari.app.library.SearchAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * هيد نتيجة البحث بيتكبّر من المفتاح الطبيعي، والمفتاح الخام ما بيظهرش على الشاشة.
 *
 * قبل التعديل، الشاشة كانت بتطبع `bukhari|كتاب الأنبياء|3148|1` تحت كل نتيجة — نص تقني
 * في وش المستخدم. وبعد التعديل بقت تطبع «صحيح البخاري • كتاب الأنبياء • رقم 3148».
 */
class SearchHeadLineTest {

    private fun hit(kind: String, srcKey: String, sura: String? = null, page: Int? = null, number: Int? = null) =
        SearchAll.Hit(kind = kind, srcKey = srcKey, ref = "", suraName = sura, page = page, text = "نص", number = number, duaOnly = false)

    @Test
    fun hadithHeaderComesFromTheKey() {
        val line = SearchAll.headLine(hit("bukhari", "bukhari|كتاب الأنبياء|3148|1", number = 3148))
        assertEquals("صحيح البخاري • كتاب الأنبياء • رقم 3148", line)
        assertFalse("المفتاح الخام ما بيظهرش", line.contains("|"))
    }

    @Test
    fun quranAndAdhkarKeysHaveNoBookPart() {
        val quran = SearchAll.headLine(hit("quran", "quran:1:1", sura = "الفاتحة", page = 1))
        assertEquals("المصحف • الفاتحة • صفحة 1", quran)
        assertFalse(quran.contains("|"))
        val adhkar = SearchAll.headLine(hit("adhkar", "adhkar:dhikr-011", number = 5964))
        assertEquals("الأذكار • رقم 5964", adhkar)
        assertFalse(adhkar.contains("|"))
    }

    @Test
    fun digitsFollowTheCaller() {
        val ar = SearchAll.headLine(hit("muslim", "muslim|المقدمة|1|1", number = 1)) { d ->
            d.map { if (it in '0'..'9') ('٠' + (it - '0')) else it }.joinToString("")
        }
        assertTrue(ar.endsWith("رقم ١"))
    }
}
