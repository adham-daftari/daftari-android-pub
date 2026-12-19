package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطة رفّ الأصول والمنهج (بند ٣٨٠). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ShelfShotTest {

    private fun render(name: String, scrollToEnd: Boolean, mode: String = "shelf_usul", height: Int = 1780, scrollTo: Int = -1) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val frag = com.daftari.app.library.LibScreenFragment.make(mode)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, frag).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = height
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        if (scrollTo >= 0) {
            val rv = findRecycler(root)
            repeat(4) {
                rv?.scrollToPosition(scrollTo)
                repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
                root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                root.layout(0, 0, w, h)
            }
            repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        }
        if (scrollToEnd) {
            val rv = findRecycler(root)
            rv?.scrollToPosition((rv.adapter?.itemCount ?: 1) - 1)
            repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        val out = File("/tmp/shots/$name.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/$name.png").length() > 5000)
    }

    private fun findRecycler(v: View): androidx.recyclerview.widget.RecyclerView? {
        if (v is androidx.recyclerview.widget.RecyclerView) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findRecycler(v.getChildAt(i))?.let { return it }
        return null
    }

    @Test fun shelfScreenShot() = render("shelf_usul", false)

    @Test fun shelfStageThreeShot() = render("shelf_usul_stage3", true)

    @Test fun shelfHadithShot() = render("shelf_hadith", false, "shelf_hadith")

    @Test fun shelfTafsirShot() = render("shelf_tafsir", false, "shelf_tafsir")

    @Test fun shelfAqidaShot() = render("shelf_aqida", false, "shelf_aqida")

    @Test fun shelfAqidaEndShot() = render("shelf_aqida_end", true, "shelf_aqida")

    @Test fun shelfFiqhShot() = render("shelf_fiqh", false, "shelf_fiqh")

    @Test fun shelfFiqhEndShot() = render("shelf_fiqh_end", true, "shelf_fiqh")

    @Test fun shelfTazkiyaShot() = render("shelf_tazkiya", false, "shelf_tazkiya")

    @Test fun shelfTazkiyaEndShot() = render("shelf_tazkiya_end", true, "shelf_tazkiya")

    @Test fun shelfTazkiyaMissingShot() = render("shelf_tazkiya_missing", false, "shelf_tazkiya", 1780, 14)

    @Test fun shelfTazkiyaTallShot() = render("shelf_tazkiya_tall", false, "shelf_tazkiya", 6200)

    @Test fun shelfSiyarShot() = render("shelf_siyar", false, "shelf_siyar")

    @Test fun shelfSiyarTallShot() = render("shelf_siyar_tall", false, "shelf_siyar", 4600)

    @Test fun shelfNisaShot() = render("shelf_nisa", false, "shelf_nisa")

    @Test fun shelfNisaTallShot() = render("shelf_nisa_tall", false, "shelf_nisa", 5200)

    @Test fun shelfLughaShot() = render("shelf_lugha", false, "shelf_lugha")

    @Test fun shelfLughaTallShot() = render("shelf_lugha_tall", false, "shelf_lugha", 5200)

    @Test fun shelfUlumShot() = render("shelf_ulum", false, "shelf_ulum")

    @Test fun shelfUlumTallShot() = render("shelf_ulum_tall", false, "shelf_ulum", 4600)

    @Test fun shelfDalilShot() = render("shelf_dalil", false, "shelf_dalil")

    @Test fun shelfDalilTallShot() = render("shelf_dalil_tall", false, "shelf_dalil", 5200)

    @Test fun shelfHadithRijalShot() = render("shelf_hadith_rijal", true, "shelf_hadith", 2400)
}
