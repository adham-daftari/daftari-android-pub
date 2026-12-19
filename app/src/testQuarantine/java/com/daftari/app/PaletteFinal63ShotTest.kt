package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.View
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.blk2.S47Live
import com.daftari.app.build.blk4.B4CalcLive
import com.daftari.app.build.blk4.B4Dialogs
import com.daftari.app.build.quran.Quran35
import com.daftari.app.data.Prefs
import com.daftari.app.tools.MihrabScreen
import com.daftari.app.ui.design.AstrolabePrayerPanel
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.home.MoslayHomeFragment
import com.daftari.app.ui.misc.CrashLogScreen
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.ui.misc.ZakatFragment
import java.io.File
import java.time.ZonedDateTime
import java.util.TimeZone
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

/** Repeat this exact harness on the baseline and patched trees. Test-private preferences only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h780dp-notnight-xxhdpi")
class PaletteFinal63ShotTest {
    private fun shot(name: String, fragment: Fragment, time: String = "2026-12-17T15:05:00+02:00[Africa/Cairo]") {
        val timezone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Africa/Cairo"))
        try {
            val app = ApplicationProvider.getApplicationContext<android.content.Context>()
            val prefs = Prefs(app)
            prefs.welcomed = true
            prefs.lat = 30.0444
            prefs.lon = 31.2357
            prefs.cityName = "القاهرة"
            prefs.arabicDigits = true
            val theme = ThemeStore(app)
            theme.tourSeen = true
            theme.themeId = "madina"
            NavMemo.forget(app)
            SystemClock.setCurrentTimeMillis(ZonedDateTime.parse(time).toInstant().toEpochMilli())
            val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
            try {
                val a = ctl.get()
                a.supportFragmentManager.beginTransaction().replace(R.id.container, fragment).commitNow()
                val root = a.window.decorView
                val w = 1080
                val h = 2340
                repeat(4) {
                    shadowOf(Looper.getMainLooper()).idle()
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                }
                a.refreshTabHighlight()
                shadowOf(Looper.getMainLooper()).idle()
                assertNotNull("The requested Android screen did not create a view", fragment.view)
                assertEquals(w, root.width)
                assertEquals(h, root.height)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                try {
                    root.draw(Canvas(bmp))
                    val dir = File(System.getenv("PALETTE_SHOT_DIR") ?: "/downloads/palette-final63-renders")
                    check(dir.exists() || dir.mkdirs()) { "Cannot create $dir" }
                    val target = File(dir, "$name.png")
                    target.outputStream().use { assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    assertTrue("Capture is too small to be a whole screen: $target", target.length() > 5000)
                    println("PALETTE_SHOT $name 1080x2340 ${target.absolutePath}")
                } finally { bmp.recycle() }
            } finally { ctl.pause().stop().destroy() }
        } finally { TimeZone.setDefault(timezone) }
    }

    @Test fun prayerDial() = shot("AstrolabePrayerPanel-evening", AstrolabePrayerPanel.open(true), "2026-12-17T17:10:00+02:00[Africa/Cairo]")
    @Test fun homeDial() = shot("05-MoslayHomeFragment", AstrolabePrayerPanel.open(false))
    @Test fun moslayHome() = shot("MoslayHomeFragment-home", MoslayHomeFragment())
    @Test fun beads() = shot("b19-01-SabhaFragment", SabhaFragment())
    @Test fun mihrabCountdown() = shot("b20-01-MihrabScreen", MihrabScreen(), "2026-12-17T13:25:00+02:00[Africa/Cairo]")
    @Test fun zakat() = shot("ZakatFragment-zakat", ZakatFragment())
    @Test fun dialogSamples() = shot("B4Dialogs-dialogs", B4Dialogs())
    @Test fun calculator() = shot("B4CalcLive-calc", B4CalcLive())
    @Test fun recitationOrder() = shot("Quran35-order", Quran35())
    @Test fun podcastEmpty() = shot("S47Live-podcast", S47Live())
}
