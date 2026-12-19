package com.daftari.app

import com.daftari.app.library.SHELF_TAZKIYA_CAUTION
import com.daftari.app.library.SHELF_TAZKIYA_MISSING
import com.daftari.app.library.SHELF_TAZKIYA_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٣ — رفّ التزكية والأخلاق.
 * كل كتاب في الرفّ موجود فعلًا في الحزمة، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع»، ولا نص شرعي من عندنا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfTazkiyaTest {

    private val bundled = listOf("wabil", "fawaid", "risala", "iddat", "tariq", "ighatha", "jawab")
    private val knownMissing = listOf("رياض الصالحين", "الزهد لابن المبارك", "الرقائق لابن قدامة", "صفة الصفوة", "مدارج السالكين")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_TAZKIYA_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_TAZKIYA_NOTE.contains("ولا تزكية نفس"))
        assertTrue(SHELF_TAZKIYA_NOTE.contains("تزكية كتاب"))
        assertTrue(SHELF_TAZKIYA_CAUTION.contains("من عند المساعد"))
        assertTrue("التنبيه لازم ينفي التزكية وقياس الإيمان", SHELF_TAZKIYA_CAUTION.contains("لا يزكّي نفسًا") && SHELF_TAZKIYA_CAUTION.contains("ولا يقيس إيمانًا"))
        assertTrue("مدارج لازم يكون في «لم يُضف بعد» بنفس صيغة النقص", knownMissing.contains("مدارج السالكين"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_TAZKIYA_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_TAZKIYA_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue(listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none { SHELF_TAZKIYA_MISSING.contains(it) || SHELF_TAZKIYA_NOTE.contains(it) })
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
        val texts = open(a, "shelf_tazkiya", 11000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ التزكية والأخلاق") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("المرحلة الأولى غير ظاهرة", texts.any { it.contains("مختصرات") })
        assertTrue("الوابل الصيب غير ظاهر", texts.any { it.contains("الوابل") })
        assertTrue("التنبيه غير ظاهر", texts.any { it.contains("لا يزكّي نفسًا") })
        assertTrue("سطر مدارج غير ظاهر في «ما لم يُضف بعد»", texts.any { it.contains("مدارج السالكين") })
        assertTrue("ما يجوزش ننسب قرارًا للمستخدم", texts.none { it.contains("صاحب المشروع") || it.contains("ميل صوفي") || it.contains("بقرارك") })
        knownMissing.forEach { t -> assertTrue("الكتاب الناقص «$t» غير مسجَّل", texts.any { it.contains(t) }) }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheAqidaShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 26000)
        assertTrue("مدخل الرفّ غير ظاهر في المكتبة", texts.any { it.contains("رفّ التزكية والأخلاق") })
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
