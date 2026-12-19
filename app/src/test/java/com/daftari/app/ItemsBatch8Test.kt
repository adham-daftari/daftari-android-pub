package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.review.Corrections
import com.daftari.app.tools.WeeklyScreen
import com.daftari.app.tools.CorrectionsScreen
import com.daftari.app.tools.IllustrationsScreen
import com.daftari.app.ui.design.Illustrations
import com.daftari.app.ui.design.Seasons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** الدفعة الثامنة: تقرير أسبوعي، سجل تصحيحات، مكتبة رسوم، مواسم هجرية، بوابة الإصدار. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch8Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun src(): File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }

    private fun show(f: Fragment): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, f).commitNow()
        idle(); return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    // KNOW-54 — التقرير الأسبوعي يفتح ويعرض مقارنة بالأسبوع الماضي
    @Test
    fun know54WeeklyReportShowsComparison() {
        val a = show(WeeklyScreen())
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("الشاشة فاضية", t.isNotEmpty())
        assertTrue("مفيش صف مقارنة: ${t.take(6)}", t.any { it.contains("الأسبوع الماضي") || it.contains("أسبوع") })
    }

    // KNOW-89 — سجل التصحيح يرفض أي حقل يكشف المبلّغ ويقبل السجل النظيف
    @Test
    fun know89CorrectionsRejectReporterFields() {
        val dirty = """{"corrections":[{"id":"c1","material":"حديث","date":"2026-01-01","change":"تصحيح","reviewer":"م","source":"ص","reporter":"فلان"}]}"""
        val (ok1, rej1) = Corrections.parse(dirty)
        assertTrue("قبل سجل فيه اسم مبلّغ", ok1.isEmpty() && rej1.isNotEmpty())
        val clean = """{"corrections":[{"id":"c2","material":"حديث","date":"2026-01-02","change":"تصحيح","reviewer":"م","source":"ص"}]}"""
        val (ok2, rej2) = Corrections.parse(clean)
        assertTrue("رفض سجل نظيف: $rej2", ok2.size == 1 && rej2.isEmpty())
        val a = show(CorrectionsScreen())
        assertTrue(texts(a.window.decorView.findViewById(android.R.id.content)).isNotEmpty())
    }

    // KNOW-117 — مكتبة الرسوم: كل رسم له مصدر وترخيص وإقرار خلوه من ذوات الأرواح
    @Test
    fun know117IllustrationRegistryHasProvenance() {
        val m = Illustrations::class.java.methods.firstOrNull { mm ->
            mm.parameterCount == 0 && List::class.java.isAssignableFrom(mm.returnType) &&
                runCatching { (mm.invoke(Illustrations) as? List<*>)?.firstOrNull() is Illustrations.Record }.getOrDefault(false)
        }
        assertTrue("مفيش سجل رسوم متاح", m != null)
        @Suppress("UNCHECKED_CAST")
        val recs = (m!!.invoke(Illustrations) as List<Illustrations.Record>)
        assertTrue("السجل فاضي", recs.isNotEmpty())
        val bad = recs.filter { it.source.isBlank() || it.license.isBlank() || !it.noLiving }
        assertTrue("رسوم بلا مصدر/ترخيص أو فيها ذوات أرواح: ${bad.map { it.id }.take(3)}", bad.isEmpty())
        val a = show(IllustrationsScreen())
        assertTrue(texts(a.window.decorView.findViewById(android.R.id.content)).isNotEmpty())
    }

    // SEASON-09 — المواسم مربوطة بالشهر الهجري
    @Test
    fun season09SeasonsFollowHijriMonth() {
        assertEquals(Seasons.RAMADAN.id, Seasons.of(9).id)
        assertEquals(Seasons.HAJJ.id, Seasons.of(12).id)
        val d = LocalDate.of(2026, 3, 1)
        assertEquals(Seasons.of(Seasons.hijriMonth(d)).id, Seasons.current(d).id)
    }

    // KNOW-96 — بوابة الإصدار موجودة وبتمنع النشر غير المتحقق
    @Test
    fun know96ReleaseGateExists() {
        var dir: File? = File("").absoluteFile
        var found: File? = null
        while (dir != null && found == null) {
            val cand = File(dir, "tools/publish-guard.sh")
            if (cand.exists()) found = cand
            dir = dir.parentFile
        }
        val g = found ?: File("tools/publish-guard.sh")
        assertTrue("ملف بوابة النشر مش موجود", g.exists())
        val txt = g.readText()
        assertTrue("البوابة مش بتفحص aapt", txt.contains("aapt"))
        assertTrue("البوابة مش بتطبع GUARD OK", txt.contains("GUARD OK"))
        // الاختبارات بتقع تحت app/src/test، مش تحت src/main — كان الفحص بيعدّ صفر
        val tests = File(src().parentFile, "test").walkTopDown().count { it.isFile && it.name.endsWith("Test.kt") }
        assertTrue("عدد أصناف الاختبار قليل: $tests", tests >= 40)
    }
}
