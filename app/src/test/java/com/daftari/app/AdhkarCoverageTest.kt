package com.daftari.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * بوابة قبل شيل الملف القديم.
 *
 * **المعيار هو المعرّف (`hisn-XXX`) أو الموضوع، والنص دليل ثانوي — مش الحكم.**
 * المصدرين نصّهم من نسختين مختلفتين، فالتشكيل و«صلى الله عليه وسلم» مقابل ﷺ
 * بيختلفوا. مقارنة النص الخام طلّعت ١٣٦ «ناقصًا» كلهم كانوا موجودين.
 *
 * وبيفشل كمان على **مدخل فاضي** (`text` و`context` فاضيين): مدخل فاضي معاه
 * `verified_against` أسوأ من مدخل مش موجود.
 *
 * نفس منطق `tools/check-adhkar-coverage.py`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AdhkarCoverageTest {

    private val tashkeel = Regex("[\\u0617-\\u061A\\u064B-\\u0652\\u0670\\u0640\\u06D6-\\u06ED]")

    private fun norm(s: String): String {
        if (s.isBlank()) return ""
        var t = tashkeel.replace(s, "")
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه')
        t = t.replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        return t.replace(Regex("\\s+"), " ").trim()
    }

    private fun digits(s: String): Int? {
        val m = Regex("[0-9٠-٩]+").find(s) ?: return null
        return m.value.map { c -> if (c in '٠'..'٩') ('0' + (c - '٠')) else c }
            .joinToString("").toIntOrNull()
    }

    private fun mainDir(): File =
        listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد src/main")

    @Test fun theNewAdhkarPackCoversEveryDhikrOfTheOldOne() {
        val oldFile = File(mainDir(), "assets/adhkar.json")
        if (!oldFile.exists()) return // الملف اتشال — مفيش حاجة نقارنها

        val newFile = File(mainDir(), "assets/library2/adhkar.json")
        assertTrue("الحزمة الجديدة مش موجودة: ${newFile.path}", newFile.exists())

        val old = JSONArray(oldFile.readText(Charsets.UTF_8))
        val groups = JSONObject(newFile.readText(Charsets.UTF_8)).getJSONArray("groups")

        val byNum = HashMap<Int, String>()
        val byText = HashSet<String>()
        val empty = mutableListOf<String>()
        val countBad = mutableListOf<String>()
        for (i in 0 until groups.length()) {
            val g = groups.getJSONObject(i)
            val title = g.optString("titleClean").ifBlank { g.optString("name") }
            val entries = g.optJSONArray("entries") ?: continue
            val declared = g.optInt("count", -1)
            if (declared >= 0 && declared != entries.length())
                countBad.add("«$title»: count=$declared · الموجود=${entries.length()}")
            for (j in 0 until entries.length()) {
                val e = entries.getJSONObject(j)
                val id = e.optString("id")
                // الحكاية (`narration`) نصها في `context` مش في `text` — الفاضي هنا تعريف النوع مش نقص.
                // قاعدة «أي text فاضي = فشل» كانت هتفشل ٣ مدخلات سليمة وتخلّي حد يحوّل حكاية لذكر يتلى.
                val textField = e.optString("text")
                val ctxField = e.optString("context")
                val etype = e.optString("entry_type")
                val body = textField.ifBlank { ctxField }
                if (etype == "narration") {
                    if (ctxField.isBlank() || !e.optBoolean("has_context"))
                        empty.add("${id.ifBlank { "بلا معرّف" }} · «$title» · narration بلا context أو has_context")
                } else if (textField.isBlank() && ctxField.isBlank()) {
                    empty.add("${id.ifBlank { "بلا معرّف" }} · «$title» · text و context فاضيين")
                }
                e.optJSONObject("source")?.optInt("number")?.let { n -> if (n > 0) byNum.putIfAbsent(n, id) }
                if (body.isNotBlank()) byText.add(norm(body))
                val vs = e.optJSONArray("variants") ?: continue
                for (k in 0 until vs.length()) {
                    val vt = vs.getJSONObject(k).optString("text")
                    if (vt.isNotBlank()) byText.add(norm(vt))
                }
            }
        }
        val longTexts = byText.filter { it.length > 40 }

        val unmatched = mutableListOf<String>()
        var matchedByNum = 0
        var matchedByText = 0
        for (i in 0 until old.length()) {
            val bab = old.getJSONObject(i)
            val title = bab.optString("title")
            val items = bab.optJSONArray("items") ?: continue
            for (j in 0 until items.length()) {
                val it = items.getJSONObject(j)
                val text = it.optString("text")
                val num = digits(it.optString("note"))
                if (num != null && byNum.containsKey(num)) { matchedByNum++; continue }
                val n = norm(text)
                if (n.isNotBlank() && byText.contains(n)) { matchedByText++; continue }
                if (n.length > 40 && longTexts.any { it.contains(n) || n.contains(it) }) { matchedByText++; continue }
                unmatched.add("[$title · #${j + 1} · رقم ${num ?: "—"}] " + text.take(80))
            }
        }

        assertTrue(
            "أذكار في القديم بلا مطابقة بالمعرّف ولا بالنص — متشيلش الملف القديم:\n" +
                unmatched.take(20).joinToString("\n"),
            unmatched.isEmpty()
        )
        assertTrue(
            "مدخلات فاضية في الحزمة (مدخل فاضي معاه verified_against أسوأ من مدخل مش موجود):\n" +
                empty.joinToString("\n"),
            empty.isEmpty()
        )
        assertTrue("أبواب عدّها المعلن مش مطابق لعدد مداخلها:\n" + countBad.joinToString("\n"), countBad.isEmpty())
        // لو وصلنا هنا: matchedByNum + matchedByText = كل أذكار القديم
        assertTrue(matchedByNum + matchedByText > 0 || old.length() == 0)
    }
}
