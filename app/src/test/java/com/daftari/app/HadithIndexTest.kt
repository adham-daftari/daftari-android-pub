package com.daftari.app

import com.daftari.app.library.Hadith2
import com.daftari.app.library.HadithIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** KNOW-37: الفهرس متولّد من البيانات، ومفيش سجل بيتسقط، والباب بلا اسم ليه خانة. */
class HadithIndexTest {

    private fun rec(book: String, kitab: String, bab: String?, number: Int) =
        Hadith2.Rec(book, kitab, bab, number, 1, "متن", null)

    private val recs = listOf(
        rec("bukhari", "بدء الوحي", "باب كيف كان بدء الوحي", 1),
        rec("bukhari", "بدء الوحي", "باب كيف كان بدء الوحي", 2),
        rec("bukhari", "بدء الوحي", "باب آخر", 3),
        rec("bukhari", "الإيمان", null, 4),
        rec("bukhari", "الإيمان", "  ", 5),
        rec("muslim", "الإيمان", "باب الإيمان", 1),
    )

    @Test
    fun everyRecordLandsInTheIndex() {
        val idx = HadithIndex.build(recs)
        assertEquals("الفهرس ضيّع سجلات", recs.size, HadithIndex.total(idx))
        assertEquals(2, idx.size) // كتابان
    }

    @Test
    fun babsAreCountedPerKitab() {
        val idx = HadithIndex.build(recs)
        val bukhari = idx.first { it.id == "bukhari" }
        assertEquals(5, bukhari.total)
        val wahi = bukhari.kitabs.first { it.name == "بدء الوحي" }
        assertEquals(3, wahi.total)
        assertEquals(2, wahi.babs.size)
        assertEquals(2, wahi.babs.first { it.name == "باب كيف كان بدء الوحي" }.count)
    }

    // ٢٠ ديسمبر ٢٠٢٦ — الترتيب بترتيب المصدر (`seq`) مش أبجديًا.
    // ده اللي كان بيخلي الفهرس يعرض الأبواب أبجديًا بدل ترتيب المصحف.
    private fun recSeq(book: String, kitab: String, bab: String?, number: Int, seq: Int?) =
        Hadith2.Rec(book, kitab, bab, number, 1, "متن", null, seq)

    @Test
    fun babsFollowSourceOrderNotAlphabet() {
        val r = listOf(
            recSeq("bukhari", "الإيمان", "باب ز", 1, 1),
            recSeq("bukhari", "الإيمان", "باب أ", 2, 2),
            recSeq("bukhari", "الإيمان", "باب م", 3, 3),
        )
        val babs = HadithIndex.build(r).first { it.id == "bukhari" }.kitabs.first().babs
        assertEquals(listOf("باب ز", "باب أ", "باب م"), babs.map { it.name })
    }

    @Test
    fun babWithoutSeqStaysNextToItsNeighbour() {
        val r = listOf(
            recSeq("bukhari", "الإيمان", "باب أول", 1, 1),
            recSeq("bukhari", "الإيمان", "باب بلا ترتيب", 2, null),
            recSeq("bukhari", "الإيمان", "باب آخر", 3, 9),
        )
        val babs = HadithIndex.build(r).first { it.id == "bukhari" }.kitabs.first().babs
        assertEquals(listOf("باب أول", "باب بلا ترتيب", "باب آخر"), babs.map { it.name })
    }

    @Test
    fun kitabsFollowSourceOrderNotAlphabet() {
        val r = listOf(
            recSeq("bukhari", "كتاب ز", "باب ١", 1, 1),
            recSeq("bukhari", "كتاب أ", "باب ٢", 2, 2),
        )
        val kitabs = HadithIndex.build(r).first { it.id == "bukhari" }.kitabs
        assertEquals(listOf("كتاب ز", "كتاب أ"), kitabs.map { it.name })
    }

    @Test
    fun babWithoutNameIsRecordedNotDropped() {
        val idx = HadithIndex.build(recs)
        val iman = idx.first { it.id == "bukhari" }.kitabs.first { it.name == "الإيمان" }
        val none = iman.babs.firstOrNull { it.name == HadithIndex.NO_BAB }
        assertTrue("الباب بلا اسم اتسقط", none != null)
        assertEquals(2, none!!.count) // null + مسافات
    }

    @Test
    fun emptyInputGivesEmptyIndex() {
        assertEquals(0, HadithIndex.build(emptyList()).size)
        assertEquals(0, HadithIndex.total(emptyList()))
    }

    @Test
    fun babsOfReturnsFlattenedList() {
        val babs = HadithIndex.babsOf(HadithIndex.build(recs), "bukhari")
        assertEquals(3, babs.size) // بابان في «بدء الوحي» + «بلا باب» في «الإيمان»
    }
}

/** KNOW-37: الشاشة نفسها بتبني من السجلات (ستَب Ui — الغرض بناء الشجرة بلا أصول). */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [33])
class HadithIndexScreenSmokeTest {

    @org.junit.Test
    fun screenBuildsBookListFromRecords() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.daftari.app.library.HadithIndexScreen.recordsOverride = { _, b ->
            if (b == "bukhari") listOf(
                com.daftari.app.library.Hadith2.Rec("bukhari", "بدء الوحي", "باب أول", 1, 1, "متن", null),
                com.daftari.app.library.Hadith2.Rec("bukhari", "بدء الوحي", "باب تاني", 2, 1, "متن", null)
            ) else emptyList()
        }
        try {
            // لازم الشاشة تكون متعلّقة بـActivity عشان requireContext تشتغل
            val act = org.robolectric.Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java).setup().get()
            val f = com.daftari.app.library.HadithIndexScreen()
            act.supportFragmentManager.beginTransaction().add(android.R.id.content, f).commitNow()
            val v = f.requireView()
            org.junit.Assert.assertNotNull("الشاشة ما بنتش", v)
            val scroll = v as android.widget.ScrollView
            val col = scroll.getChildAt(0) as android.widget.LinearLayout
            // عنوان + سطر شرح + كتاب واحد على الأقل
            org.junit.Assert.assertTrue("الشاشة فاضية: ${col.childCount}", col.childCount >= 3)
        } finally {
            com.daftari.app.library.HadithIndexScreen.recordsOverride = null
        }
    }
}
