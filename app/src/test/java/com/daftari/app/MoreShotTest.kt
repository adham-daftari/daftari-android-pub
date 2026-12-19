package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطة «المزيد» بسطر النسخة (لإثبات نسخة أي لقطة). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class MoreShotTest {
    @Test fun more() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        (a.findViewById<View>(R.id.container) as? com.google.android.material.bottomnavigation.BottomNavigationView)
            ?.selectedItemId = R.id.nav_more
        shadowOf(android.os.Looper.getMainLooper()).idle()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.ui.misc.MoreFragment()).commitNow()
        repeat(18) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        // نلاقي سطر النسخة نفسه ونمرّر لحد ما يبان
        val container = a.findViewById<android.view.ViewGroup>(R.id.container)
        fun findVersion(v: View?): android.widget.TextView? {
            if (v == null) return null
            if (v is android.widget.TextView && v.text?.toString()?.startsWith("نسخة") == true) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findVersion(v.getChildAt(i))?.let { return it }
            return null
        }
        val ver = findVersion(container)
        if (ver != null) {
            val sv = generateSequence(ver.parent as? View) { it.parent as? View }.filterIsInstance<android.widget.ScrollView>().firstOrNull()
            val loc = IntArray(2); ver.getLocationInWindow(loc)
            if (sv != null) {
                sv.scrollTo(0, (sv.getChildAt(0).height - sv.height).coerceAtLeast(0))
                repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
            }
            ver.getLocationInWindow(loc)
            println("VERSION_LINE_AT " + loc[0] + "," + loc[1] + " text=" + ver.text)
        } else println("VERSION_LINE_NOT_FOUND")
        // نرسم محتوى «المزيد» كله بارتفاعه الطبيعي، وبعدين نقصّ آخر جزء فيه سطر النسخة
        var content: View? = container?.getChildAt(0)
        if (content is android.widget.ScrollView && content.childCount > 0) content = content.getChildAt(0)
        val w = 1080
        if (content != null) {
            content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val ch = content.measuredHeight
            content.layout(0, 0, w, ch)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val bmp = Bitmap.createBitmap(w, ch, Bitmap.Config.ARGB_8888)
            content.draw(Canvas(bmp))
            File("/tmp/shots").mkdirs()
            File("/tmp/shots/more-full.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val loc = IntArray(2); ver?.getLocationInWindow(loc)
            println("FULL_H " + ch + " verY " + loc[1])
        }
    }
}
