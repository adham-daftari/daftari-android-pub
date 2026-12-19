package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.tools.WeeklyScreen
import com.daftari.app.ui.design.Tokens
import com.daftari.app.ui.design.Ui
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** الدفعة الحادية عشرة: مقارنة الفترات، معالجة الأعطال، بوابة النشر، الظلال، لا صور ذوات أرواح. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch11Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun src(): File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }

    private fun act(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun show(f: Fragment): MainActivity {
        val a = act()
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, f).commitNow()
        idle(); return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    private fun guard(): File? {
        var d: File? = File("").absoluteFile
        while (d != null) { val c = File(d, "tools/publish-guard.sh"); if (c.exists()) return c; d = d.parentFile }
        return null
    }

    // LIFE-07 — مقارنة الفترات: التقرير الأسبوعي بيقارن كل صف بالأسبوع الماضي
    @Test
    fun life07WeeklyComparesPeriods() {
        val a = show(WeeklyScreen())
        // الشاشة بتبني الصفوف داخل coroutine بيقرأ من قاعدة البيانات — فبننتظر لحد ما تظهر
        var cmp = emptyList<String>()
        for (i in 0 until 60) {
            idle(); Thread.sleep(50)
            cmp = texts(a.window.decorView.findViewById(android.R.id.content)).filter { it.contains("عن الأسبوع الماضي") }
            if (cmp.isNotEmpty()) break
        }
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("مفيش صفوف مقارنة: ${t.take(8)}", cmp.isNotEmpty())
        assertTrue("المقارنة مفيهاش إشارة فرق (▲/▼/=): ${cmp.take(2)}",
            cmp.any { it.contains("▲") || it.contains("▼") || it.contains("=") })
    }

    // LIFE-13 — معالجة الأعطال: أي خطأ بيتسجل في ملف ولا بيوقّع التطبيق
    @Test
    fun life13CrashGuardLogsAndSurvives() {
        val a = act()
        val f = File(a.filesDir, "crash.log")
        val before = if (f.exists()) f.length() else 0L
        com.daftari.app.CrashGuard.log(RuntimeException("اختبار مقصود: تتبّع العطل"))
        idle()
        assertTrue("ملف الأعطال مش اتكتب", f.exists())
        assertTrue("الملف مش اتكبّر", f.length() > before)
        assertTrue("التتبّع مش مسجّل", f.readText().contains("اختبار مقصود"))
        // التطبيق لسه شغال بعد الخطأ
        assertTrue("النشاط مش موجود بعد الخطأ", !a.isFinishing)
    }

    // MONEY-12 — بوابة النشر بترفض ملفًا غير موجود (مش بتعلن نجاح)
    @Test
    fun money12GuardRefusesBadInput() {
        val g = guard()
        assertTrue("بوابة النشر مش موجودة", g != null)
        val p = ProcessBuilder("bash", g!!.absolutePath, "/tmp/لا-يوجد-هذا-الملف.zip", "/tmp/guard-out.txt")
            .directory(g.parentFile).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        val code = p.waitFor()
        assertTrue("البوابة رجّعت نجاح على ملف مش موجود. المخرجات: ${out.take(200)}", code != 0)
        assertTrue("البوابة مش بتطبع GUARD OK في مسار النجاح", g.readText().contains("GUARD OK"))
    }

    // SYS-09 — الظلال والإضاءة: خمس درجات ارتفاع متزايدة والكارت بيستخدم خلفية حقيقية
    @Test
    fun sys09ElevationScale() {
        val e = Tokens.elevationDp
        assertEquals(5, e.size)
        assertTrue("درجات الارتفاع مش متزايدة: ${e.toList()}", e.toList() == e.toList().sorted())
        assertEquals("أعلى درجة ارتفاع ضعيفة", 10, e.last())
        val a = act()
        val card = Ui.card(a)
        assertTrue("الكارت مفيهوش خلفية", card.background != null)
    }

    // SYS-10 — مفيش صور ذوات أرواح: صفر ملفات صور نقطية في الأصول
    @Test
    fun sys10NoRasterImagesInAssets() {
        val assets = File(src(), "assets")
        assertTrue("مجلد الأصول مش موجود", assets.exists())
        val raster = assets.walkTopDown().filter { it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp") }.toList()
        assertTrue("فيه صور نقطية في الأصول: ${raster.map { it.name }.take(5)}", raster.isEmpty())
    }
}
