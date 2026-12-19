package com.daftari.app.tools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.library.Khatma
import com.daftari.app.library.KhatmaStore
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
 * صورة شاشة الختمة **داخل التطبيق نفسه** (Activity + ثيم التطبيق)، مش رسم معزول —
 * عشان اللون والخط والاتجاه يتشافوا في سياقهم الحقيقي.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class KhatmaInAppShotTest {

    @Test fun inApp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = KhatmaStore(ctx)
        store.reset()
        store.planDays = 90
        store.startEpochDay = LocalDate.now().toEpochDay()
        val pages = Khatma.pages(ctx)
        store.setDone(pages.filter { it.rubs.any { r -> r <= 2 } }.map { it.page }, true)

        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, KhatmaScreen()).commitNow()
        repeat(12) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }

        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads").mkdirs()
        File("/downloads/khatma-inapp.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("KHATMA_INAPP w=$w h=$h file=/downloads/khatma-inapp.png")
        store.reset()
    }
}
