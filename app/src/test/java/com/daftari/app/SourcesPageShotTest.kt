package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** رندر صفحة المصادر من `LicensesScreen.content()` — دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class SourcesPageShotTest {

    @Test
    fun headerAndCollapsedLicences() {
        val ctx = RuntimeEnvironment.getApplication()
        val screen = com.daftari.app.ui.misc.LicensesScreen.content(ctx)
        val d = ctx.resources.displayMetrics.density
        val root = (screen as ViewGroup).getChildAt(0)
        val w = (320 * d).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)

        val tvs = ArrayList<TextView>()
        fun walk(v: View) { if (v is TextView) tvs.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(root)
        val title = tvs.first { (it.text?.toString() ?: "") == "المصادر والتراخيص" }
        var x = 0
        var cur: View? = title
        while (cur != null && cur !== root) { x += cur.left; cur = cur.parent as? View }
        println("TITLE_LEFT=" + x + " TITLE_W=" + title.width + " ROOT_W=" + root.width)
        // حد التسامح = هامش العمود (٢٠dp) + padding داخلي؛ الرندر هو الحكم على المحاذاة.
        assertTrue("العنوان مش يمين: left=" + x, x + title.width >= root.width - (28 * d).toInt())

        val count = tvs.first { (it.text?.toString() ?: "").contains("مصدرًا") }
        println("COUNT_TEXT=" + count.text)
        assertTrue("«نقصًا» لسه ظاهر", !(count.text?.toString() ?: "").contains("نقص"))

        val rows = tvs.filter { (it.text?.toString() ?: "").contains("اقرأ نص الرخصة") }
        println("LICENCE_ROWS=" + rows.size)
        assertTrue("مفيش سطور رخص مطوية", rows.isNotEmpty())
        assertTrue("سطر الرخصة مش بلون العنوان",
            rows[0].currentTextColor == ctx.resources.getColor(R.color.heading, null))

        val h = minOf(root.measuredHeight, (900 * d).toInt())
        val b = Bitmap.createBitmap(root.measuredWidth, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File("/downloads/licenses-top-320x100.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()

        rows[0].performClick()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        // النص الكامل = الشقيق التاني جوه نفس السطر، وبقى ظاهر بعد الضغط.
        val rowLayout = rows[0].parent as ViewGroup
        val full = rowLayout.getChildAt(1)
        assertTrue("النص الكامل مش ظاهر بعد الضغط", full.visibility == View.VISIBLE)
        assertTrue("النص المفتوح فاضي", (full as TextView).text.isNotBlank())
        println("EXPANDED_H=" + root.measuredHeight)
        assertTrue(File("/downloads/licenses-top-320x100.png").length() > 5000)
    }
}
