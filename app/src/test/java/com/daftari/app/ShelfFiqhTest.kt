package com.daftari.app

import com.daftari.app.library.SHELF_FIQH_CAUTION
import com.daftari.app.library.SHELF_FIQH_MISSING
import com.daftari.app.library.SHELF_FIQH_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٣ — رفّ الفقه المقارن والخلاف.
 * كل كتاب في الرفّ موجود فعلًا في الحزمة، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع»، ولا نص شرعي من عندنا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfFiqhTest {

    private val bundled = listOf("zad1", "zad2", "zad3", "zad4", "zad5")
    private val knownMissing = listOf("بداية المجتهد", "المغني لابن قدامة", "المجموع شرح المهذب", "المحلى بالآثار", "شرح معاني الآثار", "نيل الأوطار")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_FIQH_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_FIQH_NOTE.contains("ولا يفتي في مسألة"))
        assertTrue(SHELF_FIQH_NOTE.contains("لا يقارن بين المذاهب"))
        assertTrue(SHELF_FIQH_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم يمنع الترجيح", SHELF_FIQH_CAUTION.contains("ولا يرجّح"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_FIQH_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_FIQH_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue("لازم ينفي عرض خلاف فقهي من عندنا", SHELF_FIQH_MISSING.contains("ولا نعرض خلافًا فقهيًا من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none { SHELF_FIQH_MISSING.contains(it) || SHELF_FIQH_NOTE.contains(it) })
    }

    @Test fun everyListedBookExistsInTheBundle() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val raw = ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = org.json.JSONArray(raw)
        val ids = (0 until arr.length()).map { arr.getJSONObject(it).getString("id") }.toSet()
        val missing = bundled.filter { it !in ids }
        assertTrue("كتب في الرفّ غير موجودة في الحزمة: $missing", missing.isEmpty())
        bundled.forEach { id ->
            assertTrue("ملف الكتاب $id غير موجود", ctx.assets.open("books/w_$id.json").available() > 0)
        }
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_fiqh", 11000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ الفقه المقارن والخلاف") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("قسم الهدي النبوي غير ظاهر", texts.any { it.contains("الهدي النبوي وأبواب الأحكام") })
        assertTrue("زاد المعاد غير ظاهر", texts.any { it.contains("زاد المعاد") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("لا يقارن بين المذاهب") || it.contains("لا يعرض مقارنة") })
        knownMissing.forEach { t -> assertTrue("الكتاب الناقص «$t» غير مسجَّل", texts.any { it.contains(t) }) }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheAqidaShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 26000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("رفّ الفقه المقارن والخلاف") })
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
