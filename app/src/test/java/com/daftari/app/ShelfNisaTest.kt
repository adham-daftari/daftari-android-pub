package com.daftari.app

import com.daftari.app.library.SHELF_NISA_CAUTION
import com.daftari.app.library.SHELF_NISA_MISSING
import com.daftari.app.library.SHELF_NISA_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٧ — رفّ نساء العلم.
 * الرفّ مدخل لكتب موجودة فعلًا، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع»، ولا ترجمة ولا اسم من عندنا،
 * ولا ترتيب نساء بفضل ولا حكم على أحد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfNisaTest {

    private val knownMissing = listOf("أخبار النساء", "الإصابة في تمييز الصحابة", "الطبقات الكبرى", "سير أعلام النبلاء", "الوافي بالوفيات")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_NISA_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_NISA_NOTE.contains("تزكية كتاب"))
        assertTrue(SHELF_NISA_NOTE.contains("ولا فتوى"))
        assertTrue("الرفّ لازم ينفي كتابة ترجمة من عندنا", SHELF_NISA_NOTE.contains("ولا نكتب ترجمة ولا اسمًا من عندنا"))
        assertTrue(SHELF_NISA_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم ينفي ترتيب النساء بفضل", SHELF_NISA_CAUTION.contains("ولا يرتّب النساء بفضل ولا بدرجة"))
        assertTrue("التنبيه لازم ينفي تفضيل امرأة على أخرى", SHELF_NISA_CAUTION.contains("ولا يفضّل امرأة على أخرى"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_NISA_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_NISA_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(SHELF_NISA_MISSING.contains("ولا نكتب ترجمة من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none {
            SHELF_NISA_MISSING.contains(it) || SHELF_NISA_NOTE.contains(it) || SHELF_NISA_CAUTION.contains(it)
        })
    }

    @Test fun existingSourcesAreInTheBundle() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue("ملف الأدب المفرد غير موجود", ctx.assets.open("books/adab.json").available() > 0)
        assertTrue("فهرس الحديث غير موجود", ctx.assets.open("hadith/index.json").available() > 0)
        for (k in listOf("bukhari", "muslim")) {
            assertTrue("كتاب الحديث $k مش مسجّل في المخزن", com.daftari.app.library.HadithStore.KEYS.contains(k))
            assertTrue("عنوان $k فاضي", com.daftari.app.library.HadithStore.label(k).isNotBlank())
        }
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_nisa", 9000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ نساء العلم") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("قسم الموجود غير ظاهر", texts.any { it.contains("أين تقرأ في التطبيق") })
        assertTrue("صحيح البخاري غير ظاهر", texts.any { it.contains("صحيح البخاري") })
        assertTrue("الأدب المفرد غير ظاهر", texts.any { it.contains("الأدب المفرد") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("ولا يفضّل امرأة على أخرى") })
        assertTrue("ما يجوزش ننسب قرارًا للمستخدم", texts.none { it.contains("صاحب المشروع") || it.contains("بقرارك") || it.contains("بطلبك") })
        knownMissing.forEach { t -> assertTrue("الكتاب الناقص «$t» غير مسجَّل", texts.any { it.contains(t) }) }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheNisaShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 30000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("رفّ نساء العلم") })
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
