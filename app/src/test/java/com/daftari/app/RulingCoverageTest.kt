package com.daftari.app

import com.daftari.app.blk2.know.RulingParser
import com.daftari.app.blk2.know.Statement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * حقول المدقق الثلاثة في نموذج الأقوال: schools_covered · schools_absent · agreement_wording.
 *
 * القاعدة اللي البند بيطلبها: المسألة تبان ومعاها «٣ من ٤» والمذهب الغايب بالاسم،
 * وصياغة الاتفاق تتعرض **كما هي**. الاختبار بيثبت الحقلين موجودين، وبعدين بيثبت
 * إن المسألة القديمة اللي مفيهاش الحقول لسه بتتحسب من مواقفها (مفيش كسر للبيانات القديمة).
 */
class RulingCoverageTest {

    private val withFields = """
    {"statements":[{
      "id":"s1","topic":"باب الطهارة","question":"مسألة اختبار",
      "schools_covered":3,
      "schools_absent":["الحنبلي"],
      "agreement_wording":"اتفق الثلاثة على اشتراط النية، والحنبلي لم يرد له نص في المصدر.",
      "positions":[
        {"school":"الحنفي","position":"النية شرط","evidence":[]},
        {"school":"المالكي","position":"النية شرط","evidence":[]},
        {"school":"الشافعي","position":"النية شرط","evidence":[]}
      ]}]}
    """.trimIndent()

    private val withoutFields = """
    {"statements":[{
      "id":"s2","topic":"باب الصلاة","question":"مسألة قديمة",
      "positions":[
        {"school":"الحنفي","position":"أ","evidence":[]},
        {"school":"الشافعي","position":"ب","evidence":[]}
      ]}]}
    """.trimIndent()

    @Test
    fun declaredCoverageAndAbsentSchoolReachTheScreenModel() {
        val st = RulingParser.parse(withFields).single()
        assertEquals("العدد المعلن هو المرجع", 3, st.schoolsCovered)
        assertEquals("٣ من ٤", st.coveredLabel)
        assertEquals(listOf("الحنبلي"), st.absent)
        assertTrue("صياغة الاتفاق تتعرض كما هي", st.agreementWording.startsWith("اتفق الثلاثة"))
    }

    @Test
    fun oldDataWithoutTheFieldsStillComputesFromPositions() {
        val st = RulingParser.parse(withoutFields).single()
        assertEquals(2, st.schoolsCovered)
        assertEquals(listOf("المالكي", "الحنبلي"), st.absent)
        assertEquals("", st.agreementWording)
        assertTrue(st.differs)
    }

    @Test
    fun theBuilderRoundTripsTheThreeFields() {
        val json = RulingParser.build(
            "s3", "باب الزكاة", "سؤال",
            listOf(com.daftari.app.blk2.know.Position("الحنفي", "ق", emptyList())),
            covered = 3, absent = listOf("الحنبلي"), agreement = "صياغة معتمدة"
        )
        val st: Statement = RulingParser.parse(json).single()
        assertEquals(3, st.schoolsCovered)
        assertEquals(listOf("الحنبلي"), st.absent)
        assertEquals("صياغة معتمدة", st.agreementWording)
    }
}
