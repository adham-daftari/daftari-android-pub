package com.daftari.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class LibraryDataTest {
    private val counts = intArrayOf(7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6)
    @Test fun tafsirFilesParseAndCoverAyat() {
        for (n in 1..114) {
            val js = JSONObject(File("src/main/assets/tafsir/ik_%03d.json".format(n)).readText(Charsets.UTF_8))
            assertEquals(n, js.getInt("sura"))
            val a = js.getJSONArray("sections"); assertTrue("sura $n empty", a.length() > 0)
            var mx = 0; var chars = 0
            for (k in 0 until a.length()) { val o = a.getJSONObject(k); mx = maxOf(mx, o.optInt("n", 0)); chars += o.getString("b").length }
            assertTrue("sura $n text too short", chars > 500)
            if (n != 1) assertEquals("sura $n headers", counts[n - 1], mx)
            val all = a.toString()
            assertFalse("markup left in $n", all.contains("{{") || all.contains("[[") || all.contains("=="))
        }
    }
    @Test fun adabHas1322Hadiths() {
        val js = JSONObject(File("src/main/assets/books/adab.json").readText(Charsets.UTF_8))
        val seen = HashSet<Int>(); val ch = js.getJSONArray("chapters")
        for (k in 0 until ch.length()) { val it = ch.getJSONObject(k).getJSONArray("i"); for (j in 0 until it.length()) seen.add(it.getJSONArray(j).getInt(0)) }
        assertEquals(1322, seen.size); assertTrue((1..1322).all { it in seen })
    }
}
