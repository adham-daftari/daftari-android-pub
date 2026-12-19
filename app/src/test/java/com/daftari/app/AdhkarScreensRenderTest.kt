package com.daftari.app
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AdhkarScreensRenderTest {
  private fun shot(v: View, p: String) {
    v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
    v.layout(0, 0, 1080, 2280)
    val b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
    v.draw(Canvas(b))
    File(p).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    b.recycle()
  }
  private fun render(f: androidx.fragment.app.Fragment, p: String) {
    val c = Robolectric.buildActivity(MainActivity::class.java).setup()
    val a = c.get()
    a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
    repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    shot(a.window.decorView, p)
    c.pause().stop().destroy()
  }
  @Test fun indexAndBab() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    render(Adhkar2Screen(), "/downloads/adhkar-index-100.png")
    val g = Adhkar2.groups(ctx).first { it.kind != "app_category" }
    render(AdhkarBabScreen.make(g.name), "/downloads/adhkar-bab-100.png")
    for (p in listOf("adhkar-index-100", "adhkar-bab-100")) assertTrue(p, File("/downloads/$p.png").length() > 5000)
  }
}
