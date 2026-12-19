package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Paths
import com.daftari.app.library.PathsScreen
import com.daftari.app.library.SourcesNote
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** كارت ruqya#42 بعد الدمج (paths-v15). دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class DataFixRenderTest {

    @Test
    fun ruqya42AfterMerge() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val d = ctx.resources.displayMetrics.density
        val path = Paths.load(ctx).first { it.name == "ruqya" }
        println("RUQYA_ENTRIES=" + path.entries.size)
        val entry = path.entries.first { it.id == 42 }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        col.addView(PathsScreen.cardFor(ctx, entry))
        col.addView(SourcesNote.view(ctx) { })
        col.measure(
            View.MeasureSpec.makeMeasureSpec((320 * d).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, col.measuredWidth, col.measuredHeight)
        val b = Bitmap.createBitmap(col.measuredWidth, col.measuredHeight, Bitmap.Config.ARGB_8888)
        col.draw(Canvas(b))
        File("/downloads/paths-ruqya42-320x100.png").outputStream().use {
            b.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        b.recycle()
        println("RUQYA42_CARD w=" + col.measuredWidth + " h=" + col.measuredHeight)
        assertTrue(File("/downloads/paths-ruqya42-320x100.png").length() > 5000)
    }

    /** `hadith_ref` بيظهر سطر تحت الإحالة، ومش بيضيف سطر فاضي لو مش موجود. */
    @Test
    fun hadithRefLineAppearsOnlyWhenPresent() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val entries = Paths.load(ctx).flatMap { it.entries }
        val withRef = entries.filter { it.citation?.ref?.isNotBlank() == true }
        val without = entries.filter { it.citation?.usable == true && it.citation?.ref?.isBlank() == true }
        println("HADITH_REF_COUNT=" + withRef.size)
        assertTrue("مفيش مدخل فيه hadith_ref", withRef.isNotEmpty())
        assertTrue("مفيش مدخل إحالته بلا hadith_ref", without.isNotEmpty())
        val tv = ArrayList<android.widget.TextView>()
        fun walk(v: View) { if (v is android.widget.TextView) tv.add(v)
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        val cardWith = PathsScreen.cardFor(ctx, withRef[0]); walk(cardWith)
        val txt = tv.joinToString("\n") { it.text?.toString() ?: "" }
        assertTrue("سطر hadith_ref مش ظاهر", txt.contains(withRef[0].citation!!.ref))
        val cardWithout = PathsScreen.cardFor(ctx, without[0])
        tv.clear(); walk(cardWithout)
        val txt2 = tv.joinToString("\n") { it.text?.toString() ?: "" }
        assertTrue("سطر فاضي اتضاف", !txt2.contains("\n\n"))
    }
}
