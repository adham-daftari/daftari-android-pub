package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.Adaptive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** تخطيطات تكيفية للشاشات الكبيرة (بند ٣٧٦ من ضياء). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class)
class AdaptiveTest {

    @Test fun threeWidthClasses() {
        assertEquals(Adaptive.COMPACT, Adaptive.widthClass(360))
        assertEquals(Adaptive.COMPACT, Adaptive.widthClass(599))
        assertEquals(Adaptive.MEDIUM, Adaptive.widthClass(600))
        assertEquals(Adaptive.MEDIUM, Adaptive.widthClass(839))
        assertEquals(Adaptive.EXPANDED, Adaptive.widthClass(840))
        assertEquals(Adaptive.EXPANDED, Adaptive.widthClass(1280))
    }

    @Test fun compactKeepsTodaysShape() {
        // الشاشة الصغيرة زي ما هي بالحرف: عمودان وحشو ١٤ وبلا تقفيل عرض
        assertEquals(2, Adaptive.gridColumns(360))
        assertEquals(14, Adaptive.outerPaddingDp(360))
        assertEquals(360, Adaptive.contentMaxWidthDp(360))
        assertFalse(Adaptive.widthClass(360) != Adaptive.COMPACT)
    }

    @Test fun largerScreensGetMoreColumnsAndReadableWidth() {
        assertEquals(3, Adaptive.gridColumns(700))
        assertEquals(4, Adaptive.gridColumns(1000))
        assertEquals(24, Adaptive.outerPaddingDp(700))
        assertEquals(32, Adaptive.outerPaddingDp(1000))
        assertEquals(640, Adaptive.contentMaxWidthDp(700))
        assertEquals(760, Adaptive.contentMaxWidthDp(1000))
        assertTrue("المحتوى في الشاشة الكبيرة لازم يتقفل عند حد مقروء", Adaptive.contentMaxWidthDp(1600) < 1600)
    }

    @Test @Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
    fun phoneStaysTwoColumns() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertFalse(Adaptive.isLarge(ctx))
        assertEquals(2, Adaptive.gridColumns(ctx.resources.configuration.screenWidthDp))
    }

    @Test @Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w800dp-h1280dp-xxhdpi")
    fun tabletIsLargeAndGetsMoreColumns() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue(Adaptive.isLarge(ctx))
        // ٨٠٠dp = الدرجة المتوسطة: تلاتة أعمدة (الأربعة من ٨٤٠ وفوق، مغطاة في اختبار المنطق)
        assertEquals(3, Adaptive.gridColumns(ctx.resources.configuration.screenWidthDp))
        assertTrue("عرض المحتوى لازم يكون أقل من عرض الشاشة", Adaptive.contentWidthPx(ctx) < ctx.resources.displayMetrics.widthPixels)
    }

    @Test @Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w800dp-h1280dp-xxhdpi")
    fun tabletDoorGridShot() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, com.daftari.app.ui.doors.DoorsGridFragment()).commitNow()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 2400; val h = 3200
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/doors_tablet.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/doors_tablet.png").length() > 5000)
    }
}
