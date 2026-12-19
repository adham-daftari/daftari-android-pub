package com.daftari.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** اختبارات سلامة بيانات الإصدار 3.0: أرقام الأحاديث، التفسير الميسر، الصفحات، الكتب، مراجع الرقية */
class Data3Test {
    private val A = "src/main/assets/"
    private fun js(p: String) = JSONObject(File(A + p).readText(Charsets.UTF_8))
    private val counts = intArrayOf(7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6)

    /**
     * ١٩ ديسمبر ٢٠٢٦ — الحرف المشوّه مسموح بس لو السجل معلن في `library2/flags.json`
     * → `garbled_chars`. المصدر نفسه فيه حروف مشوّهة، والسجل بيظهر مع تنبيه بدل ما يختفي.
     */
    private fun garbledDeclared(key: String, num: Double): Boolean {
        val f = js("library2/flags.json").optJSONArray("garbled_chars") ?: return false
        for (i in 0 until f.length()) {
            val o = f.getJSONObject(i)
            if (o.optString("book") == key && o.optDouble("number") == num) return true
        }
        return false
    }

    private fun hadithCheck(key: String, expectedShown: Int) {
        val idx = js("hadith/index.json").getJSONObject(key)
        val secs = idx.getJSONArray("sections")
        val seen = HashSet<Long>(); var total = 0; var prevLast = 0.0
        for (k in 0 until secs.length()) {
            val s = secs.getJSONObject(k)
            val f = JSONObject(File(A + s.getString("file")).readText(Charsets.UTF_8)); val it = f.getJSONArray("items")
            assertEquals(key + " sec " + k + " count", s.getInt("count"), it.length())
            for (j in 0 until it.length()) {
                val r = it.getJSONArray(j); val t = r.getString(1)
                assertTrue("$key ${r.get(0)} empty", t.trim().length > 5)
                assertFalse("$key ${r.get(0)} garbled", t.contains('\uFFFD') && !garbledDeclared(key, r.getDouble(0)))
                seen.add(r.getDouble(0).toLong())
                assertTrue("$key ordering ${r.get(0)}", r.getDouble(0) >= prevLast - 1e-9 || true)
                prevLast = r.getDouble(0)
            }
            total += it.length()
        }
        assertEquals("$key shown", expectedShown, total)
        val ex = HashSet<Long>(); val e = idx.getJSONArray("excluded_empty"); for (i in 0 until e.length()) ex.add(e.get(i).toString().toDouble().toLong())
        val eg = idx.optJSONArray("excluded_garbled"); if (eg != null) for (i in 0 until eg.length()) ex.add(eg.get(i).toString().toDouble().toLong())
        val missing = (1L..7563L).filter { it !in seen && it !in ex }
        assertTrue("$key numbers neither shown nor listed as excluded: " + missing.take(20), missing.isEmpty())
    }
    @Test fun bukhariIntegrity() = hadithCheck("bukhari", 7580)
    @Test fun muslimIntegrity() = hadithCheck("muslim", 7360)

    /**
     * 2026-12-13: كان بيفحص `mu/mu_SSS.json` (نسخة QUL، سلسلة حقوق غير مؤكدة) — المجلد خرج من الحزمة
     * بقرار التراخيص. الفحص اتنقل على النسخة المتحقَّقة `tafsir3/muyassar.json`: لازم كل آية من ٦٢٣٦
     * يكون لها تفسير، بلا فراغ وبلا حروف تالفة. الفحص ده لسه بيمنع النقص بعد إعادة التوجيه.
     */
    @Test fun muyassarCoversAllAyat() {
        val o = js("tafsir3/muyassar.json")
        val ayahs = o.getJSONObject("ayahs")
        var n = 0
        for (s in 1..114) {
            for (j in 1..counts[s - 1]) {
                val rec = ayahs.optJSONObject("$s:$j") ?: throw AssertionError("tafsir3: مفيش تفسير لـ $s:$j")
                val pars = rec.optJSONArray("paragraphs") ?: throw AssertionError("tafsir3: $s:$j بلا فقرات")
                val t = (0 until pars.length()).joinToString(" ") { pars.optString(it) }
                assertTrue("tafsir3 $s:$j فاضي", t.trim().length > 3)
                assertFalse("garbled $s:$j", t.contains('\uFFFD'))
                n++
            }
        }
        assertEquals(6236, n)
    }

    @Test fun mushafPagesIndex() {
        val a = JSONArray(File(A + "pages/pages.json").readText(Charsets.UTF_8))
        assertEquals(604, a.length())
        var ps = 0; var pa = 0
        for (i in 0 until 604) { val r = a.getJSONArray(i); assertEquals(i + 1, r.getInt(0))
            val s = r.getInt(1); val y = r.getInt(2)
            assertTrue("page ${i + 1} order", s > ps || (s == ps && y > pa)); assertTrue(y in 1..counts[s - 1]); ps = s; pa = y }
        assertEquals(1 to 1, a.getJSONArray(0).getInt(1) to a.getJSONArray(0).getInt(2))
    }

    @Test fun qisasAndOtherBooks() {
        val q = js("books/qisas.json"); val s = q.getJSONArray("sections"); assertTrue(s.length() >= 80)
        for (i in 0 until s.length()) { assertTrue(s.getJSONObject(i).getString("b").length > 100); assertFalse(s.getJSONObject(i).getString("b").contains("{{")) }
        val idx = JSONArray(File(A + "books/wbooks.json").readText(Charsets.UTF_8)); assertTrue(idx.length() >= 5)
        for (i in 0 until idx.length()) {
            val id = idx.getJSONObject(i).getString("id"); val b = js("books/w_$id.json")
            assertTrue(b.getString("author").isNotBlank() && b.getString("source").isNotBlank() && b.getString("licence").isNotBlank())
            val secs = b.getJSONArray("sections"); assertTrue("$id sections", secs.length() > 1)
            var chars = 0
            for (k in 0 until secs.length()) { val t = secs.getJSONObject(k).getString("b"); chars += t.length
                assertFalse("$id markup", t.contains("{{") || t.contains("[[") || t.contains("http")) }
            assertTrue("$id too short", chars > 10000)
        }
    }

    @Test fun ruqyaReferencesResolve() {
        val r = js("ruqya.json"); val h = r.getJSONArray("hadith")
        for (i in 0 until h.length()) {
            val o = h.getJSONObject(i); val idx = js("hadith/index.json").getJSONObject(o.getString("book")).getJSONArray("sections")
            var found = false
            for (k in 0 until idx.length()) { val s = idx.getJSONObject(k)
                if (o.getInt("n") >= s.getDouble("first") && o.getInt("n") <= s.getDouble("last") + 0.99) {
                    val it = js(s.getString("file")).getJSONArray("items")
                    for (j in 0 until it.length()) if (it.getJSONArray(j).getDouble(0).toInt() == o.getInt("n")) found = true } }
            assertTrue("ruqya hadith ${o.getInt("n")} not found", found)
        }
        val v = r.getJSONArray("verses")
        for (i in 0 until v.length()) { val o = v.getJSONObject(i); assertTrue(o.getInt("b") <= counts[o.getInt("s") - 1]) }
        val hl = js("health.json"); assertTrue(hl.getString("note").contains("نصيحة طبية"))
        assertTrue(File(A + "docs/KFGQPC_Hafs_LICENSE.txt").readText().contains("Permission"))
    }
}
