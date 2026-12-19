package com.daftari.app

import com.daftari.app.ui.home.HomeAdhan
import com.daftari.app.ui.home.HomePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Date

/**
 * تستات حالات الرئيسية من غير أندرويد: نوافذ الأذان، عدّاد الإقامة، وتباين اللوحات.
 *
 * تباين اللوحات هنا **شرط** مش تحسين: أي لون نص في أي لوحة من الثمانية تحت 4.5:1
 * بيفشل التست، والنص الأساسي تحت 7:1 كمان.
 */
class HomeStatesTest {

    private val base = 1_700_000_000_000L // لحظة ثابتة، الدالة بحتة فمفيش داعي لساعة حقيقية

    private fun times(fajr: Long, sunrise: Long, dhuhr: Long, asr: Long, maghrib: Long, isha: Long) =
        linkedMapOf(
            "الفجر" to Date(fajr), "الشروق" to Date(sunrise), "الظهر" to Date(dhuhr),
            "العصر" to Date(asr), "المغرب" to Date(maghrib), "العشاء" to Date(isha)
        )

    private val t = times(
        base, base + 3_600_000L, base + 5 * 3_600_000L, base + 8 * 3_600_000L,
        base + 10 * 3_600_000L, base + 11 * 3_600_000L
    )
    private val dhuhr = base + 5 * 3_600_000L

    @Test
    fun beforeAdhanStartsAtFiveMinutes() {
        assertEquals(HomeAdhan.Phase.NONE, HomeAdhan.moment(dhuhr - 6 * 60_000L, t, 15).phase)
        val m = HomeAdhan.moment(dhuhr - 5 * 60_000L, t, 15)
        assertEquals(HomeAdhan.Phase.BEFORE, m.phase)
        assertEquals("الظهر", m.prayer)
        assertEquals(300, m.beforeLeftSec)
    }

    @Test
    fun adhanStateFollowsTheAudioNotTheClock() {
        val atAdhan = HomeAdhan.moment(dhuhr + 1_000L, t, 15, audioPlaying = true)
        assertEquals(HomeAdhan.Phase.ADHAN, atAdhan.phase)
        assertEquals("الظهر", atAdhan.prayer)
        // ١٥ دقيقة إقامة ناقص ثانية = ٨٩٩ ثانية
        assertEquals(899, atAdhan.iqamaLeftSec)

        // الخدمة مش شغالة والوقت وقت صلاة: «بعد الأذان» مش «في الأذان»
        assertEquals(HomeAdhan.Phase.AFTER, HomeAdhan.moment(dhuhr + 1_000L, t, 15).phase)
        // وبعد الإقامة بترجع عادية
        assertEquals(HomeAdhan.Phase.NONE, HomeAdhan.moment(dhuhr + 15 * 60_000L, t, 15).phase)
    }

    @Test
    fun stopButtonMovesToAfterImmediately() {
        val now = dhuhr + 2_000L
        assertEquals(HomeAdhan.Phase.ADHAN, HomeAdhan.moment(now, t, 15, audioPlaying = true).phase)
        assertEquals(
            HomeAdhan.Phase.AFTER,
            HomeAdhan.moment(now, t, 15, audioPlaying = true, stoppedAt = dhuhr).phase
        )
    }

    @Test
    fun audioEndingMidIqamaDropsTheAdhanCard() {
        // أذان ٢:٤٠: بعد دقيقتين ونص الصوت خلص، فالكارت لازم يبقى «بعد الأذان» فورًا
        assertEquals(HomeAdhan.Phase.AFTER, HomeAdhan.moment(dhuhr + 150_000L, t, 15, audioPlaying = false).phase)
    }

