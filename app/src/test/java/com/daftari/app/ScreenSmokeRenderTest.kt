package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.quran.MushafFragment
import com.daftari.app.ui.misc.LicensesScreen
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
 * دخان رندر لثلاث شاشات: الأذكار · المصحف · التراخيص.
 *
 * **دي رندر من الكود (Robolectric) مش من جهاز.** بتثبت إن الشاشة بتتبني وتترسم من غير ما
 * ترمي استثناء، وبتطلّع صورة PNG في `/downloads/` عشان تتراجع بالعين.
 * مش بديل عن التركيب والفتح على جهاز: شكل الحروف العربية المتصل مش بيتحقق هنا.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ScreenSmokeRenderTest {

    private fun countViews(v: View): Int {
        var n = 1
        if (v is ViewGroup) for (i in 0 until v.childCount) n += countViews(v.getChildAt(i))
        return n
    }

    /** كل النصوص الظاهرة في الشجرة — عشان نتأكد إن سطر معيّن موجود فعلًا مش بس الشاشة رست. */
    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private var lastRoot: View? = null

    private fun render(name: String, f: Fragment): Int {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val root = a.window.decorView
        val w = 720
        val h = 1280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val n = countViews(root)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        val out = File("/downloads/robo-$name.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        lastRoot = root
        assertTrue("الشاشة $name ما رستش أي view", n > 10)
        assertTrue("ملف الصورة $name مش موجود", out.exists() && out.length() > 1000)
        return n
    }

    @Test fun adhkarScreenRenders() {
        assertTrue(render("adhkar", Adhkar2Screen()) > 10)
    }

    @Test fun mushafScreenRenders() {
        assertTrue(render("mushaf", MushafFragment()) > 10)
    }

    @Test fun licensesScreenRenders() {
        assertTrue(render("licenses", LicensesScreen()) > 10)
        // بند الخطوط: KFGQPC Hafs برخصته الخاصة (مش OFL)، وDaftari Naskh معروف كنسخة معدّلة.
        val all = texts(lastRoot!!)
        assertTrue("قسم الخطوط مش موجود", all.any { it.contains("الخطوط") })
        assertTrue("KFGQPC Hafs مش في القايمة", all.any { it.contains("KFGQPC Hafs") })
        assertTrue("رخصة KFGQPC مش معروضة كرخصة خاصة",
            all.any { it.contains("رخصة خاصة من مجمع الملك فهد") })
        assertTrue("Daftari Naskh مش معروف كنسخة معدّلة",
            all.any { it.contains("Daftari Naskh") && it.contains("نسخة معدّلة من Amiri") })
    }
}
