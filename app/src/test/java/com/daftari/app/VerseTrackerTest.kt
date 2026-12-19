package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.ReciteAlign
import com.daftari.app.quran.VerseTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * قياس تتبّع الآيات عند **معدّل غلط ٢٢.١٪** — الرقم اللي اتقاس على تسجيل المالك
 * (البقرة ٢١–٢٤: ٦٨ كلمة، ١٥ غلطة).
 *
 * **الطريقة:** آيات سور من قاعدة المصحف، والنص المسموع بيتخرّب بشكل **حتمي** بنسبة ~٢٢٪:
 * كلمة من كل ٥ بتتبدّل بكلمة تانية من نفس المقطع، وكلمة من كل ١٠ بتتشال خالص. بعدها بنسأل:
 *  · الآيات اللي اتسمعت فعلًا — هل التتبّع قال إنها مسموعة (مفيش إنذار كاذب)؟
 *  · لو آية كاملة اتشالت — هل التتبّع بيقول إنها ناقصة؟
 *
 * **مش** قياس على التسجيلين نفسيهما — التسجيلات مش في البيئة دي. ده قياس للمتتبّع
 * عند نفس معدّل الغلط.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerseTrackerTest {

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** خرّب كلمة من كل [every]، بشكل حتمي: تبديل، وكلمة من كل ضعف العدد بتتشال. */
    private fun corrupt(words: List<String>, every: Int, vocab: List<String>): List<String> {
        val out = ArrayList<String>(words.size)
        var k = 0
        for (w in words) {
            k++
            if (k % every == 0) {
                if (k % (every * 2) == 0) continue                    // بتتشال
                val other = vocab.getOrNull((k * 7) % vocab.size) ?: w
                out.add(other)                                        // بتتبدّل
            } else out.add(w)
        }
        return out
    }

    private val surahs = intArrayOf(112, 113, 114, 108, 110, 103, 105, 106, 107, 109)

    @Test
    fun verseTrackingSurvivesTheMeasuredWordErrorRate() {
        var total = 0; var noFalseAlarm = 0
        for (sura in surahs) {
            val ayahs = QuranDb.ayahs(ctx, sura)
            val vocab = ayahs.flatMap { ReciteAlign.words(it.second) }
            if (vocab.size < 8) continue
            val allWords = ayahs.flatMap { ReciteAlign.words(it.second) }
            val heard = corrupt(allWords, 5, vocab).joinToString(" ")
            val t = VerseTracker.track(ayahs, heard)
            total++
            if (t.missing().isEmpty()) noFalseAlarm++
        }
        println("VERSE_TRACK cleanNoFalseAlarm=$noFalseAlarm/$total")
        assertTrue("مفيش حالات كفاية", total >= 6)
        assertTrue("إنذارات كاذبة على تسميع سليم: $noFalseAlarm/$total", noFalseAlarm.toDouble() / total >= 0.8)
    }

    @Test
    fun aWholeDroppedAyahIsCaught() {
        var total = 0; var caught = 0
        for (sura in surahs) {
            val ayahs = QuranDb.ayahs(ctx, sura)
            if (ayahs.size < 3) continue
            val vocab = ayahs.flatMap { ReciteAlign.words(it.second) }
            if (vocab.size < 8) continue
            val dropAt = ayahs.size / 2
            val kept = ayahs.filterIndexed { i, _ -> i != dropAt }
            val heard = corrupt(kept.flatMap { ReciteAlign.words(it.second) }, 5, vocab).joinToString(" ")
            val t = VerseTracker.track(ayahs, heard)
            total++
            if (t.missing().any { it.ayah == ayahs[dropAt].first }) caught++
        }
        println("VERSE_TRACK droppedAyahCaught=$caught/$total")
        assertTrue("مفيش حالات كفاية", total >= 6)
        assertTrue("آية كاملة اتشالت ومااتلقطتش: $caught/$total", caught.toDouble() / total >= 0.8)
    }

    @Test
    fun cleanTranscriptHasNoMissingAyahs() {
        val ayahs = QuranDb.ayahs(ctx, 112)
        val t = VerseTracker.track(ayahs, ayahs.joinToString(" ") { it.second })
        assertTrue(t.clean)
        assertEquals(ayahs.size, t.heard().size)
    }
}
