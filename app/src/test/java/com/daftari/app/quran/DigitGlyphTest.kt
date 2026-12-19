package com.daftari.app.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import com.daftari.app.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * سؤال: الرقم اللي بيظهر في رقم الصفحة «٩» — هل بسبب إعداد الأرقام، ولا الخط بيرسم
 * الرقم اللاتيني كده؟ بنرسم نفس الرقم بالنوعين بنفس الخط ونبص.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DigitGlyphTest {

    @Test fun latinNineInTheMushafFont() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        fun add(label: String, s: String, withFont: Boolean) {
            col.addView(TextView(ctx).apply {
                text = label; textSize = 14f; setTextColor(Color.GRAY)
            })
            col.addView(TextView(ctx).apply {
                text = s; textSize = 40f; setTextColor(Color.BLACK)
                if (withFont) try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
            })
        }
        add("بدون خط: لاتيني 9 12 604", "9 12 604", false)
        add("بخط المصحف: لاتيني 9 12 604", "9 12 604", true)
        add("بخط المصحف: عربي ٩ ١٢ ٦٠٤", "٩ ١٢ ٦٠٤", true)
        val d = ctx.resources.displayMetrics.density
        val w = (340 * d).toInt()
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, w, col.measuredHeight)
        val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.drawColor(Color.WHITE); col.draw(c)
        File("/downloads").mkdirs()
        File("/downloads/digit-glyphs.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIGITS file=/downloads/digit-glyphs.png h=${col.measuredHeight}")
    }
}
