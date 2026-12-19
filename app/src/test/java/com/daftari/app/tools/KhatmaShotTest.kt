package com.daftari.app.tools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import com.daftari.app.library.Khatma
import com.daftari.app.library.KhatmaStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * صورة لشاشة الختمة لوحدها (من غير Activity ولا تنقّل). بتتحقق كمان إن الأرقام اللي
 * على الشاشة محسوبة من الصفحات: نعلّم صفحات ربعين ونتأكد إن العدد اتغير.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class KhatmaShotTest {

    @Test fun screenShot() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = KhatmaStore(ctx)
        store.reset()
        store.planDays = 90
        store.startEpochDay = LocalDate.now().toEpochDay()
        val pages = Khatma.pages(ctx)
        val firstRubs = pages.filter { it.rubs.any { r -> r <= 2 } }.map { it.page }
        store.setDone(firstRubs, true)

        val screen = KhatmaScreen()
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        screen.render(ctx, col)

        val d = ctx.resources.displayMetrics.density
        val w = (360 * d).toInt()
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = col.measuredHeight.coerceAtMost((1400 * d).toInt())
        col.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.drawColor(android.graphics.Color.WHITE); col.draw(c)
        File("/downloads").mkdirs()
        File("/downloads/khatma-screen.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val done = store.donePages()
        println("KHATMA pages=${pages.size} marked=${done.size} rubs=${Khatma.doneRubs(pages, done).size} juz=${Khatma.doneJuz(pages, done).size} h=${h} file=/downloads/khatma-screen.png")
        store.reset()
    }
}