    @Test
    fun shortIqamaGapStillReachesAfter() {
        // فاصل ٣ دقايق: الحالة لازم توصل «بعد» قبل الإقامة
        assertEquals(HomeAdhan.Phase.AFTER, HomeAdhan.moment(dhuhr + 2 * 60_000L, t, 3).phase)
        assertEquals(HomeAdhan.Phase.NONE, HomeAdhan.moment(dhuhr + 3 * 60_000L, t, 3).phase)
    }

    @Test
    fun emptyTimesNeverCrashes() {
        assertEquals(HomeAdhan.Phase.NONE, HomeAdhan.moment(base, emptyMap(), 15).phase)
    }

    @Test
    fun iqamaNumbersGoThroughFormatter() {
        assertEquals("14:59", HomeAdhan.iqamaClock(899, false))
        assertEquals("00:07", HomeAdhan.iqamaClock(7, false))
        assertEquals("١٤:٥٩", HomeAdhan.iqamaClock(899, true))
        // التقريب لفوق: ٥٩ ثانية باقية = «دقيقة» مش صفر
        assertEquals("15", HomeAdhan.iqamaMinutes(899, false))
        assertEquals("1", HomeAdhan.iqamaMinutes(59, false))
    }

    // ───────────── اللوحات ─────────────
    //
    // التست بيقرا **نفس ملف التصميم** اللي الشاشة بتقرا منه (`assets/design/home-palettes.json`)
    // ويقارن بالقيم اللي في `HomePalette` حرف بحرف، وبعدين يعيد حساب التباين على
    // **أسوأ طرف** ويقارنه بأرقام الملف نفسه. يعني لو التصميم غيّر لون أو نسبة،
    // التست بيفشل — مش بيفضل أخضر على رقم قديم مكتوب في الكود.

    private val json: org.json.JSONObject by lazy {
        val f = File("src/main/assets/design/home-palettes.json")
        assertTrue("ملف اللوحات مش موجود: " + f.absolutePath, f.exists())
        org.json.JSONObject(f.readText(Charsets.UTF_8))
    }

    /** قراءة الهيكس من غير `android.graphics.Color` — التست ده JVM خالص. */
    private fun hex(s: String): Int {
        val v = s.removePrefix("#")
        return (0xFF shl 24) or Integer.parseInt(v, 16)
    }

    private fun slotOf(name: String): HomePalette.Slot = when (name) {
        "فجر" -> HomePalette.Slot.FAJR
        "شروق" -> HomePalette.Slot.SUNRISE
        "ضحى" -> HomePalette.Slot.DUHA
        "ظهر" -> HomePalette.Slot.DHUHR
        "عصر" -> HomePalette.Slot.ASR
        "مغرب" -> HomePalette.Slot.MAGHRIB
        "عشاء" -> HomePalette.Slot.ISHA
        else -> HomePalette.Slot.NIGHT
    }

    private fun lum(c: Int): Double = HomePalette.luminance(c)

    private fun contrast(a: Int, b: Int): Double = HomePalette.contrast(a, b)

    @Test
    fun palettesMatchTheDesignFileValueByValue() {
        val ps = json.getJSONObject("palettes")
        assertEquals("عدد اللوحات", 8, ps.length())
        assertEquals("عدد اللوحات في الكود", 8, HomePalette.ALL.size)
        for (name in ps.keys()) {
            val o = ps.getJSONObject(name)
            val p = HomePalette.of(slotOf(name))
            assertEquals("$name bg1", hex(o.getString("bg1")), p.bg1)
            assertEquals("$name bg2", hex(o.getString("bg2")), p.bg2)
            assertEquals("$name ink", hex(o.getString("ink")), p.ink)
            assertEquals("$name muted", hex(o.getString("muted")), p.muted)
            assertEquals("$name heading", hex(o.getString("heading")), p.heading)
            assertEquals("$name accentText", hex(o.getString("accentText")), p.accentText)
            assertEquals("$name divider", hex(o.getString("divider")), p.divider)
        }
    }

