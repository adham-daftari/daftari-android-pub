package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** ورقة أيقونات: بترسم مجموعة أيقونات من ملفات المصلي مع أسمائها، عشان أختار بعيني مش بالتخمين. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h640dp-xhdpi")
class MoslayIconsSheetTest {

    private val names = listOf(
        "duaa_cat_quran_ic", "quran_icon", "quran_image", "mushaf_1", "mushaf_border_blue",
        "duaa_list_icon", "knoz_icon", "azkar_knoz", "ic_menu_doaa", "ic_menu_sebha",
        "compass_icon", "challenges_progress_icon", "duaa_cat_werd_ic", "more_khatamat_green",
        "charity_bank_donations_icon", "main_more", "duaa_cat_save_ic", "duaa_cat_sunnah_ic",
        "duaa_cat_roqia_ic", "duaa_worship_ic", "in_this_day_ic", "growth_worships_ic",
        "goodness_bank_ic", "duaa_khatma_icon", "light_settings_icon", "duaa_cat_quran_ic"
    )

    @Test fun sheet() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cell = 90
        val cols = 6
        val rows = (names.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val txt = Paint().apply { color = Color.BLACK; textSize = 8f; isAntiAlias = true }
        names.forEachIndexed { i, n ->
            val id = ctx.resources.getIdentifier(n, "drawable", ctx.packageName)
            val x = (i % cols) * cell
            val y = (i / cols) * cell
            if (id != 0) {
                val d = ctx.getDrawable(id) ?: return@forEachIndexed
                d.setBounds(x + 22, y + 8, x + 66, y + 52)
                d.draw(c)
            }
            c.drawText(if (id == 0) "MISSING" else n.take(18), x + 3f, y + 70f, txt)
        }
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/icons-sheet.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
