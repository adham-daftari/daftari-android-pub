package com.daftari.app

import com.daftari.app.quran.ReciteAlign
import com.daftari.app.tasmee.TasmeeDetector
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

/**
 * قياس **حكم التطبيق** على نصوص تسجيلات حقيقية — من غير صوت ومن غير محرك.
 *
 * الملف: JSONL، سطر لكل تسجيل. المفاتيح: `id` · `reciter` · `expected` (مصفوفة كلمات) ·
 * `heard` (مصفوفة كلمات) · `skips` (مصفوفة كائنات فيها `position` **1-based**).
 * المسار من `-Dtasmee.transcripts`، وإلا `app/src/test/resources/tasmee-transcripts.jsonl`
 * أو `src/test/resources/...`. لو الملف مش موجود التست بيتخطّى مش بيفشل.
 *
 * **اللي الملف ده يقدر يقيسه واللي ما يقدرش:**
 * - يقدر: **الإنذارات الكاذبة** — `heard` هو نص المحرك للتلاوة الصح، فأي `SKIP` على كلمة
 *   المحرك طلّعها زي ما هي = اتهام كاذب. ده الرقم اللي بيتقال للقارئ.
 * - **ما يقدرش: نسبة الصيد.** مواضع `skips` اتزرعت في نسخ صوتية تانية، ونص المحرك
 *   للنسخ دي مش في الملف. فمهما حسبنا هنا، الصيد مش مقاس.
 *
 * التطبيع في الدالة مش في التست: `ReciteAlign.words()` بيطبّع الاتنين، والنص الجاي مطبّع
 * بالفعل فبيمرّ زي ما هو (idempotent) — نفس مسار التطبيق على النص الخام.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TasmeeTranscriptsTest {

    private fun file(): File? {
        val prop = System.getProperty("tasmee.transcripts")
        val candidates = listOfNotNull(
            prop?.let { File(it) },
            File("app/src/test/resources/tasmee-transcripts.jsonl"),
            File("src/test/resources/tasmee-transcripts.jsonl")
        )
        return candidates.firstOrNull { it.isFile }
    }

    private fun text(o: JSONObject, vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k ->
            if (!o.has(k) || o.isNull(k)) null
            else when (val v = o.opt(k)) {
                is JSONArray -> (0 until v.length()).joinToString(" ") { v.optString(it) }.takeIf { it.isNotBlank() }
                else -> o.optString(k).takeIf { it.isNotBlank() }
            }
        }

    /** مواضع السقط المزروع، 1-based في الملف → 0-based هنا. */
    private fun planted(o: JSONObject, expectedWords: List<String>): Set<Int> {
        val arr = listOf("skips", "planted", "removed", "plantedSkips")
            .firstNotNullOfOrNull { k -> if (o.has(k)) o.optJSONArray(k) else null } ?: return emptySet()
        val out = HashSet<Int>()
        for (i in 0 until arr.length()) {
            when (val v = arr.opt(i)) {
                is JSONObject -> {
                    val pos = v.optInt("position", 0)
                    if (pos > 0) out.add(pos - 1)
                    else {
                        val idx = expectedWords.indexOf(ReciteAlign.normalize(v.optString("word")))
                        if (idx >= 0) out.add(idx)
                    }
                }
                is Number -> out.add(v.toInt())
                is String -> {
                    val n = v.trim().toIntOrNull()
                    if (n != null) out.add(n - 1)
                    else {
                        val idx = expectedWords.indexOf(ReciteAlign.normalize(v))
                        if (idx >= 0) out.add(idx)
                    }
                }
            }
        }
        return out
    }

    @Test
    fun measuresFalseAccusationsOnRealTranscripts() {
        val f = file()
        assumeTrue("ملف النصوص مش موجود — التست متخطّى (مش فاشل)", f != null)
        val lines = f!!.readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
        assertTrue("الملف فاضي", lines.isNotEmpty())

        var totalWords = 0
        var totalJudged = 0
        var totalFalse = 0
        var totalGapSkips = 0
        var totalCoverage = 0
        var totalUnjudged = 0
        var totalPlanted = 0

        println("TASMEE_TRANSCRIPTS " + f.absolutePath + " lines=" + lines.size)
        println("recording|expectedWords|heardWords|judged|falseAccusations|gapSkips|coverageFailures|unjudged|plantedInOtherVariants")

        for ((n, line) in lines.withIndex()) {
            val o = try { JSONObject(line) } catch (e: Throwable) {
                println("SKIP line " + (n + 1) + ": مش JSON")
                continue
            }
            val name = text(o, "id", "name", "reciter") ?: ("line" + (n + 1))
            val expected = text(o, "expected", "reference", "matn", "text")
            val heard = text(o, "heard", "hyp", "hypothesis", "decoded")
            if (expected == null || heard == null) {
                println("SKIP " + name + ": ناقص النص المتوقع أو المسموع")
                continue
            }
            val expectedWords = ReciteAlign.words(expected)
            val heardWords = ReciteAlign.words(heard)
            val marks = ReciteAlign.align(expected, heard).marks
            val verdicts = TasmeeDetector.verdicts(expected, heard)
            val plantedSet = planted(o, expectedWords)

            var judged = 0; var falseAcc = 0; var gapSkips = 0; var unjudged = 0
            for (i in verdicts.indices) {
                when (verdicts[i]) {
                    TasmeeDetector.Verdict.UNJUDGED -> unjudged++
                    TasmeeDetector.Verdict.COVERAGE_FAILURE -> Unit
                    TasmeeDetector.Verdict.SKIP -> {
                        // الكلمة اللي المحرك طلّعها زي ما هي = صحيحة، فأي SKIP عليها اتهام كاذب.
                        if (marks.getOrNull(i)?.status == ReciteAlign.Status.OK) falseAcc++ else gapSkips++
                    }
                    TasmeeDetector.Verdict.CLEAN -> if (marks.getOrNull(i)?.status == ReciteAlign.Status.OK) judged++
                }
            }
            val coverage = TasmeeDetector.coverageFailures(expected, heard).size
            println(name + "|" + expectedWords.size + "|" + heardWords.size + "|" + judged + "|" + falseAcc +
                "|" + gapSkips + "|" + coverage + "|" + unjudged + "|" + plantedSet.size)

            totalWords += expectedWords.size
            totalJudged += judged
            totalFalse += falseAcc
            totalGapSkips += gapSkips
            totalCoverage += coverage
            totalUnjudged += unjudged
            totalPlanted += plantedSet.size
        }

        val fa = if (totalJudged > 0) 100.0 * totalFalse / totalJudged else 0.0
        println("TOTAL expectedWords=" + totalWords + " judged=" + totalJudged + " falseAccusations=" + totalFalse +
            " (" + String.format(Locale.US, "%.2f", fa) + "%) gapSkips=" + totalGapSkips +
            " coverageFailures=" + totalCoverage + " unjudged=" + totalUnjudged + " plantedInOtherVariants=" + totalPlanted)
        println("TASMEE_NOTE الإنذارات الكاذبة مقاسة على حكم التطبيق. نسبة الصيد **غير مقاسة**: نصوص نسخ السقط مش في الملف.")
    }
}
