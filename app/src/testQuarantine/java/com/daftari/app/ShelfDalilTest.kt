package com.daftari.app

import com.daftari.app.library.SHELF_DALIL_CAUTION
import com.daftari.app.library.SHELF_DALIL_MISSING
import com.daftari.app.library.SHELF_DALIL_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٩٠ — أدلّة القراءة الموصى بها.
 * بطاقات فقط: كل بطاقة داخلية تفتح رفًّا موجودًا فعلًا، والروابط الخارجية التي تحقّقنا منها فقط،
 * ولا نص شرعي ولا توصية منسوبة للمستخدم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfDalilTest {

    private val shelves = listOf("shelf_aqida", "shelf_tafsir", "shelf_hadith", "shelf_fiqh", "shelf_tazkiya", "shelf_siyar", "shelf_lugha", "shelf_usul")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_DALIL_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_DALIL_NOTE.contains("تزكية كتاب"))
        assertTrue(SHELF_DALIL_NOTE.contains("ولا فتوى"))
        assertTrue("الدليل لازم ينسب الترتيب للمساعد", SHELF_DALIL_NOTE.contains("الترتيب والوصف من عند المساعد"))
        assertTrue("الدليل لازم ينفي الفتوى", SHELF_DALIL_NOTE.contains("ولا فتوى"))
        assertTrue(SHELF_DALIL_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم يبيّن إن الروابط الخارجية مسؤولية أصحابها", SHELF_DALIL_CAUTION.contains("محتواها عند أصحابها وليس عندنا"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_DALIL_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_DALIL_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(SHELF_DALIL_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none {
            SHELF_DALIL_MISSING.contains(it) || SHELF_DALIL_NOTE.contains(it) || SHELF_DALIL_CAUTION.contains(it)
        })
    }

    @Test fun everyInternalCardOpensARealShelf() {
        for (m in shelves) {
            val f = com.daftari.app.library.LibScreenFragment.make(m)
            assertTrue("الرفّ $m مش موجود", f != null)
        }
    }

    @Test fun externalLinksAreOnlyVerifiedWikisourcePages() {
        for (u in listOf(com.daftari.app.library.DALIL_URL_ZAD, com.daftari.app.library.DALIL_URL_QISAS, com.daftari.app.library.DALIL_URL_ADAB)) {
            assertTrue("الرابط لازم يكون على ويكي مصدر: $u", u.startsWith("https://ar.wikisource.org/wiki/"))
        }
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_dalil", 20000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("أدلّة القراءة الموصى بها") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("قسم الأدلّة الداخلية غير ظاهر", texts.any { it.contains("أدلّة داخل التطبيق") })
        assertTrue("دليل العقيدة غير ظاهر", texts.any { it.contains("دليل العقيدة والسنة") })
        assertTrue("قسم الروابط الخارجية غير ظاهر", texts.any { it.contains("روابط خارجية تحقّقنا منها") })
        assertTrue("زاد المعاد كرابط غير ظاهر", texts.any { it.contains("زاد المعاد في هدي خير العباد") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("محتواها عند أصحابها وليس عندنا") })
        assertTrue("ما يجوزش ننسب قرارًا للمستخدم", texts.none { it.contains("صاحب المشروع") || it.contains("بقرارك") || it.contains("بطلبك") })
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheUlumShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 30000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("أدلّة القراءة الموصى بها") })
    }

    private fun open(a: MainActivity, mode: String, listHeight: Int): List<String> {
        val frag = com.daftari.app.library.LibScreenFragment.make(mode)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, frag).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(1780, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, 1780)
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val rv = findRecycler(root)
        if (rv != null) {
            rv.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(listHeight, android.view.View.MeasureSpec.EXACTLY))
            rv.layout(0, 0, w, listHeight)
            repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        }
        return collectTexts(root)
    }

    private fun findRecycler(v: android.view.View): androidx.recyclerview.widget.RecyclerView? {
        if (v is androidx.recyclerview.widget.RecyclerView) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findRecycler(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun collectTexts(v: android.view.View): List<String> {
        val out = ArrayList<String>()
        fun walk(x: android.view.View) {
            when (x) {
                is android.widget.TextView -> out.add(x.text?.toString() ?: "")
                is android.view.ViewGroup -> for (i in 0 until x.childCount) walk(x.getChildAt(i))
            }
        }
        walk(v)
        return out
    }
}
