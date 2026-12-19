package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.PrayerCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** يرسم كارت المواقيت لوحده بمقاس شاشة حقيقي ويحفظه PNG للمراجعة البصرية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w393dp-h852dp-xxhdpi")
class PrayerCardShotTest {
    @Test
    fun shotCard() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val ctx = a
        val rows = listOf(
            PrayerCard.Row("الفجر", "04:40", true),
            PrayerCard.Row("الظهر", "11:42", true),
            PrayerCard.Row("العصر", "15:17", false),
            PrayerCard.Row("المغرب", "17:17", false),
            PrayerCard.Row("العشاء", "18:31", false)
        )
        val h = PrayerCard.build(ctx, "صلّ في الوقت مع تنبيهات دقيقة", "مواقيت اليوم محسوبة لموقعك المحفوظ", rows, 2, 5)
        val card: View = h.view
        val w = 1080; val pad = 36
        card.measure(View.MeasureSpec.makeMeasureSpec(w - pad * 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        card.layout(pad, pad, w - pad, pad + card.measuredHeight)
        val bmp = Bitmap.createBitmap(w, card.measuredHeight + pad * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#FDFCF8"))
        card.draw(c)
        val out = File("/downloads/shot-card.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT " + out.absolutePath + " " + out.length() + " h=" + bmp.height)
    }
}
