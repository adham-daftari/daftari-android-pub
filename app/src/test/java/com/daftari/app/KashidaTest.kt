package com.daftari.app

import com.daftari.app.ui.design.Kashida
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SYS-131: الكشيدة بين حرفين متصلين بس، وبلا قصّ تشكيل، وبلا كشيدتين ورا بعض. */
class KashidaTest {

    /** عرض وهمي: كل حرف ١٠، فالحساب مقيس ومقروء. */
    private val measure: (String) -> Float = { it.length * 10f }

    private fun isMark(c: Char) = c.code in 0x064B..0x065F

    private fun assertPlacementLegal(src: String, out: String) {
        for (i in out.indices) {
            if (out[i] != Kashida.TATWEEL) continue
            assertTrue("كشيدة في أول النص", i > 0)
            assertFalse("كشيدتان ورا بعض: $out", out[i - 1] == Kashida.TATWEEL)
            if (i + 1 < out.length) {
                assertTrue("كشيدة قبل مسافة أو ترقيم: $out", out[i + 1] != ' ')
                // الكشيدة تيجي بعد تشكيل الحرف الأول، مش قبله
                assertFalse("كشيدة اتقحمت بين حرف وتشكيله: $out", isMark(out[i + 1]))
            }
            // الحرف الأساسي اللي قبل الكشيدة (بعد تخطي تشكيله) لازم يكون متصلًا بما بعده
            var k = i - 1
            while (k >= 0 && isMark(out[k])) k--
            assertTrue("مفيش حرف قبل الكشيدة: $out", k >= 0)
            assertTrue("كشيدة بعد حرف مش متصل: ${out[k]} في $out",
                "اأإآدذرزوؤةءى".indexOf(out[k]) < 0)
        }
        val marks = { s: String -> s.filter { isMark(it) } }
        assertEquals("التشكيل اتغيّر أو اتحرك", marks(src), marks(out))
    }

    @Test
    fun textThatAlreadyFitsIsUntouched() {
        assertEquals("كتاب", Kashida.justify("كتاب", measure, 40f))
    }

    @Test
    fun noGapsMeansNoChange() {
        // كل الحروف غير متصلة بما بعدها، أو الحرف اللي بعده مسافة/ترقيم
        assertEquals("دار", Kashida.justify("دار", measure, 900f))
        assertEquals("دار 2", Kashida.justify("دار 2", measure, 900f))
        assertEquals("2", Kashida.justify("2", measure, 900f))
        // النقطة بعد آخر حرف: مفيش موضع بعدها، والمواضع اللي قبلها صالحة، فبنمنع بس الموضع اللي بعد «ب»
        assertTrue(Kashida.gaps("كتاب.").none { it == 4 })
    }

    @Test
    fun kashidaGoesBetweenJoiningLettersOnly() {
        val out = Kashida.justify("كتاب", measure, 70f)
        assertTrue("مفيش كشيدة أصلًا: $out", Kashida.hasKashida(out))
        assertPlacementLegal("كتاب", out)
        assertTrue("كشيدة بعد الألف (حرف مش متصل): $out", !out.contains("اـ"))
    }

    @Test
    fun combinedShaddaAndHarakatStayGlued() {
        // شدة + فتحة + تشكيل على الحروف: الكشيدة لازم تيجي بعد التشكيل كله
        val src = "مُحَمَّدٌ"
        val out = Kashida.justify(src, measure, 140f)
        assertPlacementLegal(src, out)
        assertTrue("مفيش كشيدة في نص فيه مواضع صالحة: $out", Kashida.hasKashida(out))
        assertFalse("كشيدة قبل الشدة: $out", out.contains(Kashida.TATWEEL + "\u0651"))
        assertFalse("الكشيدة قبل الفتحة: $out", out.contains(Kashida.TATWEEL + "\u064E"))
    }

    @Test
    fun widthGrowsAndNeverExceedsBudgetBadly() {
        val src = "بسم الله الرحمن الرحيم"
        val out = Kashida.justify(src, measure, 400f)
        assertPlacementLegal(src, out)
        assertTrue("العرض ما زادش", measure(out) > measure(src))
        assertTrue("تجاوز الهدف بكتير: ${measure(out)}", measure(out) <= 400f + 10f)
        assertTrue("طول زاد أكتر من المواضع×٢", out.length - src.length <= Kashida.gaps(src).size * 2)
    }

    @Test
    fun narrowTargetAddsNothingWhenOneKashidaOvershoots() {
        // الهدف قريب جدًا: ممكن كشيدة واحدة تعدّي الهدف — لازم نسيب النص زي ما هو أو نضيف الأقرب فقط
        val src = "كتاب"
        val out = Kashida.justify(src, measure, 51f)
        // مش بنعدّي الهدف بأكتر من كشيدة واحدة
        assertTrue("تجاوز الهدف بأكتر من كشيدة: ${measure(out)} > 51", measure(out) <= 51f + 10f)
        // ومفيش موضع بياخد أكتر من كشيدة (العيب اللي كان بيطلع كشيدتين ورا بعض)
        assertFalse("كشيدتان ورا بعض: $out", out.contains("\u0640\u0640"))
    }
}

/** SYS-131: الوصل نفسه — العنوان بيرسم بالكشيدة على عرضه المتاح. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [33])
class KashidaTitleViewTest {

    @org.junit.Test
    fun titleStretchesToAvailableWidth() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.daftari.app.ui.design.KashidaTitleView.measurerHook = { it.length * 10f }
        try {
            // جوّه حاوية زي الاستخدام الحقيقي: TextView من غير أب بيكسر checkForRelayout
            val box = android.widget.FrameLayout(ctx)
            val v = com.daftari.app.ui.design.KashidaTitleView(ctx)
            box.addView(v)
            v.setTitle("كتاب التوحيد")
            v.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(130, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
            )
            v.layout(0, 0, 130, v.measuredHeight.coerceAtLeast(40))
            val shown = v.text.toString()
            org.junit.Assert.assertTrue("العنوان ما اتمطّشش بالكشيدة: $shown", shown.contains(com.daftari.app.ui.design.Kashida.TATWEEL))
            // النص الأصلي محفوظ: قياس تاني بعرض ضيّق بيرجع للأصل بالحرف، مش بيكدّس كشيدة فوق القديمة
            v.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(60, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
            )
            v.layout(0, 0, 60, v.measuredHeight.coerceAtLeast(40))
            org.junit.Assert.assertEquals("كتاب التوحيد", v.text.toString())
            // وعنوان قصير جدًا على سطر واسع ما يتمطّطش
            v.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(100000, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
            )
            v.layout(0, 0, 100000, v.measuredHeight.coerceAtLeast(40))
            org.junit.Assert.assertEquals("عنوان قصير اتمطّط على سطر واسع", "كتاب التوحيد", v.text.toString())
        } finally {
            com.daftari.app.ui.design.KashidaTitleView.measurerHook = null
        }
    }
}
