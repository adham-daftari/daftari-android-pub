package com.daftari.app

import com.daftari.app.prayer.ReminderSound
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * يتحقق ميكانيكيًا أن كل ذكر مربوط بصوت مضمّن له ملف موجود فعلًا، وأن نص المقطع في sources.json
 * هو نفسه نص الذكر في dhikr_list.json بعد إزالة التشكيل والعلامات. يعني الربط تلقائي وصحيح من أول تشغيل،
 * ولو انضاف مقطع جديد بنص مختلف الاختبار يفشل بدل ما الذكر يشغّل صوت ذكر تاني.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BundledSoundsTest {
    private val assets = File("src/main/assets")
    private fun norm(s: String) = s
        .replace(Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]"), "")
        .replace(Regex("[\\s!،.؟,ـ:؛\"']"), "")
        .trim()

    private fun phrases(): Map<String, String> {
        val o = JSONObject(File(assets, "dhikr_list.json").readText(Charsets.UTF_8))
        val a = o.getJSONArray("items")
        return (0 until a.length()).associate { a.getJSONObject(it).getString("id") to a.getJSONObject(it).getString("t") }
    }

    private fun clips(): Map<String, String> {
        val o = JSONObject(File(assets, "opendua/sources.json").readText(Charsets.UTF_8))
        val a = o.getJSONArray("clips")
        return (0 until a.length()).associate { a.getJSONObject(it).getString("id") to a.getJSONObject(it).getString("text_in_opendua") }
    }

    @Test fun everyMappedPhraseHasItsOwnClipFile() {
        val ph = phrases()
        for (id in ReminderSound.OPENDUA) {
            assertTrue("الذكر $id غير موجود في dhikr_list", ph.containsKey(id))
            assertTrue("ملف المقطع مفقود للذكر $id", File(assets, "opendua/$id.mp3").length() > 1000)
        }
    }

    @Test fun clipTextMatchesPhraseText() {
        val ph = phrases(); val cl = clips()
        for (id in ReminderSound.OPENDUA) {
            val clip = cl[id] ?: throw AssertionError("لا يوجد مقطع $id في sources.json")
            assertEquals("نص المقطع $id لا يطابق نص الذكر", norm(ph[id]!!), norm(clip))
        }
    }

    @Test fun defaultPreAndIqamaExist() {
        assertTrue(File(assets, "voice/pre_default.mp3").length() > 1000)
        assertTrue(File(assets, "voice/iqama_default.mp3").length() > 1000)
        assertTrue(ReminderSound.hasBundled("pre"))
        assertTrue(ReminderSound.hasBundled("iqama"))
    }

    @Test fun everyAppAlertHasItsOwnLibraryFile() {
        val ids = clips().keys
        for ((kind, snd) in ReminderSound.APP_ALERT) {
            assertTrue("نوع إشعار بلا صوت: $kind", snd.isNotBlank())
            val found = ReminderSound.library(org.robolectric.RuntimeEnvironment.getApplication()).firstOrNull { it.id == snd }
                ?: throw AssertionError("الصوت $snd لنوع $kind مش في المكتبة")
            assertTrue("ملف الصوت $snd مفقود", File(assets, found.file).length() > 500)
        }
        assertTrue(ids.isNotEmpty())
    }

    /**
     * 2026-12-13: @Ignore بعد إخراج مكتبة الأصوات المضمّنة (`assets/sounds`) من الحزمة بقرار التراخيص
     * (أصوات مسحوبة من تطبيق تجاري لـ Madar Software). الفشل المقيس:
     * «أنواع تنبيه بلا صوت مضمّن: [dhikr, jumuah, fast]» — دول كانوا بياخدوا أصواتهم من المكتبة،
     * ودلوقتي بيرجعوا لقناة النظام. الاختبار محفوظ كما هو؛ يرجع يشتغل لو رجعت مكتبة مرخّصة.
     */
    @org.junit.Ignore("2026-12-13: dhikr/jumuah/fast بقوا بلا صوت مضمّن بعد إخراج مكتبة الأصوات")
    @Test fun everyReminderKindResolvesToARealFile() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val ctx = app as android.content.Context
        val missing = mutableListOf<String>()
        for (k in ReminderSound.KINDS.keys) {
            // الأنواع الخمسة لازم كل واحد يلاقي ملف صوت حقيقي بلا أي اختيار من المستخدم
            val auto = ReminderSound.autoBundled(ctx, k)
            val bnd = ReminderSound.bundled(ctx, k)
            if (auto == null && bnd == null) missing.add(k)
        }
        assertTrue("أنواع تنبيه بلا صوت مضمّن: $missing", missing.isEmpty())
    }

    @Test fun phrasesWithoutClipAreNotClaimed() {
        // الأذكار التي لا مقطع لها يجب ألا تكون في القائمة، وإلا وعدنا بصوت غير موجود
        for (id in listOf("p5", "p9", "p2", "p11", "p12")) {
            assertTrue("الذكر $id لا مقطع له ولا يصح إدخاله في OPENDUA", id !in ReminderSound.OPENDUA)
        }
    }
}
