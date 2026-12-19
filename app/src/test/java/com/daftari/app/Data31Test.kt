package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerPlus
import com.daftari.app.quran.AyahMarks
import com.daftari.app.quran.AyahSheet
import com.daftari.app.quran.Khatma
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

/** اختبارات الإصدار 3.1: الكتب، الختمة، علامات الآيات، حسابات التنبيهات، التفسير الميسر في ورقة الآية */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class Data31Test {
    private val A = "src/main/assets/"
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun newBooksAreCompleteAndClean() {
        val idx = JSONArray(File(A + "books/wbooks.json").readText(Charsets.UTF_8))
        assertTrue(idx.length() >= 18)
        val bad = Regex("[A-Za-z]{3,}|https?://|\\{\\{|\\}\\}|\\[\\[|\\]\\]")
        for (i in 0 until idx.length()) {
            val e = idx.getJSONObject(i); val id = e.getString("id")
            val f = File(A + "books/w_$id.json"); assertTrue("$id missing", f.exists())
            val b = JSONObject(f.readText(Charsets.UTF_8))
            for (k in listOf("title", "author", "source", "licence")) assertTrue("$id no $k", b.optString(k).trim().length > 3)
            val secs = b.getJSONArray("sections"); assertTrue("$id sections", secs.length() > 0)
            var chars = 0
            for (j in 0 until secs.length()) {
                val t = secs.getJSONObject(j).getString("b"); chars += t.length
                assertFalse("$id sec $j latin/url/template: " + bad.find(t)?.value, bad.containsMatchIn(t))
                assertFalse("$id garbled", t.contains('\uFFFD'))
            }
            assertTrue("$id too short $chars", chars > 3000)
        }
    }

    @Test fun excludedAuthorsAbsent() {
        val idx = File(A + "books/wbooks.json").readText(Charsets.UTF_8)
        for (n in listOf("الغزالي", "الفوزان", "العدوي", "مدارج السالكين")) assertFalse("excluded: $n", idx.contains(n))
    }

    @Test fun khatmaOrderAndBoundaries() {
        assertEquals((1 to 2) to false, Khatma.after(1, 1))
        assertEquals((2 to 1) to false, Khatma.after(1, 7))
        assertEquals((114 to 6) to false, Khatma.after(114, 5))
        assertEquals((1 to 1) to true, Khatma.after(114, 6))
        assertEquals(6236, Khatma.indexOf(114, 6))
        // المسار الكامل بلا قفزات ولا تكرار
        var cur = 1 to 1; var n = 1
        while (true) { val (nx, done) = Khatma.after(cur.first, cur.second); if (done) break; cur = nx; n++ }
        assertEquals(6236, n)
    }

    @Test fun khatmaAdvancesAndCountsAndSurvivesNewPrefsObject() {
        val p = Prefs(ctx); p.khatmaSura = 114; p.khatmaAyah = 5; p.khatmaCount = 0; p.khatmaShown = 0
        assertEquals(114 to 5, Khatma.onUnlock(ctx))
        assertEquals(114 to 6, Khatma.onUnlock(ctx))
        val q = Prefs(ctx) // كأنه بعد إعادة التشغيل
        assertEquals(1, q.khatmaSura); assertEquals(1, q.khatmaAyah); assertEquals(1, q.khatmaCount); assertEquals(2, q.khatmaShown)
        assertEquals(1 to 1, Khatma.onUnlock(ctx)); assertEquals(1 to 2, Prefs(ctx).let { it.khatmaSura to it.khatmaAyah })
    }

    @Test fun ayahMarksToggle() {
        assertFalse(AyahMarks.has(ctx, 2, 255))
        assertTrue(AyahMarks.toggle(ctx, 2, 255)); assertTrue(AyahMarks.has(ctx, 2, 255))
        assertFalse(AyahMarks.toggle(ctx, 2, 255)); assertFalse(AyahMarks.has(ctx, 2, 255))
    }

    @Test fun muyassarForEveryAyahOfSamples() {
        for ((s, a) in listOf(1 to 1, 2 to 255, 36 to 1, 112 to 1, 114 to 6)) {
            val t = AyahSheet.muyassar(ctx, s, a); assertNotNull("muyassar $s:$a", t); assertTrue(t!!.length > 10)
        }
    }

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = Calendar.getInstance().apply { set(y, mo, d, h, mi, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    @Test fun quietHoursAndDhikrChain() {
        assertTrue(PrayerPlus.inQuiet(23 * 60 + 30, 23 * 60, 4 * 60)); assertTrue(PrayerPlus.inQuiet(2 * 60, 23 * 60, 4 * 60))
        assertFalse(PrayerPlus.inQuiet(12 * 60, 23 * 60, 4 * 60)); assertFalse(PrayerPlus.inQuiet(5, 0, 0))
        val now = at(2026, Calendar.DECEMBER, 8, 12, 0)
        assertEquals(now + 15 * 60_000L, PrayerPlus.nextDhikr(now, 15, 23 * 60, 4 * 60))
        val late = at(2026, Calendar.DECEMBER, 8, 22, 50)
        val nx = PrayerPlus.nextDhikr(late, 15, 23 * 60, 4 * 60)
        val c = Calendar.getInstance().apply { timeInMillis = nx }
        assertTrue("بعد ساعات الهدوء", c.get(Calendar.HOUR_OF_DAY) >= 4 && c.get(Calendar.HOUR_OF_DAY) < 5)
    }

    @Test fun iqamaFridayAndFastEve() {
        assertEquals(1_000_000L + 15 * 60_000L, PrayerPlus.iqamaAt(1_000_000L, 15))
        val tue = at(2026, Calendar.DECEMBER, 8, 10, 0) // الثلاثاء
        val fri = Calendar.getInstance().apply { timeInMillis = PrayerPlus.nextFriday(tue, 8 * 60) }
        assertEquals(Calendar.FRIDAY, fri.get(Calendar.DAY_OF_WEEK)); assertEquals(11, fri.get(Calendar.DAY_OF_MONTH)); assertEquals(8, fri.get(Calendar.HOUR_OF_DAY))
        val (t, nextDay) = PrayerPlus.nextFastEve(tue, 20 * 60)
        val c = Calendar.getInstance().apply { timeInMillis = t }
        assertEquals(Calendar.WEDNESDAY, c.get(Calendar.DAY_OF_WEEK)); assertEquals("الخميس", nextDay)
        val wedLate = at(2026, Calendar.DECEMBER, 9, 21, 0)
        val (t2, d2) = PrayerPlus.nextFastEve(wedLate, 20 * 60)
        assertEquals(Calendar.SUNDAY, Calendar.getInstance().apply { timeInMillis = t2 }.get(Calendar.DAY_OF_WEEK)); assertEquals("الاثنين", d2)
    }

    @Test fun progressBarShrinks() {
        assertEquals(1000, PrayerPlus.remainingPermille(0, 1000, 0)); assertEquals(500, PrayerPlus.remainingPermille(0, 1000, 500))
        assertEquals(0, PrayerPlus.remainingPermille(0, 1000, 1000)); assertEquals(0, PrayerPlus.remainingPermille(5, 5, 5))
        assertEquals(1000, PrayerPlus.remainingPermille(100, 1100, 0))
    }

    @Test fun dhikrWordingIsCitedAndFromData() {
        val js = JSONObject(File(A + "dhikr.json").readText(Charsets.UTF_8)); val a = js.getJSONArray("items")
        assertTrue(a.length() >= 5)
        for (i in 0 until a.length()) { val o = a.getJSONObject(i); assertTrue(o.has("t") || (o.getString("kind") == "quran" && o.getString("s").toInt() in 1..114)); assertTrue("ref $i", o.getString("ref").length > 5) }
    }
}
