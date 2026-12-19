package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.ReminderSound
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** اختبارات 3.5: مقاطع OpenDua مطابقة نصًا للعبارات، وبلا صوت مسجَّل لما لا مقطع له، والإسناد ظاهر */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class Data35Test {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private fun norm(s: String) = s.replace(Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]"), "")
        .replace(Regex("[أإآٱ]"), "ا").replace("ى", "ي").replace("ة", "ه").replace(Regex("[^\\u0621-\\u064A]+"), " ").trim()

    @Test fun clipsMatchPhraseTextExactly() {
        val j = JSONObject(File("src/main/assets/opendua/sources.json").readText())
        assertEquals("Recitation by Muhammad Jumah for OpenDua.", j.getString("credit")); assertEquals("CC BY 4.0", j.getString("licence"))
        val clips = j.getJSONArray("clips"); val phrases = ReminderSound.phrases(ctx).associateBy { it.id }
        assertEquals(ReminderSound.OPENDUA.size, clips.length())
        for (i in 0 until clips.length()) { val c = clips.getJSONObject(i); val id = c.getString("id")
            assertTrue(id in ReminderSound.OPENDUA)
            assertEquals(id, norm(phrases[id]!!.text), norm(c.getString("text_in_opendua")))
            val f = File("src/main/assets/opendua/$id.mp3"); assertTrue(id + " small", f.length() > 10_000)
            val h = f.readBytes().copyOf(3); assertTrue(id + " not mp3", (h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte()) || h[0] == 0xFF.toByte()) }
    }
    @Test fun noRecordedVoiceWithoutMatchingClip() {
        val p = Prefs(ctx)
        // القاعدة: النوع اللي مالوش مقطع OpenDua مطابق ولا مدخل في مكتبة الأصوات (for_kinds) يفضل بلا صوت.
        // الأنواع اللي ليها مدخل في المكتبة (زي salawat/jumuah/fast) بترجع ملف حقيقي.
        val mapped = HashSet<String>()
        try {
            val arr = org.json.JSONObject(ctx.assets.open("sounds/sounds.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                .getJSONArray("sounds")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val fk = o.optJSONArray("for_kinds")
                if (fk != null) for (j in 0 until fk.length()) mapped.add(fk.getString(j))
                o.optString("for_kind").takeIf { it.isNotBlank() }?.let { mapped.add(it) }
            }
        } catch (e: Throwable) { }
        for (id in listOf("p2", "p5", "p9", "p11", "p12", "salawat", "dhikr", "jumuah", "fast")) {
            if (id in mapped) assertNotNull(id, ReminderSound.fileFor(ctx, id)) else assertNull(id, ReminderSound.fileFor(ctx, id))
        }
        for (id in ReminderSound.OPENDUA) { val f = ReminderSound.fileFor(ctx, id); assertNotNull(id, f); assertTrue(f!!.length() > 10_000) }
        assertNotNull(ReminderSound.fileFor(ctx, "pre")); assertNotNull(ReminderSound.fileFor(ctx, "iqama"))
        assertFalse(ReminderSound.alafasyOn(p))
    }
    @Test fun attributionText() {
        assertTrue(ReminderSound.CREDIT_LINE.contains("Recitation by Muhammad Jumah for OpenDua."))
        assertTrue(ReminderSound.CREDIT_LINE.contains("CC BY 4.0")); assertTrue(ReminderSound.CREDIT_LINE.contains("https://opendua.org/licence/audio"))
    }
}
