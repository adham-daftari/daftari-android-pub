package com.daftari.app

import com.daftari.app.library.Credits
import com.daftari.app.ui.design.Bidi
import com.daftari.app.ui.design.LicenceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * الـreflow بيغيّر مسافات وأسطر بس — **ولا كلمة تتغير ولا تنقص**.
 * دي المقارنة اللي بتخلي إعادة التلف مسموحة في نص رخصة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-w320dp-h760dp-xxhdpi")
class LicenceReflowTest {

    @Test
    fun mitTextWordsUnchangedAfterReflow() {
        val ctx = RuntimeEnvironment.getApplication()
        val json = ctx.assets.open("credits.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        // نصوص كل المصادر اللي فيها كلمة Permission (نص MIT) — من السجل نفسه، مش مكتوبة هنا.
        val sources = Regex("\"notice_ar\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            .findAll(json).map { it.groupValues[1] }.toList()
        var checked = 0
        for (raw in sources) {
            val text = unescape(raw)
            if (!text.contains("Permission is hereby granted")) continue
            val before = LicenceText.words(text)
            val after = LicenceText.words(LicenceText.reflow(text))
            assertEquals("عدد الكلمات اتغيّر بعد الـreflow", before.size, after.size)
            assertEquals("كلمة اتغيّرت بعد الـreflow", before, after)
            // ومفيش سطر جديد جوّه الفقرة: الأسطر بقت مسافات
            val reflowed = LicenceText.reflow(text)
            assertTrue("لسه فيه قطع سطر جوّه فقرة", !reflowed.contains("\n") || reflowed.contains("\n\n"))
            assertTrue("الـreflow مش لاتيني", Bidi.isLatinBlock(reflowed))
            checked++
        }
        assertTrue("مالقيتش نص MIT في السجل", checked > 0)
        println("MIT_BLOCKS_CHECKED=" + checked)
        File("/tmp/reflow-check.txt").writeText("checked=" + checked)
    }

    private fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    'u' -> { sb.append(s.substring(i + 2, i + 6).toInt(16).toChar()); i += 6 }
                    else -> { sb.append(c); i++ }
                }
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }
}
