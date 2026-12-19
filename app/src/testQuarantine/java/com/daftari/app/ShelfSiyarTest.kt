package com.daftari.app

import com.daftari.app.library.SHELF_SIYAR_CAUTION
import com.daftari.app.library.SHELF_SIYAR_MISSING
import com.daftari.app.library.SHELF_SIYAR_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٣ — رفّ السير والتراجم والتاريخ.
 * كل كتاب في الرفّ موجود فعلًا في الحزمة، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع»، ولا نص شرعي من عندنا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfSiyarTest {


    private val knownMissing = listOf("سيرة ابن هشام", "البداية والنهاية", "الطبقات الكبرى", "سير أعلام النبلاء", "تاريخ الرسل والملوك")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_SIYAR_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_SIYAR_NOTE.contains("تزكية كتاب"))
        assertTrue(SHELF_SIYAR_NOTE.contains("ولا فتوى"))
        assertTrue(SHELF_SIYAR_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم ينفي التصحيح والترجيح من عندنا", SHELF_SIYAR_CAUTION.contains("ولا يصحّحها") && SHELF_SIYAR_CAUTION.contains("ولا يرجّحها"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_SIYAR_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_SIYAR_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none { SHELF_SIYAR_MISSING.contains(it) || SHELF_SIYAR_NOTE.contains(it) })
    }

    @Test fun sourcesAreReachableModes() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue("ملف قصص الأنبياء غير موجود", ctx.assets.open("books/qisas.json").available() > 0)
        assertTrue("ملف الأدب المفرد غير موجود", ctx.assets.open("books/adab.json").available() > 0)
        for (id in listOf("zad1", "zad5")) assertTrue("ملف $id غير موجود", ctx.assets.open("books/w_$id.json").available() > 0)
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_siyar", 9000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ السير والتراجم والتاريخ") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("قسم السيرة غير ظاهر", texts.any { it.contains("السيرة النبوية") })
        assertTrue("زاد المعاد غير ظاهر", texts.any { it.contains("زاد المعاد") })
        assertTrue("قصص الأنبياء غير ظاهر", texts.any { it.contains("قصص الأنبياء") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("ولا يصحّحها") })
        assertTrue("ما يجوزش ننسب قرارًا للمستخدم", texts.none { it.contains("صاحب المشروع") || it.contains("بقرارك") || it.contains("بطلبك") })
        knownMissing.forEach { t -> assertTrue("الكتاب الناقص «$t» غير مسجَّل", texts.any { it.contains(t) }) }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheAqidaShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 26000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("رفّ السير والتراجم والتاريخ") })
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
