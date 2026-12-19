package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.library.Adhkar2Screen
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * إثبات بصري لرسم العشرين مدخل غير الحرفي: صورة شاشة حقيقية لكل مدخل من Adhkar2Screen،
 * + فحص كل حرف في متنهم على خط التطبيق (daftari_meem) وذكر أي حرف مش بيتعرض باسمه.
 * دي صور من الكود (Robolectric) مش من جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class UthmaniRenderTest {
    private val nums = intArrayOf(4, 23, 31, 66, 69, 70, 76, 99, 101, 106, 115, 119, 133, 135, 155, 195, 214, 235, 243, 266)

    private fun norm(s: String) = s.replace(Regex("[\\s\\u0640\\u200c\\u200f\\u200e]"), "")

    private fun collect(v: View, out: MutableList<TextView>) {
        if (v is TextView) out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), out)
    }

    @Test fun renderTwentyEntries() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pack = JSONObject(ctx.assets.open("library2/adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val texts = LinkedHashMap<Int, String>()
        val groups = pack.getJSONArray("groups")
        for (g in 0 until groups.length()) {
            val es = groups.getJSONObject(g).getJSONArray("entries")
            for (i in 0 until es.length()) {
                val e = es.getJSONObject(i)
                val id = e.getString("id")
                if (!id.startsWith("hisn-")) continue
                val n = id.removePrefix("hisn-").toInt()
                if (n in nums.toList()) texts[n] = e.getString("text")
            }
        }
        // فحص الحروف على خط التطبيق
        val tf = androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.daftari_meem)
        val paint = Paint().apply { typeface = tf ?: Typeface.DEFAULT; textSize = 40f }
        val sb = StringBuilder("فحص حروف العشرين مدخل على خط daftari_meem (Robolectric NATIVE)\n")
        sb.append("الخط: ").append(if (tf != null) "daftari_meem محمّل" else "غير محمّل — فحص على الخط الافتراضي").append('\n')
        var missingTotal = 0
        for ((n, t) in texts) {
            val bad = LinkedHashSet<String>()
            for (ch in t) {
                if (ch.isWhitespace()) continue
                if (!paint.hasGlyph(ch.toString())) bad.add("U+%04X %s".format(ch.code, ch))
            }
            missingTotal += bad.size
            sb.append("hisn-").append(n).append(": حروف=").append(t.length).append(" مش معروضة=")
                .append(bad.size).append(if (bad.isEmpty()) "" else " → " + bad.joinToString(", ")).append('\n')
        }
        sb.append("الإجمالي: ").append(texts.size).append(" مدخل، حروف مش معروضة = ").append(missingTotal).append('\n')
        File("/downloads/uthmani-glyph-report.txt").writeText(sb.toString())

        // صور الشاشة
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, Adhkar2Screen()).commitNow()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        fun layoutRoot() {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, 1080, 2280)
        }
        layoutRoot()
        val views = ArrayList<TextView>()
        collect(root, views)
        val sv = findScroll(root)
        assertTrue("مفيش ScrollView في شاشة الأذكار", sv != null)
        val made = ArrayList<String>()
        for ((n, t) in texts) {
            val key = norm(t).take(40)
            val v = views.firstOrNull { norm(it.text.toString()).startsWith(key) }
            if (v == null) { made.add("hisn-$n: مش لاقي الـTextView"); continue }
            val loc = IntArray(2); v.getLocationInWindow(loc)
            sv!!.scrollTo(0, (sv.scrollY + loc[1] - 220).coerceAtLeast(0))
            repeat(3) { shadowOf(android.os.Looper.getMainLooper()).idle() }
            layoutRoot()
            val bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            File("/downloads/uthmani-entry-" + n + ".png").outputStream().use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
            made.add("hisn-$n: ok")
        }
        File("/downloads/uthmani-shots.txt").writeText(made.joinToString("\n"))
        ctl.pause().stop().destroy()
        assertTrue("صور ناقصة: " + made.filter { !it.endsWith("ok") }, made.all { it.endsWith("ok") })
    }

    private fun findScroll(v: View): ScrollView? {
        if (v is ScrollView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }
        return null
    }
}
