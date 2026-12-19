package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.daftari.app.review.Corrections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** بند ٧٣ من ملحق ١٢: سجل التصحيحات — الرفض والحالة الفارغة والعرض. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class CorrectionsTest {

    @Test
    fun rejectsEntriesThatExposeTheReporter() {
        val json = """{"corrections":[
            {"id":"c1","material":"مادة أ","date":"2026-12-01","change":"تصحيح","reviewer":"مراجع أ","reporter":"فلان"},
            {"id":"c2","material":"مادة ب","date":"2026-12-02","change":"تصحيح","reviewer":"مراجع ب"}
        ]}"""
        val (ok, rejects) = Corrections.parse(json)
        assertEquals(1, ok.size)
        assertEquals("مادة ب", ok[0].material)
        assertEquals(1, rejects.size)
        assertTrue(rejects[0].contains("c1"))
    }

    @Test
    fun rejectsIncompleteEntries() {
        val json = """{"corrections":[{"id":"c3","material":"مادة","date":"","change":"","reviewer":""}]}"""
        val (ok, rejects) = Corrections.parse(json)
        assertTrue(ok.isEmpty())
        assertEquals(1, rejects.size)
    }

    @Test
    fun emptyRegistryAndScreenRender() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val text = ctx.assets.open("review/corrections.json").bufferedReader().use { it.readText() }
        val (ok, rejects) = Corrections.parse(text)
        assertTrue("السجل المشحون لازم يكون صالح", rejects.isEmpty())
        assertTrue(Corrections.isEmpty(ok))

        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.tools.CorrectionsScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val root = f.view ?: error("الشاشة ما بنتش")
        val texts = ArrayList<String>()
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) texts.add(v.text?.toString() ?: "")
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertTrue(texts.any { it.contains("سجل التصحيحات") })
        assertTrue("الحالة الفارغة لازم تظهر صريحة", texts.any { it.contains("مفيش تصحيحات مسجّلة بعد") })
        // قرار المستخدم (10 ديسمبر 2026): «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢» — الأرقام الغربية هي الافتراضي، فالحارس هنا بقى يمنع الهندية بدل ما يمنع اللاتينية.
        assertTrue("ما فيش أرقام هندية", texts.none { Regex("[\u0660-\u0669]").containsMatchIn(it) })
    }

    @Test
    fun reportButtonStoresLocallyWithoutAnyIdentifier() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        com.daftari.app.review.ErrorReports.clear(ctx)
        assertEquals(0, com.daftari.app.review.ErrorReports.list(ctx).size)
        // بلاغ فاضي مرفوض
        assertTrue(!com.daftari.app.review.ErrorReports.add(ctx, "", "", "2026-12-09"))
        assertTrue(com.daftari.app.review.ErrorReports.add(ctx, "حديث: صحيح البخاري", "رقم الحديث مكرر", "2026-12-09"))
        val all = com.daftari.app.review.ErrorReports.list(ctx)
        assertEquals(1, all.size)
        assertEquals("حديث: صحيح البخاري", all[0].material)
        // التخزين نفسه ما فيهوش أي حقل عن المبلّغ
        val raw = ctx.getSharedPreferences("error_reports", Context.MODE_PRIVATE).getString("list", "") ?: ""
        for (bad in com.daftari.app.review.Corrections.FORBIDDEN_KEYS) {
            assertTrue("التخزين فيه حقل ممنوع: $bad", !raw.contains("\"" + bad + "\""))
        }
        com.daftari.app.review.ErrorReports.clear(ctx)
        assertEquals(0, com.daftari.app.review.ErrorReports.list(ctx).size)
    }

    @Test
    fun reportCardIsVisibleOnTheScreen() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.tools.CorrectionsScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val texts = ArrayList<String>()
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) texts.add(v.text?.toString() ?: "")
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(f.view!!)
        assertTrue("زر الإبلاغ مش ظاهر", texts.any { it.contains("أبلغ عن خطأ") })
        assertTrue("ما فيش بيان إن البلاغ محلي", texts.any { it.contains("بيتحفظ على جهازك بس") })
        assertTrue(texts.any { it.contains("بلاغات محفوظة على جهازك") })
        assertTrue("في أرقام هندية في شاشة التصحيحات", texts.none { Regex("[\u0660-\u0669]").containsMatchIn(it) })
    }

    @Test
    fun clearButtonIsSecondaryAndAsksBeforeDeleting() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        com.daftari.app.review.ErrorReports.clear(ctx)
        com.daftari.app.review.ErrorReports.add(ctx, "مادة", "خطأ", "2026-12-09")
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.tools.CorrectionsScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var save: android.view.View? = null
        var clear: android.view.View? = null
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) {
                if (v.text?.toString() == "احفظ البلاغ على جهازك") save = v
                if (v.text?.toString() == "امسح بلاغاتي") clear = v
            }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(f.view!!)
        assertTrue("زر الحفظ مش ظاهر", save != null)
        assertTrue("زر المسح مش ظاهر", clear != null)
        // زر المسح ثانوي، وزر الحفظ أساسي
        assertEquals("secondary", clear!!.tag)
        assertTrue("زر الحفظ لازم يفضل أساسي", save!!.tag != "secondary")
        // الضغط على المسح ما يمسحش على طول: بيسأل الأول
        clear!!.performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals("البلاغات اتمسحت قبل التأكيد", 1, com.daftari.app.review.ErrorReports.list(ctx).size)
        val dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
        assertTrue("مفيش تأكيد قبل المسح", dialog != null)
        assertTrue("التأكيد لازم يكون ظاهر", dialog!!.isShowing)
        com.daftari.app.review.ErrorReports.clear(ctx)
    }
}
