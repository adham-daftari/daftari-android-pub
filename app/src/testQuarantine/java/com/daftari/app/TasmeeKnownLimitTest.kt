package com.daftari.app

import com.daftari.app.tasmee.TasmeeDetector
import com.daftari.app.tasmee.TasmeeDetector.Verdict
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **حد معروف، مش قياس.** لو المحرك رجّع الكلمة بنفسه (إعادة تركيب)، الكلمة بتبقى موجودة في النص،
 * والقرار كله بياخد من النص — فمفيش قرار مبني على النص يقدر يعرف إنها كانت مسقوطة في الصوت.
 *
 * المتوقع هنا **صفر من ١٦**، والسبب إن ده الصح مش إن ده عيب هيتصلّح: الأداة مش بتشوف الصوت،
 * بتشوف نص المحرك. الحالات من `synthetic-skip-recon16.jsonl`، وكلها `engine_reconstructed = true`
 * والكلمة المزروعة موجودة في `heard`.
 *
 * التست موجود عشان الحد يفضل مكتوب في الكود ومحدش يحسبه كشف. **مش رقم كشف، ومش بيتحسّن.**
 * لو الكلمة اتفلّجت يوم من الأيام، ده تغيّر في السلوك محتاج مراجعة، مش نجاح.
 *
 * **عن `id`:** `baq_minshawy_050` مثلًا بموضع ١٥ في الملف ده — الرقم في الـ`id` هو الموضع في
 * التسجيل كله، مش في المصفوفة المرجعية. الـ`id` اسم للسطر ومش مؤشّر؛ **`position` هو الوحيد
 * اللي بيتستخدم في البحث**، وهو 1-based على `expected` ومتحقَّق هنا قبل أي حكم.
 */
class TasmeeKnownLimitTest {

    private fun rows(): List<JSONObject> {
        val stream = javaClass.classLoader?.getResourceAsStream("synthetic-skip-recon16.jsonl")
            ?: java.io.File("src/test/resources/synthetic-skip-recon16.jsonl").takeIf { it.exists() }?.inputStream()
            ?: java.io.File("app/src/test/resources/synthetic-skip-recon16.jsonl").takeIf { it.exists() }?.inputStream()
        requireNotNull(stream) { "ملف الحالات مش موجود على الـclasspath: synthetic-skip-recon16.jsonl" }
        return stream.bufferedReader(Charsets.UTF_8).use { r ->
            r.readLines().filter { it.isNotBlank() }.map { JSONObject(it) }
        }
    }

    private fun words(o: JSONObject, key: String): List<String> {
        val a = o.getJSONArray(key)
        val out = ArrayList<String>(a.length())
        for (i in 0 until a.length()) out.add(a.getString(i))
        return out
    }

    @Test
    fun knownLimitReconstructedWordIsNotDetected() {
        val all = rows()
        var flagged = 0
        var fullyClean = 0
        for (o in all) {
            val id = o.getString("id")
            val expectedWords = words(o, "expected")
            val heardWords = words(o, "heard")
            val planted = o.getJSONArray("planted").getJSONObject(0)
            val pos = planted.getInt("position")
            val word = planted.getString("word")

            // سلامة الملف قبل أي حكم: الموضع جوّه المصفوفة، والكلمة اللي عليه هي المزروعة،
            // والكلمة موجودة في النص اللي القرار بياخد منه. أي واحدة تفشل = الملف اتغيّر.
            assertTrue("$id: position $pos بره $expectedWords.size كلمة", pos in 1..expectedWords.size)
            assertEquals("$id: الكلمة على position $pos مش المزروعة", word, expectedWords[pos - 1])
            assertTrue("$id: الكلمة المزروعة مش في heard — الحالة دي مش من نوع الحد المعروف", word in heardWords)

            val v = TasmeeDetector.verdicts(expectedWords.joinToString(" "), heardWords.joinToString(" "))
            val at = v.getOrNull(pos - 1)
            if (at == Verdict.SKIP || at == Verdict.COVERAGE_FAILURE) flagged++
            if (v.all { it == Verdict.CLEAN }) fullyClean++
            println(
                "KNOWN_LIMIT id=$id word=$word position=$pos reconstructed=" +
                    planted.optBoolean("engine_reconstructed") + " verdictAtPlanted=" + at +
                    " clean=" + v.count { it == Verdict.CLEAN } + "/" + v.size
            )
        }
        println("KNOWN_LIMIT total=" + all.size + " flaggedAtPlanted=" + flagged + " fullyClean=" + fullyClean)
        assertEquals("عدد الحالات اتغيّر — الملف المفروض ١٦ سطر", 16, all.size)
        assertEquals(
            "الحد المعروف: صفر من ١٦ المفروض تتفلّج — الكلمة موجودة في النص فالقرار مش شايفها",
            0, flagged
        )
    }
}
