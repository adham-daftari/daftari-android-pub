package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.ReciteAlign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * قياس دقة محاذاة التسميع على نص حقيقي من قاعدة المصحف.
 *
 * **الطريقة:** بناخد آيات سور قصيرة من `assets/quran.db`، وبنعمل فيها غلطة معروفة واحدة
 * (حذف كلمة · تكرار كلمة · استبدال كلمة بكلمة تانية من نفس الآية · قلب كلمتين)،
 * وبنسأل المحاذاة: «فين الغلطة؟». النجاح = إن الموضع اللي رجّعته المحاذاة هو الموضع اللي
 * اتغيّر فعلًا، أو إن الغلطة اتسجّلت في الموضع ده (ناقصة/متبدّلة/زيادة عنده).
 *
 * **مهم:** ده قياس لطبقة المحاذاة بس، بافتراض إن النص اللي وصلها مطابق للمنطوق.
 * **دقة تحويل الصوت لنص مش مقيسة هنا** لأن مفيش نموذج ولا جهاز في البيئة دي.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReciteAlignAccuracyTest {

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun ayahs(sura: Int) = QuranDb.ayahs(ctx, sura)

    private data class Case(val kind: String, val sura: Int, val ayah: Int, val target: Int, val hit: Boolean)

    private fun runCase(sura: Int, ayah: Int, words: List<String>, kind: String, heard: List<String>, target: Int): Case {
        val r = ReciteAlign.align(words.joinToString(" "), heard.joinToString(" "))
        val marked = r.marks.filter { it.status != ReciteAlign.Status.OK }.map { it.index }
        val extraAt = r.extra.map { it.first }
        // الغلطة «اتلقطت» لو الموضع المستهدف جه في العلامات أو جنبه (ناقصة عند i أو زيادة عند i/i+1).
        val hit = marked.any { kotlin.math.abs(it - target) <= 1 } || extraAt.any { kotlin.math.abs(it - target) <= 1 }
        return Case(kind, sura, ayah, target, hit)
    }

    @Test
    fun alignerLocalisesEachInjectedMistake() {
        val surahs = intArrayOf(1, 103, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114)
        val cases = ArrayList<Case>()

        for (sura in surahs) {
            for ((ayahNo, text) in ayahs(sura)) {
                val w = ReciteAlign.words(text)
                if (w.size < 3) continue
                val mid = w.size / 2

                // ١) حذف كلمة
                cases.add(runCase(sura, ayahNo, w, "حذف", w.filterIndexed { i, _ -> i != mid }, mid))

                // ٢) تكرار كلمة
                cases.add(runCase(sura, ayahNo, w, "تكرار",
                    w.subList(0, mid) + listOf(w[mid], w[mid]) + w.subList(mid + 1, w.size), mid))

                // ٣) استبدال كلمة بكلمة تانية من نفس الآية (أول كلمة مختلفة)
                val other = w.indexOfFirst { it != w[mid] }
                if (other >= 0) {
                    val replaced = w.toMutableList().also { it[mid] = w[other] }
                    cases.add(runCase(sura, ayahNo, w, "استبدال", replaced, mid))
                }

                // ٤) قلب كلمتين متجاورتين
                if (w.size >= 4 && mid + 1 < w.size) {
                    val swapped = w.toMutableList()
                    val t = swapped[mid]; swapped[mid] = swapped[mid + 1]; swapped[mid + 1] = t
                    cases.add(runCase(sura, ayahNo, w, "قلب", swapped, mid))
                }
            }
        }

        val total = cases.size
        val hits = cases.count { it.hit }
        val byKind = cases.groupBy { it.kind }.mapValues { (_, v) -> "${v.count { it.hit }}/${v.size}" }

        println("RECITE_ALIGN total=$hits/$total byKind=$byKind")

        assertTrue("مفيش حالات كفاية للقياس", total >= 20)
        // العتبة متسجّلة كقياس مش كطموح: أقل من ٨٠٪ يعني المحاذاة مش صالحة للتسميع.
        assertTrue("دقة المحاذاة $hits/$total أقل من العتبة", hits.toDouble() / total >= 0.8)
    }


    /**
     * قياس أصعب: أكتر من غلطة في نفس الآية، واستبدال بكلمة من نفس السورة (تشابه أعلى من
     * كلمة عشوائية)، وكمان **إنذارات كاذبة**: نص سليم من غير غلطات المفروض ما يتسجّلش فيه ولا غلطة.
     */
    @Test
    fun harderCasesAndFalseAlarms() {
        val surahs = intArrayOf(1, 103, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114)
        var twoTotal = 0; var twoHit = 0
        var vocabTotal = 0; var vocabHit = 0
        var cleanTotal = 0; var cleanFalse = 0

        for (sura in surahs) {
            val all = ayahs(sura)
            val vocab = all.flatMap { ReciteAlign.words(it.second) }.distinct()
            for ((ayahNo, text) in all) {
                val w = ReciteAlign.words(text)
                if (w.size < 5) continue

                // (أ) غلطتين مع بعض: حذف في التلت الأول + تكرار في التلت الأخير
                val a = w.size / 3
                val b = (w.size * 2) / 3
                val two = ArrayList<String>()
                for ((i, word) in w.withIndex()) {
                    if (i == a) continue                       // محذوفة
                    two.add(word)
                    if (i == b) two.add(word)                  // مكرّرة
                }
                val r2 = ReciteAlign.align(text, two.joinToString(" "))
                val marked2 = r2.marks.filter { it.status != ReciteAlign.Status.OK }.map { it.index }.toMutableList()
                marked2.addAll(r2.extra.map { it.first })
                twoTotal++
                if (marked2.any { kotlin.math.abs(it - a) <= 1 } && marked2.any { kotlin.math.abs(it - b) <= 1 }) twoHit++

                // (ب) استبدال بكلمة من نفس السورة
                val mid = w.size / 2
                val cand = vocab.firstOrNull { it != w[mid] && kotlin.math.abs(it.length - w[mid].length) <= 2 }
                if (cand != null) {
                    val swapped = w.toMutableList().also { it[mid] = cand }
                    val r = ReciteAlign.align(text, swapped.joinToString(" "))
                    val marked = r.marks.filter { it.status != ReciteAlign.Status.OK }.map { it.index }.toMutableList()
                    marked.addAll(r.extra.map { it.first })
                    vocabTotal++
                    if (marked.any { kotlin.math.abs(it - mid) <= 1 }) vocabHit++
                }

                // (ج) إنذار كاذب: نفس الآية بلا تغيير
                val rc = ReciteAlign.align(text, w.joinToString(" "))
                cleanTotal++
                if (rc.mistakes != 0) cleanFalse++
            }
        }
        println("RECITE_ALIGN_HARD two=$twoHit/$twoTotal vocab=$vocabHit/$vocabTotal falseAlarms=$cleanFalse/$cleanTotal")
        assertTrue("مفيش حالات كفاية", twoTotal >= 10 && vocabTotal >= 10 && cleanTotal >= 10)
        assertTrue("إنذارات كاذبة على نص سليم: $cleanFalse من $cleanTotal", cleanFalse == 0)
    }


    /**
     * **اللي المحاذاة مابتشوفهوش** — مسجّل كسلوك مقيس، مش كوعد.
     */
    /** الثقة النصية: نص سليم كله ثقة ١، والكلمة المتبدّلة ثقتها أقل. */
    @Test
    fun confidenceIsOneOnCleanTextAndLowerOnSubstitution() {
        val text = ayahs(112).first().second
        val w = ReciteAlign.words(text)
        val clean = ReciteAlign.align(text, text)
        assertTrue("الثقة مش ١ على نص سليم", clean.marks.all { it.confidence == 1.0 })
        assertTrue("الشك اشتغل على نص سليم", ReciteAlign.doubts(clean).isEmpty())
        val mid = w.size / 2
        val other = w.first { it != w[mid] }
        val heard = w.toMutableList().also { it[mid] = other }.joinToString(" ")
        val r = ReciteAlign.align(text, heard)
        assertTrue("الكلمة المتبدّلة مش داخلة في الشك", ReciteAlign.doubts(r).any { it.index == mid })
    }

    @Test
    fun documentedMisses() {
        val text = ayahs(112).first().second
        val w = ReciteAlign.words(text)

        val bare = w.joinToString(" ")
        assertEquals(0, ReciteAlign.align(text, bare).mistakes)

        if (w.size >= 6) {
            val half = w.take(w.size / 2)
            val r = ReciteAlign.align(text, half.joinToString(" "))
            val missingIdx = r.marks.filter { it.status == ReciteAlign.Status.MISSING }.map { it.index }
            assertTrue("الوقف في النص ما اتسجّلش", missingIdx.isNotEmpty())
            assertTrue("الوقف اتسجّل في المكان الغلط", missingIdx.min() >= w.size / 2 - 1)
        }

        if (w.size >= 3) {
            val heard = ArrayList<String>()
            for ((i, word) in w.withIndex()) { heard.add(word); if (i == 1) { heard.add(word); heard.add(word) } }
            val r = ReciteAlign.align(text, heard.joinToString(" "))
            assertTrue("التكرار الزيادة ما اتسجّلش", r.extra.isNotEmpty())
        }

        val reversed = w.reversed().joinToString(" ")
        assertTrue("الآية بالعكس عدّت سليمة", ReciteAlign.align(text, reversed).mistakes > 0)
    }

    @Test
    fun cleanRecitationHasNoMistakes() {
        val text = ayahs(112).first().second
        val r = ReciteAlign.align(text, text)
        assertEquals(0, r.mistakes)
        assertTrue(r.okCount > 0)
    }

    @Test
    fun tashkeelAndLetterVariantsDoNotCountAsMistakes() {
        // نفس الكلمة برسم مختلف (تشكيل/همزات/تاء مربوطة) لازم تعدّي: المحاذاة على الحروف.
        val r = ReciteAlign.align("قَالَ رَبِّ الْعَالَمِينَ", "قال رب العالمين")
        assertEquals(0, r.mistakes)
    }
}
