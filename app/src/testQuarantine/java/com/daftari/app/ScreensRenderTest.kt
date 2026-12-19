package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.library.AdhkarSectionsScreen
import com.daftari.app.quran.MushafFragment
import com.daftari.app.tools.CoverageScreen
import com.daftari.app.tools.CorrectionsScreen
import com.daftari.app.tools.DeedsScreen
import com.daftari.app.tools.KanzScreen
import com.daftari.app.tools.KhatmaScreen
import com.daftari.app.tools.PrivacyScreen
import com.daftari.app.ui.misc.CrashLogScreen
import com.daftari.app.ui.misc.LicensesScreen
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.ui.misc.SettingsScreen
import com.daftari.app.ui.misc.TasbihSettingsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * رندر شاشات التطبيق الحقيقية من الكود (Robolectric) — **مش من جهاز**.
 *
 * لكل شاشة بنحسب «حبر»: نسبة البكسلات اللي مختلفة عن لون الخلفية الغالب، وعدد الألوان
 * المختلفة، وعدد النصوص غير الفاضية. الشاشة الفاضية/البيضا بتبان بالأرقام دي مش بالعين،
 * والصور بتتحفظ في `/downloads/robo-<الاسم>.png` عشان تتراجع.
 *
 * حد في الأداة: الخطوط (Cairo/Amiri) مش بتترندروا في Robolectric، فالنص العربي بيطلع
 * بمقاسات مختلفة عن الجهاز — الشكل النهائي مش متحقّق هنا.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ScreensRenderTest {

    private data class Shot(val name: String, val make: () -> Fragment)

    private fun nonBlankTexts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) {
            val t = v.text?.toString()?.trim().orEmpty()
            if (t.isNotEmpty()) out.add(t)
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) nonBlankTexts(v.getChildAt(i), out)
        return out
    }

    private fun render(name: String, f: Fragment): String {
        val w = 1080
        val h = 2340
        return try {
            val c = Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = c.get()
            a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
            shadowOf(android.os.Looper.getMainLooper()).idle()
            // التاب النشط في الشريط السفلي زي التطبيق الحقيقي، مش سايب على «الرئيسية».
            try { a.refreshTabHighlight() } catch (e: Throwable) {}
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val root = a.window.decorView
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, w, h)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            File("/downloads/robo-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

            // «حبر» = نسبة البكسلات اللي مختلفة عن لون الخلفية الغالب + عدد الألوان
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            val freq = HashMap<Int, Int>()
            for (p in px) freq[p] = (freq[p] ?: 0) + 1
            val bg = freq.maxByOrNull { it.value }?.value ?: 0
            val ink = 1.0 - bg.toDouble() / px.size
            val colours = freq.size
            val texts = nonBlankTexts(root)
            val verdict = if (ink > 0.005 && texts.size >= 2 && colours > 3) "RENDERED" else "BLANK/EMPTY"
            String.format(
                java.util.Locale.US,
                "%-16s %-12s ink=%.2f%% colours=%d texts=%d first=\"%s\"",
                name, verdict, ink * 100, colours, texts.size,
                texts.firstOrNull()?.take(40) ?: ""
            )
        } catch (e: Throwable) {
            "%-16s THREW        %s: %s".format(name, e.javaClass.simpleName, (e.message ?: "").take(80))
        }
    }

    /** يلاقي أول ScrollView/NestedScrollView في الشجرة — عشان نرندر آخر الشاشة. */
    private fun findScroll(v: View): View? {
        if (v is androidx.core.widget.NestedScrollView || v is android.widget.ScrollView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) {
            val f = findScroll(v.getChildAt(i))
            if (f != null) return f
        }
        return null
    }

    /**
     * رندر الشاشة وهي مسكرولة لآخرها. لازم للتحقق البصري: البلوكات اللي تحت الطية
     * مش متحققة قبل ما تترسم — «شفتها في شجرة الـviews» مش دليل بصري.
     */
    private fun renderScrolled(name: String, f: Fragment): String {
        val w = 1080
        val h = 2340
        return try {
            val c = Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = c.get()
            a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val root = a.window.decorView
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, w, h)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val sv = findScroll(root)
            if (sv != null) {
                val child = if (sv is ViewGroup && sv.childCount > 0) sv.getChildAt(0) else sv
                val max = (child.height - sv.height).coerceAtLeast(0)
                sv.scrollTo(0, max)
                shadowOf(android.os.Looper.getMainLooper()).idle()
                root.layout(0, 0, w, h)
                sv.scrollTo(0, max)
                shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            File("/downloads/robo-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            val freq = HashMap<Int, Int>()
            for (p in px) freq[p] = (freq[p] ?: 0) + 1
            val bg = freq.maxByOrNull { it.value }?.value ?: 0
            val ink = 1.0 - bg.toDouble() / px.size
            val texts = nonBlankTexts(root)
            String.format(
                java.util.Locale.US,
                "%-16s SCROLLED ink=%.2f%% colours=%d texts=%d scroll=%s",
                name, ink * 100, freq.size, texts.size, if (sv == null) "NO-SCROLLER" else "ok"
            )
        } catch (e: Throwable) {
            "%-16s THREW    %s: %s".format(name, e.javaClass.simpleName, (e.message ?: "").take(80))
        }
    }

    @Test fun renderAll() {
        val shots = listOf(
            Shot("settings") { SettingsScreen() },
            Shot("tasbih_settings") { TasbihSettingsScreen() },
            Shot("licenses") { LicensesScreen() },
            Shot("privacy") { PrivacyScreen() },
            Shot("corrections") { CorrectionsScreen() },
            Shot("coverage") { CoverageScreen() },
            Shot("crashlog") { CrashLogScreen() },
            Shot("sabha") { SabhaFragment() },
            Shot("khatma") { KhatmaScreen() },
            Shot("kanz") { KanzScreen() },
            Shot("deeds") { DeedsScreen() },
            Shot("adhkar") { Adhkar2Screen() },
            Shot("adhkar25") { AdhkarSectionsScreen() },
            Shot("tasmee") { com.daftari.app.tasmee.TasmeeScreen() },
            Shot("more") { com.daftari.app.ui.misc.MoreFragment() },
            Shot("surahs") { com.daftari.app.tools.SuraIndexScreen() },
            Shot("location") { com.daftari.app.prayer.LocationScreen() },
            Shot("mushaf") { MushafFragment() }
        )
        val lines = shots.map { render(it.name, it.make()) } + listOf(
            renderScrolled("location_bottom", com.daftari.app.prayer.LocationScreen()),
            renderScrolled("more_bottom", com.daftari.app.ui.misc.MoreFragment())
        )
        File("/downloads/robo-report.txt").writeText(
            "رندر Robolectric — مش من جهاز\n" +
                "viewport 1080x2340\n\n" + lines.joinToString("\n") + "\n"
        )
    }
}
