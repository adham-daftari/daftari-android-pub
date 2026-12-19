package com.daftari.app

import android.content.Context
import com.daftari.app.ui.misc.PrefsDump
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * النسخ الاحتياطي بيكتشف كل ملفات التفضيلات، **ويمنع اللي مسموح له يطلع من الجهاز**،
 * والاستيراد بيملأ الغايب بس.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrefsDumpTest {

    private fun ctx() = RuntimeEnvironment.getApplication()

    @Test
    fun dumpsAndRestoresEveryType() {
        val app = ctx()
        app.getSharedPreferences("daftari_probe", Context.MODE_PRIVATE).edit()
            .putString("probe_s", "قيمة عربية")
            .putInt("probe_i", 7)
            .putBoolean("probe_b", true)
            .putFloat("probe_f", 0.8f)
            .putLong("probe_l", 123456789012L)
            .putStringSet("probe_ss", setOf("a", "b"))
            .commit()

        val dump = PrefsDump.dump(app)
        assertTrue("الملف لازم يكون في النسخة", dump.block.has("daftari_probe"))
        assertTrue(dump.keys >= 6)

        app.getSharedPreferences("daftari_probe", Context.MODE_PRIVATE).edit().clear().commit()
        val r = PrefsDump.restore(app, dump.block)
        assertTrue("لازم يكتب مفاتيح", r.written >= 6)

        val sp = app.getSharedPreferences("daftari_probe", Context.MODE_PRIVATE)
        assertEquals("قيمة عربية", sp.getString("probe_s", null))
        assertEquals(7, sp.getInt("probe_i", 0))
        assertTrue(sp.getBoolean("probe_b", false))
        assertEquals(0.8f, sp.getFloat("probe_f", 0f), 0.0001f)
        assertEquals(123456789012L, sp.getLong("probe_l", 0L))
        assertEquals(setOf("a", "b"), sp.getStringSet("probe_ss", emptySet()))
    }

    @Test
    fun locationNeverLeavesTheDevice() {
        val app = ctx()
        app.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit()
            .putLong("lat", 123456789L).putLong("lon", 987654321L)
            .putString("cityName", "القاهرة").putString("city_tz", "Africa/Cairo")
            .putBoolean("location_set", true)
            .putString("pdfUri", "content://secret")
            .putString("safe_key", "مسموح")
            .commit()

        val dump = PrefsDump.dump(app)
        val file = dump.block.optJSONObject("daftari") ?: JSONObject()
        for (k in listOf("lat", "lon", "cityName", "city_tz", "location_set", "pdfUri")) {
            assertFalse("$k مكانه مش ملف بيتشحن", file.has(k))
        }
        assertTrue("المفاتيح العادية بتتصدّر", file.has("safe_key"))
        assertTrue("وفي عدّاد للممنوع", dump.withheld >= 6)
    }

    @Test
    fun restoreFillsMissingOnlyAndNeverOverwrites() {
        val app = ctx()
        app.getSharedPreferences("daftari_probe2", Context.MODE_PRIVATE).edit()
            .putString("probe_in_backup", "من النسخة")
            .putString("probe_local", "القديم")
            .commit()
        val dump = PrefsDump.dump(app)

        // المستخدم غيّر القيمة بعد ما النسخة اتاخدت
        app.getSharedPreferences("daftari_probe2", Context.MODE_PRIVATE).edit()
            .putString("probe_local", "الجديد").remove("probe_gone").commit()

        val r = PrefsDump.restore(app, dump.block)
        val sp = app.getSharedPreferences("daftari_probe2", Context.MODE_PRIVATE)
        assertEquals("الموجود ما بيتغيّرش", "الجديد", sp.getString("probe_local", null))
        assertEquals("من النسخة", sp.getString("probe_in_backup", null))
        assertTrue("وفيه مفاتيح سيبتها", r.kept >= 2)
    }

    @Test
    fun authTokensAreNeverExported() {
        val app = ctx()
        app.getSharedPreferences("daftari_sync_auth", Context.MODE_PRIVATE).edit()
            .putString("access_token", "secret").commit()
        val dump = PrefsDump.dump(app)
        assertFalse("توكنات الدخول مش مكانها ملف نسخة احتياطية", dump.block.has("daftari_sync_auth"))
    }

    @Test
    fun blockIsReadFromTheBackupText() {
        val text = """{"version":1,"prefs_all":{"daftari":{"x":{"t":"i","v":3}}}}"""
        val block = PrefsDump.blockOf(text)
        assertTrue(block != null && block.has("daftari"))
        assertTrue("ملف مش JSON ما بيرميش استثناء", PrefsDump.blockOf("not json") == null)
    }
}
