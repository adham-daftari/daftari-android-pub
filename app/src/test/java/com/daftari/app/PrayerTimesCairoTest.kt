package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate

/** يطبع مواقيت القاهرة لليوم من محرك التطبيق نفسه، ويقيس طول النهار. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class PrayerTimesCairoTest {
    @Test fun cairo() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val p = Prefs(ctx)
        p.lat = 30.0444; p.lon = 31.2357; p.cityName = "القاهرة"; p.cityTz = "Africa/Cairo"
        p.method = "EGYPTIAN"; p.madhhab = "SHAFI"
        val t = PrayerEngine.timesFor(p, LocalDate.now())
        for ((k, v) in t) println("T $k ${PrayerEngine.fmt(p, k, v)}")
        val sr = t["الشروق"]!!.time; val mg = t["المغرب"]!!.time
        val mins = Duration.ofMillis(mg - sr).toMinutes()
        println("DAYLEN ${mins / 60}h${mins % 60}m  ($mins minutes)")
    }
}
