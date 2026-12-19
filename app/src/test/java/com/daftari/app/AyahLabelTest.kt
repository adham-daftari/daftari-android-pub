package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Seasons
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * حراسة على رقم الآية في «آية اليوم»: ما ينفعش يطلع رقم أقل من ١،
 * ولازم اسم السورة ورقم الآية يطابقوا النص المعروض فعلًا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AyahLabelTest {

    @After
    fun reset() { Seasons.injectedToday = null }

    @Test fun everySuraStartsWithAyahOne() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        var bad = ""
        (1..114).forEach { s ->
            val list = try { QuranDb.ayahs(ctx, s) } catch (e: Throwable) { emptyList() }
            if (list.isEmpty()) bad += " سورة $s فاضية؛"
            else {
                if (list.first().first != 1) bad += " سورة $s بتبدأ من ${list.first().first}؛"
                if (list.any { it.first < 1 }) bad += " سورة $s فيها أرقام أقل من ١: ${list.map { it.first }}؛"
                if (list.size != QuranDb.SURA_AYAH_COUNTS[s - 1]) bad += " سورة $s عددها ${list.size} والمتوقع ${QuranDb.SURA_AYAH_COUNTS[s - 1]}؛"
            }
        }
        assertEquals("مشاكل في ترقيم الآيات: $bad", "", bad)
    }

    private fun texts(v: android.view.View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text?.toString() ?: "")
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    /** كل سطور المصدر المعروضة (سطر السورة وسطر الآية منفصلين في ٣.٤٨.١). */
    private fun sourceLines(date: LocalDate): Pair<String, String> {
        Seasons.injectedToday = date
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, com.daftari.app.ui.home.HomeFragment()).commitNow()
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val all = texts(a.window.decorView)
        val sura = all.firstOrNull { it.startsWith("سورة ") } ?: ""
        val ayah = all.firstOrNull { it.startsWith("الآية ") } ?: ""
        return sura to ayah
    }

    /** مقاس سطر المصدر المعروض لازم ١٤sp أو أكتر (قرار ٣.٤٨.١). */
    private fun sourceTextSizes(date: LocalDate): List<Float> {
        Seasons.injectedToday = date
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, com.daftari.app.ui.home.HomeFragment()).commitNow()
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val out = ArrayList<Float>()
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) {
                val t = v.text?.toString() ?: ""
                if (t.startsWith("سورة ") || t.startsWith("الآية ")) out.add(v.textSize / v.resources.displayMetrics.scaledDensity)
            }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.window.decorView)
        return out
    }

    @Test fun homeAyahLabelIsNeverZero() {
        val dates = listOf(
            LocalDate.of(2027, 8, 5), LocalDate.of(2026, 12, 9), LocalDate.of(2027, 2, 14),
            LocalDate.of(2027, 5, 9), LocalDate.of(2027, 11, 2), LocalDate.of(2028, 1, 20)
        )
        dates.forEach { d ->
            val (sura, ayah) = sourceLines(d)
            Seasons.injectedToday = null
            assertTrue("مفيش سطر سورة للآية في $d", sura.isNotBlank())
            assertTrue("مفيش سطر «الآية» في $d", ayah.isNotBlank())
            val num = Regex("الآية\\s+([٠-٩0-9]+)").find(ayah)?.groupValues?.get(1) ?: ""
            assertTrue("رقم الآية مش موجود في «$ayah»", num.isNotBlank())
            val latin = U.latin(num).toIntOrNull() ?: -1
            assertTrue("رقم الآية في $d كان «$num» في «$ayah»", latin >= 1)
            assertTrue("اسم السورة مش معروف في «$sura»", QuranDb.SURA_NAMES.any { sura.contains("سورة $it") })
            // والمرجع لازم يبقى سطرين منفصلين مش سطر واحد
            assertTrue("السورة والآية لازم يبقوا سطرين منفصلين، لكن السورة «$sura» والآية «$ayah»", sura != ayah)
        }
    }

    @Test fun labelMatchesTheAyahShownInTheCard() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = LocalDate.of(2027, 8, 5)
        val (suraLine, ayahLine) = sourceLines(d)
        Seasons.injectedToday = null
        val sura = (d.dayOfYear % 114) + 1
        val list = QuranDb.ayahs(ctx, sura)
        val pick = list[(d.dayOfYear / 7) % list.size]
        assertEquals("سطر السورة مش مطابق لسورة رقم $sura", "سورة " + QuranDb.SURA_NAMES[sura - 1], suraLine.trim())
        val shown = Regex("الآية\\s+([٠-٩0-9]+)").find(ayahLine)?.groupValues?.get(1) ?: ""
        assertEquals("رقم الآية المعروض «$shown» في «$ayahLine» مش رقم الآية اللي في القاعدة (${pick.first})", pick.first, U.latin(shown).toIntOrNull() ?: -1)
        val sizes = sourceTextSizes(d)
        Seasons.injectedToday = null
        assertTrue("مقاسات سطور المصدر كانت $sizes ولازم كلها ١٤sp أو أكتر", sizes.isNotEmpty() && sizes.all { it >= 13.9f })
    }
}
