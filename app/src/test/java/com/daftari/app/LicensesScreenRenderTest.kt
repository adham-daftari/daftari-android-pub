package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.ui.misc.LicensesScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * رندر شاشة المصادر من `LicensesScreen.content()` نفسها اللي الشاشة بتبني بيها.
 * المطلوب: صفحة احترام مش إخلاء مسؤولية — يعني صفر سطر بصيغة التزام على القارئ.
 * دي رندر من الكود (Robolectric) مش من جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class LicensesScreenRenderTest {


    /** الرخص بقت مطوية — الرندر بيفتحها كلها الأول، وده نفسه إثبات إن الفتح شغال. */
    private fun expandAllLicenceRows(root: View) {
        fun walk(v: View) {
            if (v is TextView && v.isClickable && (v.text?.toString() ?: "").contains("اقرأ نص الرخصة")) v.performClick()
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
    }

    private val obligations = listOf("عند إعادة الاستخدام", "احفظ إشعار", "بيّن أن", "اذكر مشروع")

    @Test
    fun sourcesScreenShowsNoReuseObligations() {
        val ctx = RuntimeEnvironment.getApplication()
        val screen = LicensesScreen.content(ctx)
        val d = ctx.resources.displayMetrics.density
        // العمود اللي جوه الـScrollView — نقيسه هو، عشان الصفحة كلها تترسم بطولها.
        val root = (screen as android.view.ViewGroup).getChildAt(0)
        expandAllLicenceRows(root)
        root.measure(
            View.MeasureSpec.makeMeasureSpec((320 * d).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)

        val texts = ArrayList<String>()
        fun walk(v: View) {
            if (v is TextView) texts.add(v.text?.toString() ?: "")
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        val joined = texts.joinToString("\n")
        for (o in obligations) {
            assertTrue("سطر التزام على القارئ ظاهر على الشاشة: «$o»", !joined.contains(o))
        }
        // الالتزام نفسه لسه موجود، بس في `notice` اللي بيتنفَّذ علينا إحنا.
        assertTrue("مفيش إشعارات رخص خالص", joined.contains("MIT") || joined.contains("CC"))

        val full = Bitmap.createBitmap(root.measuredWidth, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(full))
        println("LICENSES_RENDER w=" + root.measuredWidth + " h=" + root.measuredHeight)
        var mitTop = -1
        var mitBottom = -1
        fun locate(v: View, y: Int) {
            var yy = y
            if (v is TextView && (v.text?.toString() ?: "").contains("Permission is hereby granted")) {
                mitTop = yy; mitBottom = yy + v.height
                println("MIT_BLOCK y=" + mitTop + " h=" + v.height)
            }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) {
                val c = v.getChildAt(i); locate(c, yy + c.top)
            }
        }
        locate(root, 0)
        val slices = listOf(
            Triple("top", 0, 2400),
            Triple("mit", (mitTop - 80).coerceAtLeast(0), (mitTop - 80).coerceAtLeast(0) + 2400),
            Triple("end", (root.measuredHeight - 2400).coerceAtLeast(0), root.measuredHeight))
        for ((name, a, b2) in slices) {
            val top = a.coerceAtLeast(0)
            if (top >= root.measuredHeight) continue
            val h = (b2.coerceAtMost(root.measuredHeight) - top).coerceAtLeast(1)
            val s = Bitmap.createBitmap(full, 0, top, root.measuredWidth, h)
            File("/downloads/licenses-" + name + "-320.png").outputStream().use {
                s.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            s.recycle()
        }
        full.recycle()
        assertTrue(File("/downloads/licenses-mit-320.png").length() > 5000)
    }

    @Test
    fun latinLicenceBlockReadsLeftToRight() {
        val ctx = RuntimeEnvironment.getApplication()
        val screen = LicensesScreen.content(ctx)
        val d = ctx.resources.displayMetrics.density
        val root = (screen as android.view.ViewGroup).getChildAt(0)
        expandAllLicenceRows(root)
        root.measure(
            View.MeasureSpec.makeMeasureSpec((320 * d).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val all = ArrayList<TextView>()
        fun walk(v: View) {
            if (v is TextView) all.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        val latin = all.firstOrNull { (it.text?.toString() ?: "").contains("Permission is hereby granted") }
        assertTrue("بلوك MIT مش موجود", latin != null)
        assertTrue("بلوك إنجليزي مش LTR", latin!!.layoutDirection == View.LAYOUT_DIRECTION_LTR)
        assertTrue("بلوك إنجليزي مش محاذي شمال",
            (latin.gravity and Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT)
        val arabic = all.firstOrNull { (it.text?.toString() ?: "").contains("المصادر والتراخيص") }
        assertTrue("العنوان العربي مش موجود", arabic != null)
        // END = 0x00800005، فالقناع بيتقصّ لأقل من ٣ بت — نقارن الجاذبية كاملة.
        assertTrue("عنوان عربي بقى شمال: gravity=" + arabic!!.gravity,
            (arabic.gravity and Gravity.HORIZONTAL_GRAVITY_MASK) != Gravity.LEFT)
        // اتجاه الجذر ما بيتحلّش غير لما يتعلّق بنافذة، فالمقارنة على الجاذبية بس.
    }
}
