package com.daftari.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Paths
import com.daftari.app.library.PathsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
 * رندر شارة «ضعيف» على المداخل ٦٦ و٨٧ و١٠٦ و١٢١ — دي رندر من الكود (Robolectric) مش من جهاز.
 * كل صورة بتتحرك لصف المدخل المطلوب قبل التصوير، عشان الشارة تبان في الإطار.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class PathsBadgeRenderTest {

    private val weak = listOf(66, 87, 106, 121)
    /** مدخل «مختلف فيه» عشان سطر سبب الخلاف يبان. */
    private val mixed = listOf(83, 113)

    private fun findCard(v: View, label: String): View? {
        if (v is ViewGroup) for (i in 0 until v.childCount) {
            val c = v.getChildAt(i)
            if (c.contentDescription == label) return c
            findCard(c, label)?.let { return it }
        }
        return null
    }

    private fun findScroll(v: View): ScrollView? {
        if (v is ScrollView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }
        return null
    }

    @Test fun weakBadges() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        // النموذج: الأربعة ضعيف، وكل واحد عليه قول ثلاثة علماء بأسمائهم
        val doaa = Paths.load(ctx).first { it.name == "doaa" }
        for (id in weak) {
            val e = doaa.entries.first { it.id == id }
            assertNotNull("شارة المدخل $id", e.hakam)
            assertEquals("حالة المدخل $id", "weak", e.hakam!!.state)
            assertEquals("لفظ الشارة $id", "ضعيف", e.hakam!!.label)
            assertTrue("أقوال العلماء $id", e.hakam!!.lines.size >= 2)
        }

        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PathsScreen.make("doaa")).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        val sv = findScroll(root)
        assertNotNull("السكرولر", sv)
        for (id in weak) {
            val card = findCard(root, "المدخل " + com.daftari.app.library.AdhkarCounts.digits(id))
            assertNotNull("صف المدخل $id", card)
            val loc = IntArray(2); card!!.getLocationInWindow(loc)
            val svLoc = IntArray(2); sv!!.getLocationInWindow(svLoc)
            sv.scrollTo(0, (loc[1] - svLoc[1]).coerceAtLeast(0))
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            val f = File("/downloads/paths-weak-$id.png")
            f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
            assertTrue("ملف $id", f.length() > 5000)
        }
        c.pause().stop().destroy()
    }

    @Test fun mixedReason() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val doaa = Paths.load(ctx).first { it.name == "doaa" }
        for (id in mixed) {
            val e = doaa.entries.first { it.id == id }
            assertNotNull("شارة $id", e.hakam)
            assertEquals("حالة $id", "mixed", e.hakam!!.state)
            // جملة ثابتة غير منسوبة — ما فيهاش اسم عالم ولا ترتيب
            assertEquals("جملة «مختلف فيه» لـ$id", com.daftari.app.library.Paths.MIXED_LINE, e.hakam!!.why)
            assertTrue("مفيش اسم عالم في الجملة", !e.hakam!!.why.contains("الألباني"))
        }
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PathsScreen.make("doaa")).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        val sv = findScroll(root)
        for (id in mixed) {
            val card = findCard(root, "المدخل " + com.daftari.app.library.AdhkarCounts.digits(id))
            assertNotNull("صف $id", card)
            val loc = IntArray(2); card!!.getLocationInWindow(loc)
            val svLoc = IntArray(2); sv!!.getLocationInWindow(svLoc)
            sv.scrollTo(0, (loc[1] - svLoc[1]).coerceAtLeast(0))
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            File("/downloads/paths-mixed-$id.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
        }
        c.pause().stop().destroy()
        // مفيش URL خام في أي سطر مصدر
        for (p in Paths.load(ctx)) for (e in p.entries) {
            assertTrue("رابط خام في المدخل ${e.id}: ${e.source}", !e.source.contains("http"))
        }
    }

    @Test fun fullScreen() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PathsScreen.make("doaa")).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File("/downloads/paths-100.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        c.pause().stop().destroy()
        assertTrue(File("/downloads/paths-100.png").length() > 5000)
    }
}
