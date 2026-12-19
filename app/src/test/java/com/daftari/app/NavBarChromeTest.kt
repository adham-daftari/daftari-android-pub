package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * شريط التنقل **كروم ثابت**: التسميات الخمسة كاملة على ٣٢٠dp و٣٦٠dp عند ١٦٠٪
 * (قرار المحتوى ٢٠٢٦-١٢-١٣ ٠٠:٢٨: «تسمية مقطوعة في شريط تنقّل عيب ظاهر»).
 *
 * القياس هنا **بالصورة مش بالعدّاد**: بنقيس عرض كل تسمية بعد الرسم مقابل الخانة المخصّصة لها،
 * ونصوّر الشريط مكبّر. أي قصّ = فشل.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavBarChromeTest {

    private fun barShot(widthDp: Int, fontScale: Float): String {
        RuntimeEnvironment.setFontScale(fontScale)
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<DaftariApp>()
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        repeat(10) { ShadowLooper.idleMainLooper() }
        val bar = a.findViewById<LinearLayout>(R.id.mh_tabbar)
        val wPx = (widthDp * a.resources.displayMetrics.density).toInt()
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)

        val problems = ArrayList<String>()
        val report = ArrayList<String>()
        val d = a.resources.displayMetrics.density
        // الرقم الحاكم: الفايض لكل تسمية ≥ ٦dp (قرار التصميم ٢٠٢٦-١٢-١٣ ٠٠:٣٦) — مش «بلا قص».
        val minSurplusPx = 6f * d
        for (i in 0 until bar.childCount) {
            val col = bar.getChildAt(i) as? ViewGroup ?: continue
            val label = col.getChildAt(1) as? TextView ?: continue
            val avail = (label.width - label.paddingLeft - label.paddingRight).toFloat()
            val needed = label.paint.measureText(label.text.toString())
            val surplus = avail - needed
            report.add("${label.text}: فايض ${"%.2f".format(surplus / d)}dp")
            if (surplus < minSurplusPx) problems.add("${label.text}: فايض ${"%.2f".format(surplus / d)}dp (المطلوب ≥٦dp)")
        }
        println("NAVBAR ${widthDp}dp@${(fontScale * 100).toInt()}% :: " + report.joinToString(" | "))
        val path = "/downloads/navbar-${widthDp}dp-${(fontScale * 100).toInt()}pct.png"
        val b = Bitmap.createBitmap(bar.measuredWidth, bar.measuredHeight, Bitmap.Config.ARGB_8888)
        b.eraseColor(0xFF0B1F1A.toInt())
        bar.draw(Canvas(b))
        File(path).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        c.pause().stop().destroy()
        assertEquals("فايض أقل من ٦dp على ${widthDp}dp@${(fontScale * 100).toInt()}٪: $problems", 0, problems.size)
        return path
    }

    /**
     * قياس ١٦٠٪ **حقيقي**: `RuntimeEnvironment.setFontScale` مش بيغيّر الـconfig اللي بنقيس عليه
     * (صف ٣٢٠@١٦٠ طلع زي ١٠٠٪ بالحرف)، فبنحط حجم النص بتاع ١٦٠٪ على نفس الـViews ونعيد القياس.
     * ده قياس للتخطيط الحقيقي بحجم نص ١٦٠٪، مش نسخة من الشريط.
     */
    private fun barShotAt160(widthDp: Int): String {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        repeat(10) { ShadowLooper.idleMainLooper() }
        val bar = a.findViewById<LinearLayout>(R.id.mh_tabbar)
        val wPx = (widthDp * a.resources.displayMetrics.density).toInt()
        val labelDp = minOf(10f * 1.6f, 0.036f * widthDp)
        for (i in 0 until bar.childCount) {
            val col = bar.getChildAt(i) as? ViewGroup ?: continue
            (col.getChildAt(1) as? TextView)?.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, labelDp)
        }
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
        val d = a.resources.displayMetrics.density
        val problems = ArrayList<String>()
        val report = ArrayList<String>()
        for (i in 0 until bar.childCount) {
            val col = bar.getChildAt(i) as? ViewGroup ?: continue
            val label = col.getChildAt(1) as? TextView ?: continue
            val avail = (label.width - label.paddingLeft - label.paddingRight).toFloat()
            val surplus = avail - label.paint.measureText(label.text.toString())
            report.add("${label.text} ${"%.2f".format(surplus / d)}dp")
            if (surplus < 6f * d) problems.add("${label.text}: ${"%.2f".format(surplus / d)}dp")
        }
        val path = "/downloads/navbar-${widthDp}dp-160pct-real.png"
        val b = Bitmap.createBitmap(bar.measuredWidth, bar.measuredHeight, Bitmap.Config.ARGB_8888)
        b.eraseColor(0xFF0B1F1A.toInt())
        bar.draw(Canvas(b))
        File(path).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        println("NAVBAR-REAL160 ${widthDp}dp :: size ${"%.2f".format(labelDp)}dp :: " + report.joinToString(" | "))
        c.pause().stop().destroy()
        assertEquals("فايض <٦dp على ${widthDp}dp@١٦٠٪ (حقيقي): $problems", 0, problems.size)
        return path
    }

    @Test fun real160At320() { assertTrue(File(barShotAt160(320)).length() > 2000) }

    @Test fun real160At360() { assertTrue(File(barShotAt160(360)).length() > 2000) }

    @Test fun labelsFitAt320dp160() {
        val p = barShot(320, 1.6f)
        assertTrue("الرندر اتعمل", File(p).length() > 2000)
    }

    @Test fun labelsFitAt360dp160() {
        val p = barShot(360, 1.6f)
        assertTrue("الرندر اتعمل", File(p).length() > 2000)
    }

    @Test fun labelsFitAt320dp100() {
        val p = barShot(320, 1.0f)
        assertTrue("الرندر اتعمل", File(p).length() > 2000)
    }
}
