package com.daftari.app

import com.daftari.app.library.SHELF_TAFSIR_MISSING
import com.daftari.app.library.SHELF_TAFSIR_NOTE
import com.daftari.app.library.SHELF_TAFSIR_READ_HINT
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * بند ٣٨٢ — رفّ التفسير الموسّع.
 * لا تفسير مكتوب من عندنا: المتاح هو ما في الحزمة فعلًا، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfTafsirTest {

    private val available = listOf("mu_list", "tafsir_list")
    private val knownMissing = listOf("تفسير السعدي", "جامع البيان", "الجامع لأحكام القرآن", "معالم التنزيل", "تفسير الجلالين")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue(SHELF_TAFSIR_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_TAFSIR_NOTE.contains("ولا فتوى"))
        assertTrue(SHELF_TAFSIR_NOTE.contains("تزكية كتاب"))
        assertTrue("لازم ينفي كتابة تفسير من عندنا", SHELF_TAFSIR_NOTE.contains("ولم نكتب تفسيرًا من عندنا"))
        assertTrue("طريقة القراءة لازم تكون معلَّمة إنها من عند المساعد", SHELF_TAFSIR_READ_HINT.contains("من عند المساعد"))
    }

    @Test fun missingEntriesUseTheAgreedWording() {
        assertTrue(SHELF_TAFSIR_MISSING.startsWith("لم يُضف بعد — يحتاج مراجع"))
        assertTrue(SHELF_TAFSIR_MISSING.contains("ولا نكتبه من عندنا"))
        assertTrue("مافيش عامية", listOf("مفيش", " مش ", "حاجة", "كده", "بتاع").none { SHELF_TAFSIR_MISSING.contains(it) || SHELF_TAFSIR_NOTE.contains(it) })
    }

    @Test fun availableTafsirsReallyExistInTheBundle() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        // التفسير الميسر: 2026-12-13 — مجلد `mu/` خرج من الحزمة (نسخة QUL بسلسلة حقوق غير مؤكدة)،
        // والنسخة المشحونة بقت `tafsir3/muyassar.json` (QuranEnc، متحقَّقة ٦٢٣٦/٦٢٣٦).
        assertTrue("ملف التفسير الميسر غير موجود", ctx.assets.open("tafsir3/muyassar.json").available() > 0)
        // تفسير ابن كثير: ملف لكل سورة
        for (n in listOf(1, 2, 114)) {
            val f = String.format(java.util.Locale.ROOT, "tafsir/ik_%03d.json", n)
            assertTrue("ملف تفسير ابن كثير غير موجود: $f", ctx.assets.open(f).available() > 0)
        }
    }

    @Test fun screenOpensWithTitleNoteAndMissingRows() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "shelf_tafsir", 8000)
        assertTrue("عنوان الشاشة غير ظاهر", texts.any { it.contains("رفّ التفسير الموسّع") })
        assertTrue("نص الرفّ غير ظاهر", texts.any { it.contains("من عند المساعد، وليس اختيارًا من المستخدم") })
        assertTrue("التفسير الميسر غير ظاهر", texts.any { it.contains("التفسير الميسر") })
        assertTrue("ابن كثير غير ظاهر", texts.any { it.contains("ابن كثير") })
        knownMissing.forEach { t ->
            assertTrue("التفسير الناقص «$t» غير مسجَّل في الرفّ", texts.any { it.contains(t) })
        }
        assertTrue("عبارة النقص غير ظاهرة", texts.any { it.contains("لم يُضف بعد — يحتاج مراجع") })
    }

    @Test fun hubLinksToTheTafsirShelf() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val texts = open(a, "hub", 24000)
        assertTrue("مدخل الرفّ مش ظاهر في المكتبة", texts.any { it.contains("رفّ التفسير الموسّع") })
    }

    /** يفتح الشاشة، ثم يمدّ القائمة على ارتفاع كبير فتُنشأ كل صفوفها، ثم يجمع النصوص المعروضة. */
    private fun open(a: MainActivity, mode: String, listHeight: Int = 6000): List<String> {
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
