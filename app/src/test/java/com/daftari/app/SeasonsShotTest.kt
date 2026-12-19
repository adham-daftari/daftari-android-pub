package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.daftari.app.ui.design.Seasons
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * لقطات «مواسم ضياء» (بند ٣٧٨) بتاريخ محقون.
 *
 * الحقن على التاريخ نفسه مش على الشهر، فالتاريخ الهجري المعروض والموسم
 * الاتنين من نفس اليوم — اللقطة متسقة ومش متضاربة.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class SeasonsShotTest {

    @After
    fun reset() { Seasons.injectedToday = null }

    /** أول يوم في التقويم الهجري شهره [month] (بندور لحد ما نلاقيه). */
    private fun dateInHijriMonth(month: Int): LocalDate {
        var d = LocalDate.of(2027, 1, 1)
        repeat(800) {
            if (Seasons.hijriMonth(d) == month) return d
            d = d.plusDays(1)
        }
        throw IllegalStateException("مفيش يوم لقيناه في الشهر $month")
    }

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text?.toString() ?: "")
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun shoot(date: LocalDate, name: String): List<String> {
        Seasons.injectedToday = date
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, com.daftari.app.ui.home.MoslayHomeFragment()).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 1780
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/$name.png").length() > 5000)
        return texts(root)
    }

    @Test fun ramadanHomeShot() {
        val t = shoot(dateInHijriMonth(9), "season_ramadan")
        assertTrue("لازم يبان شيب موسم رمضان", t.any { it == "موسم رمضان" })
        assertTrue("التاريخ الهجري لازم يبقى في رمضان كمان", t.any { it.contains("رمضان") && it.contains("144") })
    }

    @Test fun hajjHomeShot() {
        val t = shoot(dateInHijriMonth(12), "season_hajj")
        assertTrue("لازم يبان شيب موسم الحج", t.any { it == "موسم الحج" })
        assertTrue("التاريخ الهجري لازم يبقى في ذي الحجة كمان", t.any { it.contains("ذو الحجة") || it.contains("ذي الحجة") })
    }

    @Test fun defaultSeasonHasNoChip() {
        val t = shoot(dateInHijriMonth(3), "season_default")
        assertTrue("ما ينفعش يظهر شيب موسم في الشهر العام", t.none { it.startsWith("موسم ") })
    }
}