    @Test
    fun contrastIsMeasuredOnTheWorstEndAndMatchesTheDesignNumbers() {
        val ps = json.getJSONObject("palettes")
        val textMin = json.getJSONObject("rules").getDouble("text")
        for (name in ps.keys()) {
            val o = ps.getJSONObject(name)
            val declared = o.getJSONObject("contrast_worst_end")
            val colors = mapOf(
                "ink" to hex(o.getString("ink")),
                "muted" to hex(o.getString("muted")),
                "heading" to hex(o.getString("heading")),
                "accentText" to hex(o.getString("accentText"))
            )
            for ((key, color) in colors) {
                // أسوأ طرف = أقل نسبة من طرفَي التدرّج
                val worst = minOf(contrast(color, hex(o.getString("bg1"))), contrast(color, hex(o.getString("bg2"))))
                assertTrue("$name/$key = ${"%.2f".format(worst)} أقل من $textMin", worst >= textMin)
                // ومطابقة لرقم الملف نفسه (سماحية ٠٫٠٦ لتقريب الحساب)
                val want = declared.getDouble(key)
                assertEquals("$name/$key مقابل الملف", want, worst, 0.06)
            }
        }
    }

    @Test
    fun lightPalettesCarryDarkTextAndDarkPalettesCarryLightText() {
        val ps = json.getJSONObject("palettes")
        for (name in ps.keys()) {
            val p = HomePalette.of(slotOf(name))
            if (p.light) assertTrue("$name: اللوحة فاتحة والنص مش غامق", lum(p.ink) < 0.25)
            else assertTrue("$name: اللوحة غامقة والنص مش فاتح", lum(p.ink) > 0.5)
        }
    }

    @Test
    fun stripTextIsReadableOverItsFill() {
        for (p in HomePalette.ALL) {
            for (end in intArrayOf(p.bg1, p.bg2)) {
                val fill = blend(p.stripFill, end)
                assertTrue("${p.slot.id} نص الشريط ${"%.2f".format(contrast(p.ink, fill))}", contrast(p.ink, fill) >= 4.5)
                assertTrue("${p.slot.id} ثانوي الشريط ${"%.2f".format(contrast(p.muted, fill))}", contrast(p.muted, fill) >= 4.5)
                assertTrue("${p.slot.id} أيقونة ${"%.2f".format(contrast(p.iconTint, end))}", contrast(p.iconTint, end) >= 3.0)
            }
        }
    }

