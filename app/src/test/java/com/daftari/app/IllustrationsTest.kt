package com.daftari.app

import com.daftari.app.ui.design.Illustrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** مكتبة الرسوم الهندسية (البند ٨ من ضياء): العدد، السجل، الميزانية، وخلوّها من ذوات الأرواح. */
class IllustrationsTest {

    @Test
    fun libraryHasAboutFortyDrawings() {
        assertTrue("العدد لازم يكون أربعين أو أكتر: ${Illustrations.ALL.size}", Illustrations.ALL.size >= 40)
    }

    @Test
    fun everyDrawingHasAUniqueIdAndTitle() {
        val ids = Illustrations.ALL.map { it.id }
        assertEquals("فيه معرّف مكرر", ids.size, ids.toSet().size)
        for (r in Illustrations.ALL) {
            assertTrue("معرّف فاضي", r.id.isNotBlank())
            assertTrue("عنوان فاضي للرسم ${r.id}", r.title.isNotBlank())
            assertTrue("مجموعة فاضية للرسم ${r.id}", r.group.isNotBlank())
        }
    }

    @Test
    fun everyRecordDeclaresSourceLicenceAndNoLivingBeings() {
        for (r in Illustrations.ALL) {
            assertTrue("مصدر ناقص للرسم ${r.id}", r.source.isNotBlank())
            assertTrue("ترخيص ناقص للرسم ${r.id}", r.license.isNotBlank())
            assertTrue("الرسم ${r.id} مش مقرّ إنه بلا ذوات أرواح", r.noLiving)
            assertTrue("الرسم ${r.id} مش صالح للعرض", Illustrations.usable(r))
        }
    }

    @Test
    fun recordWithoutSourceIsRefused() {
        val bad = Illustrations.Record("x", "بدون مصدر", "تجربة", "", "ترخيص", true)
        assertFalse("سجل بمصدر فاضي لازم يترفض", Illustrations.usable(bad))
        val bad2 = bad.copy(source = "مصدر", noLiving = false)
        assertFalse("سجل بلا إقرار ذوات الأرواح لازم يترفض", Illustrations.usable(bad2))
    }

    @Test
    fun everyDrawingFitsUnderThreeKilobytes() {
        for (r in Illustrations.ALL) {
            val b = Illustrations.bytes(r.id)
            assertTrue("الرسم ${r.id} حجمه $b بايت وفوق الميزانية", Illustrations.fitsBudget(r.id))
        }
    }

    @Test
    fun everyDrawingHasGeometry() {
        for (r in Illustrations.ALL) {
            assertTrue("الرسم ${r.id} بلا مسارات", Illustrations.segments(r.id).isNotEmpty())
        }
    }

    @Test
    fun shippedEqualsAllWhenAllRecordsAreValid() {
        assertEquals(Illustrations.ALL.size, Illustrations.shipped.size)
    }

    /** كل اسم لازم يقعد في سطر واحد في خانة من تلات خانات: حد أقصى ١٨ حرفًا. */
    @Test
    fun everyTitleFitsOneLine() {
        for (r in com.daftari.app.ui.design.Illustrations.shipped) {
            org.junit.Assert.assertTrue("اسم طويل مش هيمشي في سطر واحد: ${r.title} (${r.title.length})", r.title.length <= 18)
            org.junit.Assert.assertFalse("الاسم فيه سطر جديد: ${r.title}", r.title.contains("\n"))
        }
    }

    @Test
    fun unknownIdDrawsNothingAndDoesNotCrash() {
        assertTrue(Illustrations.segments("no-such-drawing").isEmpty())
        assertEquals("", Illustrations.pathData("no-such-drawing"))
    }
}
