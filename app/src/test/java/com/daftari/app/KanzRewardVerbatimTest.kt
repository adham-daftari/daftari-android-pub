package com.daftari.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حقل «الأجر» في `assets/kanz.json` لازم يكون مقتبسًا حرفيًا من نص الحديث المذكور نفسه،
 * من نفس الكتاب ونفس الرقم، في حزمة الأحاديث المضمّنة (`assets/hadith`).
 *
 * السبب: ١٣ ديسمبر ٢٠٢٦ — المدقق لقى ٥ مداخل الأجر فيها مقطوع أو مقتبس معه كلام
 * مش عن الأجر. اتصلّح في `kanz-v2` (٥ مداخل اتغيّر فيها `reward` بس، ١٣ قبل و١٣ بعد).
 * الاختبار ده بيمنع رجوع العيب: أي أجر مش موجود حرفيًا في متنه = فشل.
 *
 * المقارنة بتتجاهل التشكيل والألف والهمزة والتاء المربوطة، لأن الحزمة مشكَّلة
 * والاقتباس ممكن ييجي بلا تشكيل، والمطلوب مطابقة الكلمات مش مطابقة الحركات.
 */
class KanzRewardVerbatimTest {

    private fun mainDir(): File {
        val candidates = listOf(File("src/main"), File("app/src/main"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("لم أجد مجلد src/main من ${File(".").absolutePath}")
    }

    private fun norm(s: String): String {
        val noHarakat = s.replace(Regex("[\u064B-\u0652\u0670\u0640]"), "")
        val letters = noHarakat
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه')
        val words = letters.replace(Regex("[^\\w\\u0621-\\u064A ]"), " ")
        return words.replace(Regex("\\s+"), " ").trim()
    }

    /** رقم الحديث ← متنه، لكل كتاب في حزمة الأحاديث. */
    private fun hadithTexts(): Map<String, Map<Int, String>> {
        val dir = File(mainDir(), "assets/hadith")
        assertTrue("مجلد الأحاديث غير موجود: ${dir.absolutePath}", dir.isDirectory)
        val out = HashMap<String, MutableMap<Int, String>>()
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.name != "index.json" }!!.forEach { f ->
            val o = JSONObject(f.readText(Charsets.UTF_8))
            val book = o.optString("book")
            if (book.isEmpty()) return@forEach
            val items = o.optJSONArray("items") ?: return@forEach
            for (i in 0 until items.length()) {
                val pair = items.optJSONArray(i) ?: continue
                out.getOrPut(book) { HashMap() }[pair.optInt(0)] = pair.optString(1)
            }
        }
        return out
    }

    private fun kanzItems(): JSONArray {
        val f = File(mainDir(), "assets/kanz.json")
        assertTrue("ملف الكنز غير موجود: ${f.absolutePath}", f.isFile)
        return JSONObject(f.readText(Charsets.UTF_8)).optJSONArray("items")
            ?: error("kanz.json بلا مصفوفة items")
    }

    @Test
    fun everyRewardIsVerbatimInsideItsOwnHadith() {
        val books = hadithTexts()
        val items = kanzItems()
        val bad = ArrayList<String>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val book = o.optString("book")
            val num = o.optString("num").toIntOrNull()
            val reward = o.optString("reward")
            val text = o.optString("text")
            if (num == null) { bad.add("[$i] رقم غير صالح: «${o.optString("num")}»"); continue }
            if (reward.isBlank()) { bad.add("[$i] $book $num بلا أجر"); continue }
            val body = books[book]?.get(num)
            if (body == null) { bad.add("[$i] $book $num مش موجود في حزمة الأحاديث"); continue }
            if (!norm(body).contains(norm(reward))) bad.add("[$i] $book $num: الأجر مش حرفيًا في المتن — «${reward.take(40)}»")
            if (!norm(body).contains(norm(text))) bad.add("[$i] $book $num: الذكر نفسه مش حرفيًا في المتن — «${text.take(40)}»")
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /**
     * ١٣ مدخل زي kanz-v2 بالظبط، وكل مدخل فيه حقل `grades` (مصفوفة، ممكن تكون فاضية).
     * الصحيحان مش محتاجين درجة، فالدرجة مطلوبة بس لمداخل السنن: الترمذي هنا
     * بيجي بدرجة named («أحمد شاكر: صحيح» / «أحمد شاكر: مقطوع»).
     */
    @Test
    fun theFileStillHasThirteenEntriesAndSunanEntriesCarryGrades() {
        val items = kanzItems()
        assertEquals("عدد المداخل اتغيّر — kanz-v2 فيه ١٣ مدخل", 13, items.length())
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val g = o.optJSONArray("grades")
            assertTrue("[$i] بلا حقل grades", g != null)
            if (o.optString("section") == "sunan") {
                assertTrue("[$i] حديث سنن بلا درجة", g!!.length() > 0)
            }
        }
    }
}
