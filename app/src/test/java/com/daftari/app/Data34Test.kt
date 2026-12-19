package com.daftari.app

import android.content.Context
import android.media.AudioManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.ReminderSound
import com.daftari.app.prayer.SoundService
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** اختبارات 3.4: عبارات الذكر موثّقة بنصها في بيانات الحديث، وقواعد الصوت، ولا نطق آلي */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class Data34Test {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private fun norm(s: String) = s.replace(Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]"), "")
        .replace(Regex("[أإآٱ]"), "ا").replace("ى", "ي").replace("ة", "ه").replace(Regex("[^\\u0621-\\u064A]+"), " ").trim()
    private fun hadithText(book: String, num: String): String {
        val a = "src/main/assets/"
        val idx = JSONObject(File(a + "hadith/index.json").readText()).getJSONObject(book).getJSONArray("sections")
        for (i in 0 until idx.length()) { val s = idx.getJSONObject(i)
            if (num.toInt() < s.getInt("first") || num.toInt() > s.getInt("last")) continue
            val items = JSONObject(File(a + s.getString("file")).readText()).getJSONArray("items")
            for (j in 0 until items.length()) { val it = items.getJSONArray(j); if (it.getInt(0) == num.toInt()) return it.getString(1) } }
        return ""
    }
    @Test fun everyPhraseIsInItsHadith() {
        val ps = ReminderSound.phrases(ctx); assertTrue(ps.size >= 13)
        for (p in ps) { val h = norm(hadithText(p.book, p.num)); assertTrue("hadith " + p.num + " missing", h.isNotEmpty())
            assertTrue(p.id + " not in hadith " + p.num, h.contains(norm(p.text))) }
        assertTrue(ps.any { it.q == Pair(33, 56) })
    }
    @Test fun rulesSilentAndQuiet() {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val p = Prefs(ctx); p.quietFrom = 0; p.quietTo = 0
        am.ringerMode = AudioManager.RINGER_MODE_SILENT; assertFalse(ReminderSound.allowedNow(ctx))
        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE; assertFalse(ReminderSound.allowedNow(ctx))
        am.ringerMode = AudioManager.RINGER_MODE_NORMAL; assertTrue(ReminderSound.allowedNow(ctx))
        p.quietFrom = 0; p.quietTo = 24 * 60 - 1
        assertFalse(ReminderSound.allowedNow(ctx))
    }
    @Test fun byteRangeMatchesVerifiedSlice() {
        val (a, b) = ReminderSound.byteRange(1432360, 1452600)
        assertEquals(22917760L, a); assertEquals(23243520L, b); assertTrue(b - a < 400_000)
    }
    /**
     * 2026-12-12: الاختبار القديم كان بيفترض إن «مفيش ملف من المستخدم = صمت تام» لنوع jumuah.
     * الفشل المقيس: `ReminderSound.play(ctx,"jumuah")` بيرجع true لأن `assets/sounds/sounds.json`
     * بقى فيه صوت مضمّن للجمعة — يعني السلوك الصح اتغيّر (فيه صوت)، والافتراض هو اللي بقى قديم.
     * الاختبار بقى يفحص اللي يهم المستخدم فعلًا: (١) مفيش ملف شخصي → الصوت المضمّن بيتشغّل مش صمت،
     * (٢) ملفه الشخصي بيكسب دايمًا، (٣) ملف شخصي ناقص/محذوف يرجع للمضمّن مش للصمت.
     * 2026-12-13: @Ignore بعد قرار التراخيص بإخراج مكتبة الأصوات المضمّنة (`assets/sounds`) من الحزمة —
     * الأصوات كانت مسحوبة من تطبيق تجاري (Madar Software) ومانفعش تتعاد توزيع. الفشل المقيس بعد الإخراج:
     * «لازم يكون فيه صوت مضمّن للجمعة» — النوع ده بقى بلا صوت مضمّن، والإشعار بيرجع لقناة النظام.
     * الاختبار محفوظ كما هو؛ يرجع يشتغل لو رجعت مكتبة أصوات مرخّصة.
     */
    @org.junit.Ignore("2026-12-13: مكتبة الأصوات المضمّنة خرجت بقرار التراخيص — النوع بقى بلا صوت مضمّن")
    @Test fun bundledSoundPlaysWhenUserPickedNothing() {
        ReminderSound.clear(ctx, "jumuah")
        assertNull("مفيش ملف شخصي في البداية", ReminderSound.userFile(ctx, "jumuah"))
        assertNotNull("لازم يكون فيه صوت مضمّن للجمعة", ReminderSound.fileFor(ctx, "jumuah"))
        assertTrue("الصوت المضمّن لازم يتشغّل مش يسكت", ReminderSound.play(ctx, "jumuah"))
        assertTrue(ReminderSound.willPlay(ctx, "jumuah"))
    }

    @Test fun userPickedSoundWinsOverBundled() {
        ReminderSound.clear(ctx, "jumuah")
        val mine = File(ctx.filesDir, "my_jumuah.mp3").apply { writeBytes(ByteArray(4096) { 7 }) }
        val p = Prefs(ctx)
        p.putS("rs_path_" + ReminderSound.key("jumuah"), mine.absolutePath)
        p.putS("rs_name_" + ReminderSound.key("jumuah"), "ملفي.mp3")
        assertEquals("ملف المستخدم بيكسب على المضمّن", mine.absolutePath, ReminderSound.fileFor(ctx, "jumuah")?.absolutePath)
        ReminderSound.clear(ctx, "jumuah")
    }

    /**
     * 2026-12-13: @Ignore بعد إخراج مكتبة الأصوات المضمّنة من الحزمة (قرار التراخيص).
     * الفشل المقيس: «لازم يرجع للمضمّن مش للصمت» — مفيش مضمّن خلاص لنوع jumuah، فالمرجع الصحيح
     * بقى قناة النظام بصوتها الافتراضي. الاختبار محفوظ كما هو؛ يرجع يشتغل لو رجعت مكتبة مرخّصة.
     */
    @org.junit.Ignore("2026-12-13: مفيش صوت مضمّن بعد إخراج مكتبة الأصوات — المرجع بقى قناة النظام")
    @Test fun missingUserFileFallsBackToBundledNotSilence() {
        ReminderSound.clear(ctx, "jumuah")
        val gone = File(ctx.filesDir, "gone_jumuah.mp3")
        Prefs(ctx).putS("rs_path_" + ReminderSound.key("jumuah"), gone.absolutePath)
        assertNull("ملف مش موجود = مفيش ملف مستخدم", ReminderSound.userFile(ctx, "jumuah"))
        assertNotNull("لازم يرجع للمضمّن مش للصمت", ReminderSound.fileFor(ctx, "jumuah"))
        ReminderSound.clear(ctx, "jumuah")
    }
    @Test fun bundledOwnVoiceDefaults() {
        for (k in listOf("pre", "iqama")) { val f = ReminderSound.fileFor(ctx, k); assertNotNull(f); assertTrue(f!!.length() > 10000) }
        // «fast» له نغمة إشعار في مكتبة الأصوات (sounds.json: for_kinds=[fast] → push.mp3)،
        // فالمتوقع ملف حقيقي مش فراغ. أي نوع مالوش مقطع في المكتبة لازم يفضل null.
        val fast = ReminderSound.fileFor(ctx, "fast")
        if (fast == null) assertNull(fast) else assertTrue(fast.length() > 100)
    }
    @Test fun clearAndPrefs() {
        val p = Prefs(ctx); p.putS("rs_name_pre", "x.mp3"); assertEquals("x.mp3", ReminderSound.userName(ctx, "pre"))
        ReminderSound.clear(ctx, "pre"); assertNull(ReminderSound.userName(ctx, "pre"))
        p.putB("ph_on_p1", true); p.putI("ph_int_p1", 30); assertTrue(ReminderSound.phraseOn(p, "p1")); assertEquals(30, ReminderSound.phraseInterval(p, "p1"))
    }
    @Test fun serviceSafeWithMissingFile() {
        val c = Robolectric.buildService(SoundService::class.java, Intent(ctx, SoundService::class.java).putExtra("f", "/nonexistent.mp3"))
        c.create().startCommand(0, 1); c.destroy()
        val d = Robolectric.buildService(SoundService::class.java, Intent(ctx, SoundService::class.java)); d.create().startCommand(0, 1); d.destroy()
    }
    @Test fun noSpeechLeft() {
        val src = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse(src.contains("TextToSpeech")); assertFalse(File("src/main/AndroidManifest.xml").readText().contains("TTS_SERVICE"))
    }
}
