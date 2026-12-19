package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.tools.LicencesScreen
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
 * شاشة «عن التطبيق» ← «الأصوات والتراخيص»: بطاقة صور المساجد لازم تظهر بنسبة كل صورة.
 * الاختبار الأول بيتأكد من النصوص، والتاني بيحفظ صورة الشاشة في /tmp/shots للفحص بالعين.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class MosqueCreditsScreenTest {

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun open(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, LicencesScreen()).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        return a
    }

    @Test
    fun creditCardShowsAuthorLicenceAndSource() {
        val all = texts(open().window.decorView).joinToString("\n")
        assertTrue("عنوان البطاقة مش ظاهر", all.contains("صور المساجد"))
        assertTrue("اسم المؤلف مش ظاهر", all.contains("محمد أشر"))
        assertTrue("اسم الرخصة مش ظاهر", all.contains("CC BY-SA 4.0"))
        assertTrue("رابط المصدر مش ظاهر", all.contains("commons.wikimedia.org"))
        assertTrue("الحالة مش ظاهرة", all.contains("مفيش صورة مسجد مضمّنة"))
        assertTrue("مفتاح خام ظهر للمستخدم", !all.contains("licenceUrl") && !all.contains("shipped"))
    }

    @Test
    fun shot() {
        val a = open()
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        // ننزل لآخر الشاشة عشان بطاقة الصور تحت
        fun firstScroll(v: View): android.widget.ScrollView? {
            if (v is android.widget.ScrollView) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) firstScroll(v.getChildAt(i))?.let { return it }
            return null
        }
        firstScroll(root)?.let { sv ->
            sv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            sv.layout(0, 0, w, h)
            sv.scrollTo(0, (sv.getChildAt(0)?.height ?: 0))
            repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
            sv.draw(Canvas(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)))
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/about-credits.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/about-credits.png").length() > 5000)
    }
}
