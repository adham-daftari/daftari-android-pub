package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.quran.AyahSheet
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 2026-12-13: إثبات إن تفسير الآية بيقرا من `tafsir3/muyassar.json` (نسخة QuranEnc المتحقَّقة)
 * مش من `mu/` اللي خرج من الحزمة بقرار التراخيص.
 *
 * الدليل مش «غيّرت السطر»: (١) مجلد `mu/` مش موجود في الأصول أصلًا، و(٢) النص اللي بيرجعه
 * `AyahSheet.muyassar` مطابق حرفيًا لفقرات نفس الآية في `tafsir3`. لو الكود رجع لـ`mu/`
 * الاختبار الأول يفشل، ولو رجع لنص تاني الاختبار التاني يفشل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class TafsirSourceTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Test fun theOldFolderIsGoneFromTheBundle() {
        val list = ctx().assets.list("mu")
        assertTrue("لسه فيه مجلد mu في الأصول: " + (list?.toList() ?: emptyList<String>()), list == null || list.isEmpty())
    }

    @Test fun theAyahSheetReadsTheVerifiedCopy() {
        val c = ctx()
        val js = JSONObject(c.assets.open("tafsir3/muyassar.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val ayahs = js.getJSONObject("ayahs")
        val keys = listOf("1:1", "2:255", "55:37", "112:1")
        for (k in keys) {
            val rec = ayahs.getJSONObject(k)
            val pars = rec.getJSONArray("paragraphs")
            val expected = (0 until pars.length()).map { pars.getString(it) }
                .filter { it.isNotBlank() }.joinToString("\n\n")
            val sura = k.substringBefore(':').toInt()
            val ayah = k.substringAfter(':').toInt()
            val got = AyahSheet.muyassar(c, sura, ayah)
            assertEquals("النص الراجع لقارئ الآية مش من tafsir3 عند $k", expected, got)
        }
        // كل آية من ٦٢٣٦ لها مدخل في النسخة المشحونة
        var n = 0
        val it = ayahs.keys()
        while (it.hasNext()) { it.next(); n++ }
        assertEquals(6236, n)
    }
}