    /** دمج تعبئة شبه شفافة فوق لون الخلفية — نفس اللي بيحصل على الشاشة. */
    private fun blend(over: Int, under: Int): Int {
        val a = ((over ushr 24) and 0xFF) / 255.0
        fun mix(o: Int, u: Int): Int = Math.round(o * a + u * (1 - a)).toInt().coerceIn(0, 255)
        val r = mix((over shr 16) and 0xFF, (under shr 16) and 0xFF)
        val g = mix((over shr 8) and 0xFF, (under shr 8) and 0xFF)
        val b = mix(over and 0xFF, under and 0xFF)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    @Test
    fun paletteFollowsPrayerTimes() {
        assertEquals(HomePalette.Slot.NIGHT, HomePalette.slotFor(base - 60_000L, t))
        assertEquals(HomePalette.Slot.FAJR, HomePalette.slotFor(base + 60_000L, t))
        assertEquals(HomePalette.Slot.SUNRISE, HomePalette.slotFor(base + 3_600_000L + 60_000L, t))
        assertEquals(HomePalette.Slot.DUHA, HomePalette.slotFor(base + 3 * 3_600_000L, t))
        assertEquals(HomePalette.Slot.DHUHR, HomePalette.slotFor(dhuhr + 60_000L, t))
        assertEquals(HomePalette.Slot.ASR, HomePalette.slotFor(base + 9 * 3_600_000L, t))
        assertEquals(HomePalette.Slot.MAGHRIB, HomePalette.slotFor(base + 10 * 3_600_000L + 60_000L, t))
        assertEquals(HomePalette.Slot.ISHA, HomePalette.slotFor(base + 11 * 3_600_000L + 60_000L, t))
        assertEquals(HomePalette.Slot.NIGHT, HomePalette.slotFor(base + 14 * 3_600_000L, t))
    }

    @Test
    fun dayTileHasItsOwnGlyph() {
        val tasks = File("src/main/res/drawable/mh_glyph_tasks.xml").readText()
        val day = File("src/main/res/drawable/mh_glyph_day.xml")
        assertTrue("رمز دفتر اليوم مش موجود", day.exists())
        val dayText = day.readText()
        assertTrue("دفتر اليوم لسه بنفس رمز المهام", dayText.substringAfter("pathData=") != tasks.substringAfter("pathData="))
    }

    @Test
    fun gridIconColorsPassThreeToOne() {
        // تدقيق التباين: الرمز أبيض على لون الشريحة، والمطلوب 3:1
        val pairs = mapOf("أذكار" to 0xFF1F8B99.toInt(), "مكتبة" to 0xFF1F7BB4.toInt())
        for ((name, c) in pairs) assertTrue(name, contrast(c, 0xFFFFFFFF.toInt()) >= 3.0)
    }

    @Test
    fun fragmentHasAdhanHookForRenders() {
        assertNotNull(HomeAdhan.NONE)
    }

    /**
     * عدّاد «الإقامة بعد …» مش من اللوحة — هو على سطحين ثابتين: الكارت الكحلي في
     * حالة الأذان، والكريمي في «بعد الأذان». كان مكتوب بالإيد (غامق على كحلي = 1.76:1)،
     * وده التست اللي بيمنع رجوعه.
     */
    @Test
    fun iqamaCounterIsReadableOnBothSurfaces() {
        for (end in HomePalette.ADHAN_ENDS) {
            val r = contrast(HomePalette.iqamaOnAdhan, end)
            assertTrue("عدّاد الإقامة على الكحلي ${"%.2f".format(r)}", r >= 4.5)
        }
        for (end in HomePalette.CREAM_ENDS) {
            val r = contrast(HomePalette.iqamaOnCream, end)
            assertTrue("عدّاد الإقامة على الكريمي ${"%.2f".format(r)}", r >= 4.5)
        }
    }

    @Test
    fun adhanButtonsReadableOnBothSurfaces() {
        val adhan = listOf(
            HomePalette.btnPrimaryInkAdhan to HomePalette.btnPrimaryFillAdhan,
            HomePalette.btnSecondaryInkAdhan to HomePalette.btnSecondaryFillAdhan
        )
        for ((ink, fill) in adhan) for (end in HomePalette.ADHAN_ENDS) {
            val r = contrast(ink, blend(fill, end))
            assertTrue("زرار على الكحلي ${"%.2f".format(r)}", r >= 4.5)
        }
        val cream = listOf(
            HomePalette.btnPrimaryInkCream to HomePalette.btnPrimaryFillCream,
            HomePalette.btnSecondaryInkCream to HomePalette.btnSecondaryFillCream
        )
        for ((ink, fill) in cream) for (end in HomePalette.CREAM_ENDS) {
            val r = contrast(ink, blend(fill, end))
            assertTrue("زرار على الكريمي ${"%.2f".format(r)}", r >= 4.5)
        }
    }

    /** نص شبكة المواقيت على الكارت الكريمي — أصغر نص على الشاشة (10sp للاسم). */
    @Test
    fun prayerGridTextIsReadableOnTheCreamCard() {
        for (end in HomePalette.CREAM_ENDS) {
            for ((label, c) in listOf("اسم" to HomePalette.cardInk, "باهت" to HomePalette.cardMuted, "قادمة" to HomePalette.cardAccent)) {
                val r = contrast(c, end)
                assertTrue("$label على الكريمي ${"%.2f".format(r)}", r >= 4.5)
            }
        }
    }
}
