package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.ui.misc.LicensesScreen
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** شاشة الرخصة مفتوحة عند سطر الحقوق — رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class LicenceExpandedShotTest {

    @Test fun licenceOpen100() = shot("100", 1f)

    @Test fun licenceOpen160() = shot("160", 1.6f)

    private fun shot(tag: String, fontScale: Float) {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        if (fontScale != 1f) {
            val cfg = android.content.res.Configuration(a.resources.configuration)
            cfg.fontScale = fontScale
            a.resources.updateConfiguration(cfg, a.resources.displayMetrics)
        }
        a.supportFragmentManager.beginTransaction().replace(R.id.container, LicensesScreen()).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = (320 * a.resources.displayMetrics.density).toInt()
        val h = (760 * a.resources.displayMetrics.density).toInt()
        fun layout() {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
        }
        layout()
        val texts = mutableListOf<TextView>()
        fun collect(v: View) { if (v is TextView) texts.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i)) }
        collect(root)
        // سطر حقوق أميري تحديدًا (مش MIT بتاع الأذان) — هو اللي جنبه «نسخة معدَّلة من»
        texts.filter { it.text?.contains("Copyright") == true || it.text?.contains("Amiri") == true }
            .forEach { println("DIAG " + it.text.toString().take(90)) }
        val copy = texts.firstOrNull { it.text?.contains("Amiri Project Authors") == true }
            ?: texts.firstOrNull { it.text?.contains("Copyright") == true }
        assertNotNull("مفيش سطر حقوق في الشجرة", copy)
        // نطلع في الأسلاف لحد ما نلاقي الصف اللي فيه «اقرأ نص الرخصة» (الخطوط مش دايماً بنفس العمق)
        var column: ViewGroup = copy!!.parent as ViewGroup
        var opener: TextView? = null
        var guard = 0
        while (opener == null && guard < 5) {
            val all = mutableListOf<TextView>()
            fun grab(v: View) { if (v is TextView) all.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) grab(v.getChildAt(i)) }
            grab(column)
            opener = all.firstOrNull { it.text?.toString()?.contains("اقرأ نص الرخصة") == true }
            if (opener == null) { column = column.parent as? ViewGroup ?: break; guard++ }
        }
        assertNotNull("مفيش «اقرأ نص الرخصة» جوه عنصر سطر الحقوق", opener)
        opener!!.performClick()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        layout()
        var sv: ScrollView? = null
        fun find(v: View) { if (v is ScrollView) sv = v; if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i)) }
        find(root)
        val s = sv!!
        val content = s.getChildAt(0)
        var y = 0
        var cur: View? = column
        while (cur != null && cur !== content) { y += cur.top; cur = cur.parent as? View }
        s.scrollTo(0, (y - (20 * a.resources.displayMetrics.density).toInt()).coerceAtLeast(0))
        repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
        layout()
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        val out = File("/downloads/licence-open-320x" + tag + ".png")
        out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        println("SHOT " + out.name + " " + out.length())
        ctl.pause().stop().destroy()
    }
}
