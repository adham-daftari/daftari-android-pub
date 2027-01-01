package com.daftari.app

import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.blk2.B2
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.blk5.B5
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * ١ يناير ٢٠٢٧ — **حارس الخط: نص فيه تشكيل ⇒ Amiri.**
 *
 * السبب مقيس: Cairo بيرسم «زَرَان» كـ«ززان» على جهاز حقيقي (`FontDiagSmall.png`)،
 * وAmiri بيرسمها صح. القاعدة (قرار Main): أي نص فيه حركة يترسم بـAmiri، والباقي Cairo.
 *
 * الاختبار ده بيقفل الحارس من بره: بيسأل الـTextView نفسه عن الـtypeface اللي اتختار.
 * لو حد شال الحارس من الـhelper، الاختبار بيقع.
 */
@RunWith(RobolectricTestRunner::class)
class TashkeelFontGuardTest {

    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private val vocalized = "زَرَان"
    private val plain = "الزكاة"

    @Test
    fun detectorSeesHarakat() {
        assertTrue(Tashkeel.has(vocalized))
        assertTrue(Tashkeel.has("يُؤْمِنُونَ"))
        assertTrue(Tashkeel.has("الضَّالِّينَ"))
        assertFalse(Tashkeel.has(plain))
        assertFalse(Tashkeel.has(""))
        assertFalse(Tashkeel.has(null))
    }

    @Test
    fun b4TextPicksAmiriForVocalized() {
        val a = B4.text(ctx, vocalized, 13f, 0xFF000000.toInt())
        val b = B4.text(ctx, plain, 13f, 0xFF000000.toInt())
        assertNotEquals(
            "B4.text لازم يختار خط مختلف للنص المشكّل",
            a.typeface, b.typeface
        )
        // المشكّل لازم يبقى Amiri تحديدًا.
        val amiri = ctx.resources.getFont(R.font.amiri)
        assertTrue("B4.text: النص المشكّل لازم يترسم بـAmiri", a.typeface == amiri)
    }

    @Test
    fun b2PicksAmiriForVocalized() {
        val a = B2.t(ctx, vocalized, 13f, 0xFF000000.toInt())
        val b = B2.t(ctx, plain, 13f, 0xFF000000.toInt())
        assertNotEquals("B2.t لازم يختار خط مختلف للنص المشكّل", a.typeface, b.typeface)
        assertTrue("B2.t: النص المشكّل لازم يترسم بـAmiri",
            a.typeface == ctx.resources.getFont(R.font.amiri))
    }

    @Test
    fun b5PicksAmiriForVocalized() {
        val a = B5.tv(ctx, vocalized, 13f, 0xFF000000.toInt())
        assertTrue("B5.tv: النص المشكّل لازم يترسم بـAmiri",
            a.typeface == ctx.resources.getFont(R.font.amiri))
    }
}
