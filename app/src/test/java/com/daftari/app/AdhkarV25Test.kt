package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.AdhkarBabScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * حزمة الأذكار v25 (نسخة الشحن) — الحاجات اللي المحتوى قال إنها **لازمة** وإلا الكارت يطلع فاضي:
 * 1. `context` + `display_note_ar` لمداخل `narration` (hisn-238 · 242 · 266).
 * 2. `chapter_instruction` يترندر تحت العنوان (v25 بيحطه على المدخل مش على الباب).
 * 3. `variants` بشكل v25 (`{text, role}` / `{text, num}`) من غير ما نخترع مصدر.
 *
 * الرندرات هنا **من الكود (Robolectric) مش من جهاز**، وبتثبت التخطيط والمسافات والألوان بس؛
 * تشكيل النص العربي مش مثبت برندر Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AdhkarV25Test {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun groupOf(entryId: String) =
        Adhkar2.groups(ctx).first { g -> g.entries.any { it.id == entryId } }

    private fun shot(v: View, p: String) {
        v.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1080, 2280)
        val b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(p).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
    }

    private fun render(name: String, p: String) {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, AdhkarBabScreen.make(name)).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        shot(a.window.decorView, p)
        c.pause().stop().destroy()
    }

    /** المداخل التلاتة اللي متنها فاضي بقصد: لازم يظهر مكانها الحكاية + سطر يوضّح إنها حكاية. */
    @Test fun narrationEntriesRenderStoryNotBlankCard() {
        for (id in listOf("hisn-238", "hisn-242", "hisn-266")) {
            val e = groupOf(id).entries.first { it.id == id }
            assertEquals("$id متنها مش فاضي (قرار المحتوى)", "", e.text)
            assertTrue("$id الحكاية موجودة", e.context.isNotBlank())
            assertEquals("$id اللي بيتعرض هو الحكاية", e.context, e.displayText)
            assertTrue("$id سطر التوضيح موجود", e.displayNote.isNotBlank())
            assertTrue("$id مش كارت فاضي", e.displayText.length > 40)
        }
    }

    /** تعليمة الباب: v25 بيحطها على المدخل، ولازم توصل لعنوان الباب. */
    @Test fun chapterInstructionReachesTitle() {
        for ((id, expected) in listOf("hisn-020" to "يَبْدَأُ بِرِجْلِهِ اليُمْنَى", "hisn-021" to "يَبْدَأُ بِرِجْلِهِ اليُسْرَى")) {
            val g = groupOf(id)
            assertEquals("تعليمة $id", expected, g.instruction)
        }
    }

    /** الصيغ بشكل v25: نص موجود، ومفيش توكنات، واللي بيظهر مصدره موجود فعلًا في الحزمة. */
    @Test fun variantsCarryTextWithoutInventedSource() {
        val e = groupOf("dhikr-012").entries.first { it.id == "dhikr-012" }
        assertTrue("dhikr-012 فيه صيغ", e.variants.isNotEmpty())
        assertTrue("كل صيغة ليها نص", e.variants.all { it.text.isNotBlank() })
        assertTrue("مفيش توكن في صيغة", e.variants.none { it.text.contains("{{") })
        val role = groupOf("hisn-188").entries.first { it.id == "hisn-188" }.variants
        assertTrue("صيغة hisn-188 ليها نص", role.all { it.text.isNotBlank() })
        // {text, role} في v25: الموضع («العاطس») هو اللي بيتعرض، مش مصدر مخترع.
        assertTrue("hisn-188 فيها موضع", role.any { it.source.isNotBlank() })
    }

    /**
     * مقاطع v28: `instruction` («وإن قال») ما يتعرضش كأنه ذكر أو ثواب، و`quran` جزء من
     * المتن اللي بيتقال مش خانة ثواب. والعدّ (`count_note`) بيتعرض لما يوصل، وفاضي = مفيش سطر.
     */
    @Test fun segmentKindsAndCounts() {
        val all = Adhkar2.groups(ctx).flatMap { it.entries }
        val withInstruction = all.filter { e -> e.otherParts.any { it.first == "instruction" } }
        assertTrue("فيه مقاطع instruction في v28", withInstruction.isNotEmpty())
        assertTrue("instruction مش في المتن اللي بيتقال",
            withInstruction.none { e -> e.duaText.contains("وإن قال") })
        // quran جزء من المتن اللي بيتقال، ومش بلوك معلَّم («الثواب»/«ملاحظة»).
        val quranEntries = all.filter { e -> e.segments.any { it.kind == "quran" } }
        assertTrue("فيه مقاطع quran في v28", quranEntries.isNotEmpty())
        assertEquals("quran مش في بلوك الثواب", 0, all.count { e -> e.otherParts.any { it.first == "quran" } })
        assertTrue("quran داخل المتن اللي بيتقال", quranEntries.any { e -> e.duaText.isNotBlank() })
        // العدّ: ١٦ مدخل في v28، ومفيش سطر فاضي لبقيتهم (الحقل بيرجع "" وبس).
        val counted = all.filter { it.countNote.isNotBlank() }
        assertEquals("مداخل فيها عدّ", 16, counted.size)
        assertTrue("العدّ نص مفهوم", counted.any { it.countNote.contains("مائة مرة") })
        assertEquals("مداخل عدّها فاضي", 303 - 16, all.count { it.countNote.isBlank() })
    }

    /** رندر: باب حكاية (hisn-238) + باب تعليمة (hisn-020) + باب صيغ (dhikr-012). */
    @Test fun renderV25Screens() {
        val shots = listOf(
            groupOf("hisn-238").name to "/downloads/adhkar-v25-narration-100.png",
            groupOf("hisn-020").name to "/downloads/adhkar-v25-instruction-100.png",
            groupOf("dhikr-012").name to "/downloads/adhkar-v25-variants-100.png",
            // v33: العدّ والوقت على الكارت (hisn-094 «ثلاث مرات» + «إِذَا أَصْبَحَ»)
            groupOf("hisn-094").name to "/downloads/adhkar-v33-count-time-100.png"
        )
        for ((name, path) in shots) {
            render(name, path)
            assertTrue(path, File(path).length() > 5000)
        }
    }
}
