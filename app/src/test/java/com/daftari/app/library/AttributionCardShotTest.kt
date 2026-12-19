package com.daftari.app.library

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * صورة لكارت الإسناد لوحده — من غير Activity ولا بحث ولا نتايج.
 * الهدف الوحيد: يبان إن الكارت بقى سطر واحد فيه اسم المصدر والرخصة.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AttributionCardShotTest {

    @Test fun collapsedCard() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val v: View = LibraryAttribution.card(
            ctx, booksCount = 24,
            openTitle = "الأربعون النووية",
            openAuthor = "الإمام يحيى بن شرف النووي",
            openSource = "ويكي مصدر العربية، صفحة «الأربعون النووية»"
        )
        val d = ctx.resources.displayMetrics.density
        val w = (360 * d).toInt(); val h = (200 * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST))
        v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.drawColor(android.graphics.Color.WHITE); v.draw(c)
        File("/downloads").mkdirs()
        File("/downloads/library-attribution.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("CARD_W=$w CARD_H=${v.measuredHeight} FILE=/downloads/library-attribution.png")
    }
}
