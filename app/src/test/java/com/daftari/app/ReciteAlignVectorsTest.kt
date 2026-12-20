package com.daftari.app

import com.daftari.app.tilawa.ReciteAlign
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢٠ ديسمبر ٢٠٢٦ — معيار `ReciteAlign`: ١٨ حالة من تشغيل حقيقي (نص مرجعي · نص الموديل ·
 * التصنيف المتوقع لكل كلمة بالدرجة).
 *
 * الملف في ريبو المحتوى: `daftari-data/docs/recitealign_test_vectors.json`، ونسخة منه هنا
 * في `src/test/resources` عشان الاختبار يشتغل من غير شبكة. لو الملف اتغيّر في المحتوى،
 * انسخه هنا في نفس الكوميت.
 */
class ReciteAlignVectorsTest {

    private fun vectors(): JSONArray {
        val stream = javaClass.classLoader!!.getResourceAsStream("recitealign_test_vectors.json")
            ?: error("recitealign_test_vectors.json مش موجود في src/test/resources")
        return JSONArray(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    @Test
    fun `الـ18 حالة كلها مطابقة للمعيار`() {
        val cases = vectors()
        assertTrue("المعيار لازم يكون ١٨ حالة، لكن فيه ${cases.length()}", cases.length() == 18)
        val failures = ArrayList<String>()
        for (ci in 0 until cases.length()) {
            val c = cases.getJSONObject(ci)
            val ref = c.getString("ref")
            val hyp = c.getString("hyp")
            val expected = c.getJSONArray("expected")
            val got = ReciteAlign.classify(ref, hyp)
            val name = c.optString("case", "#$ci")
            if (got.size != expected.length()) {
                failures.add("$name: عدد الكلمات ${got.size} ≠ ${expected.length()}")
                continue
            }
            for (k in 0 until expected.length()) {
                val e = expected.getJSONObject(k)
                val g = got[k]
                val wantKind = when (e.getString("kind")) {
                    "present" -> ReciteAlign.Kind.PRESENT
                    "missing" -> ReciteAlign.Kind.MISSING
                    "sub" -> ReciteAlign.Kind.WRONG
                    else -> error("$name: نوع مش معروف ${e.getString("kind")}")
                }
                val wantScore = e.getDouble("score")
                if (g.index != e.getInt("i") || g.kind != wantKind ||
                    Math.abs(g.score - wantScore) > 0.001
                ) {
                    failures.add(
                        "$name كلمة ${e.getInt("i")}: متوقع $wantKind/$wantScore · طلع ${g.kind}/${g.score}"
                    )
                }
            }
        }
        assertEquals("حالات فشلت: ${failures.size}\n" + failures.joinToString("\n"), 0, failures.size)
    }

    @Test
    fun `التطبيع بيشيل التشكيل ويوحّد الهمزات`() {
        assertEquals(listOf("الحمد", "لله"), ReciteAlign.words("ٱلۡحَمۡدُ لِلَّهِ"))
        assertEquals(ReciteAlign.words("إياك"), ReciteAlign.words("اياك"))
        assertEquals(ReciteAlign.words("صلاة"), ReciteAlign.words("صلاه"))
    }

    @Test
    fun `الكلمة القصيرة ما تتعلّمش أحمر`() {
        val ref = "من لا اله الا هو"
        val hyp = ""
        val verdicts = ReciteAlign.classify(ref, hyp)
        val red = ReciteAlign.redWords(ref, verdicts)
        val words = ReciteAlign.words(ref)
        assertTrue("مفيش كلمة قصيرة (٢ حرف أو أقل) في الأحمر: ${red.map { words[it] }}",
            red.none { words[it].length <= 2 })
    }
}
