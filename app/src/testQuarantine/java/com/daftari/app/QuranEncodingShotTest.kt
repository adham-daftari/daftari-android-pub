package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * إثبات بصري لسؤال الترميز: نفس الآية من `quran.db` ومن `tajweed_hafs.txt`،
 * بنفس الخط اللي التطبيق بيستخدمه، جنب بعض (قرار المحتوى ٢٠٢٦-١٢-١٣ ٠٠:٢٦).
 *
 * الغرض: **الفرق اللي مش بيتشاف مش فرق للمستخدم.** فالتوحيد ما يحصلش قبل ما الشكلين يتشافوا.
 * دي رندر من الكود (Robolectric) — بتثبت الرسم بالخط، مش تشكيل عربي على جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class QuranEncodingShotTest {

    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun dbFile(): File = File(ctx.cacheDir, "q.db").also { f ->
        if (!f.exists() || f.length() == 0L) {
            ctx.assets.open("quran.db").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        }
    }

    private fun dbText(sura: Int, ayah: Int): String {
        val con = android.database.sqlite.SQLiteDatabase.openDatabase(
            dbFile().path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
        con.rawQuery(
            "select text from ayahs where sura=? and ayah=?",
            arrayOf(sura.toString(), ayah.toString())).use { c ->
            c.moveToFirst()
            val t = c.getString(0)
            con.close()
            return t
        }
    }

    private fun tajweedText(sura: Int, ayah: Int): String {
        val lines = ctx.assets.open("tajweed_hafs.txt").bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotBlank() }
        var idx = 0
        for (s in 1 until sura) idx += com.daftari.app.quran.QuranDb.ayahCount(ctx, s)
        idx += ayah - 1
        return lines[idx].substringBefore('\t')
    }

    private fun row(label: String, text: String, size: Float): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24, 18, 24, 18)
        addView(TextView(ctx).apply {
            this.text = label
            textSize = 11f
            gravity = Gravity.END
            setTextColor(Color.parseColor("#64717D"))
        })
        addView(TextView(ctx).apply {
            this.text = text
            textSize = size
            gravity = Gravity.END
            setLineSpacing(0f, 1.6f)
            setTextColor(Color.parseColor("#14231E"))
            try { typeface = ctx.resources.getFont(R.font.daftari_meem) } catch (e: Throwable) { }
        })
    }

    @Test
    fun sameAyahFromBothFiles() {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FFFDF6"))
        }
        // ١:٦ — الفرق المطلوب: U+0670 («رَٰط») مقابل U+0672 («رَٲط»)
        col.addView(row("quran.db — ١:٦", dbText(1, 6), 34f))
        col.addView(row("tajweed_hafs.txt — ١:٦", tajweedText(1, 6), 34f))
        // ٢:٤ — موضع من مواضع كرسي الهمزة
        col.addView(row("quran.db — ٢:٤", dbText(2, 4), 26f))
        col.addView(row("tajweed_hafs.txt — ٢:٤", tajweedText(2, 4), 26f))
        // ١:٥ — متطابقة (ضابط)
        col.addView(row("quran.db — ١:٥ (ضابط)", dbText(1, 5), 26f))
        col.addView(row("tajweed_hafs.txt — ١:٥ (ضابط)", tajweedText(1, 5), 26f))

        col.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, col.measuredWidth, col.measuredHeight)
        val b = Bitmap.createBitmap(col.measuredWidth, col.measuredHeight, Bitmap.Config.ARGB_8888)
        col.draw(Canvas(b))
        File("/downloads/quran-encoding-db-vs-tajweed.png").outputStream().use {
            b.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        b.recycle()
        assertTrue("الرندر اتعمل", File("/downloads/quran-encoding-db-vs-tajweed.png").length() > 5000)
    }
}
