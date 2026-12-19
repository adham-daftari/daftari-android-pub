package com.daftari.app

import com.daftari.app.library.SHELF_ULUM_CAUTION
import com.daftari.app.library.SHELF_ULUM_MISSING
import com.daftari.app.library.SHELF_ULUM_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٩ — رفّ العلوم والحضارة والرحلات.
 * الحالة الصادقة: لا كتاب مخصّص في التطبيق بعد، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع»،
 * ولا خبر ولا رقم من عندنا، ولا حكم على أمة ولا على شخص.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfUlumTest {

    private val knownMissing = listOf("الفهرست", "عيون الأنباء", "نزهة المشتاق", "رحلة ابن جبير", "ابن بطوطة", "المقدمة")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_ULUM_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_ULUM_NOTE.contains("تزكية كتاب"))
        assertTrue(SHELF_ULUM_NOTE.contains("ولا فتوى"))
        assertTrue("الرفّ لازم ينفي كتابة خبر من عندنا", SHELF_ULUM_NOTE.contains("ولا نكتب خبرًا ولا وصفًا ولا رقمًا من عندنا"))
        assertTrue(SHELF_ULUM_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم ينفي الحكم على الأمم والأشخاص", SHELF_ULUM_CAUTION.contains("ولا يحكم على أمة ولا على شخص"))
        assertTrue("التنبيه لازم ينفي ترجيح الأخبار", SHELF_ULUM_CAUTION.contains("ولا يرجّح بين الأخبار"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_ULUM_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_ULUM_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(SHELF_ULUM_MISSING.contains("ولا نكتب خبرًا من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none {
            SHELF_ULUM_MISSING.contains(it) || SHELF_ULUM_NOTE.contains(it) || SHELF_ULUM_CAUTION.contains(it)
        })
    }

    @Test fun noScienceBookIsClaimedToExist() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val idx = ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue("فهرس الكتب غير موجود", idx.length > 100)
        // الرفّ بيسجّل الكتب دي ناقصة، فلازم ما تكونش موجودة في الفهرس
        for (t in listOf("الفهرست", "رحلة ابن بطوطة", "نزهة المشتاق", "عيون الأنباء", "المقدمة")) {
            assertTrue("الكتاب «$t» مسجّل ناقص لكنه موجود في الفهرس", !idx.contains(t))
        }
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_ulum", 9000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ العلوم والحضارة والرحلات") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("الحالة الصادقة غير ظاهرة", texts.any { it.contains("لا يوجد في التطبيق كتاب مخصّص") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("ولا يحكم على أمة ولا على شخص") })
        assertTrue("ما يجوزش ننسب قرارًا للمستخدم", texts.none { it.contains("صاحب المشروع") || it.contains("بقرارك") || it.contains("بطلبك") })
        knownMissing.forEach { t -> assertTrue("الكتاب الناقص «$t» غير مسجَّل", texts.any { it.contains(t) }) }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheUlumShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 30000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("رفّ العلوم والحضارة والرحلات") })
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
