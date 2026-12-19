package com.daftari.app

import com.daftari.app.library.Adhkar2
import com.daftari.app.library.AyahBreaks
import com.daftari.app.library.ReaderMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** كل آية تبدأ على سطر، والكلمات ما بتتغيّرش — والأسطر المضافة هي الفرق الوحيد. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-w320dp-h760dp-xxhdpi")
class AyahBreaksTest {

    @Test
    fun everyAyahStartsOnItsOwnLine() {
        val ctx = RuntimeEnvironment.getApplication()
        var checked = 0
        for (g in Adhkar2.groups(ctx)) for (e in g.entries) {
            val shown = e.displayText
            val marks = ReaderMark.marks(shown)
            if (marks.isEmpty()) continue
            val (out, ranges) = AyahBreaks.apply(shown, marks)
            assertEquals("كلمات اتغيّرت في " + e.id,
                shown.split(Regex("\\s+")).filter { it.isNotEmpty() },
                out.split(Regex("\\s+")).filter { it.isNotEmpty() })
            assertEquals("عدد النطاقات اتغيّر", marks.size, ranges.size)
            for (r in ranges) {
                assertTrue("آية مش على بداية سطر في " + e.id, r.first == 0 || out[r.first - 1] == '\n')
                assertTrue("نطاق بره النص", r.last < out.length)
            }
            checked++
        }
        assertTrue("مفيش مدخل فيه آيات", checked > 0)
        println("AYAH_ENTRIES_CHECKED=" + checked)
    }
}
