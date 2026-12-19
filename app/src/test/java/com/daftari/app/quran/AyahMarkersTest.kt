package com.daftari.app.quran

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * علامة نهاية الآية ورقمها (١٩ ديسمبر ٢٠٢٦).
 *
 * الرقم بيتحسب من بيانات الرواية نفسها (`ayah_starts` و`surahs[].first_ayah`)، والاختبار
 * ده بيثبت إن الحساب بيطلّع **عدد آيات المصحف بالظبط** ورقم كل آية صح في صفحتها.
 */
class AyahMarkersTest {

    private val A = "src/main/assets/riwayat/mushaf/"
    private fun load(id: String) = JSONObject(File(A + id + ".json").readText(Charsets.UTF_8))

    private fun ints(o: JSONObject, key: String): IntArray {
        val a = o.getJSONArray(key)
        return IntArray(a.length()) { a.optInt(it) }
    }

    private fun firsts(o: JSONObject): IntArray {
        val a = o.getJSONArray("surahs")
        return IntArray(a.length()) { a.optJSONObject(it).optInt("first_ayah", -1) }
    }

    @Test fun hizbStartsAreSixtyAndIndexed() {
        val js = load("hafs")
        val hz = ints(js, "hizb_starts")
        assertEquals("عدد الأحزاب", 60, hz.size)
        assertEquals("أول كلمة في المصحف = الحزب ١", 0, AyahMarkers.indexAtOrBefore(hz, 0))
        val words = js.getJSONArray("words").length()
        assertEquals("آخر كلمة = الحزب ٦٠", 59, AyahMarkers.indexAtOrBefore(hz, words - 1))
    }

    @Test fun surahHeaderData() {
        val js = load("hafs")
        val sur = js.getJSONArray("surahs")
        val surahFirsts = firsts(js)
        val s2 = sur.getJSONObject(1)
        assertEquals("البقرة", "البَقَرَة", s2.getString("name_ar"))
        assertEquals("مدنية", "madani", s2.getString("revelation"))
        assertEquals("٢٨٦ آية", 286, s2.getInt("ayah_count"))
        // سورة الصفحة ١ = الفاتحة (١)، وصفحة ٥٠ = آل عمران (٣)، وصفحة ٦٠٤ = الناس (١١٤).
        // التحويل كلمة ← آية ← سورة: `first_ayah` فهارس آيات مش كلمات.
        val ps = ints(js, "page_starts")
        val ast = ints(js, "ayah_starts")
        assertEquals(1, AyahMarkers.surahOfWord(ast, surahFirsts, ps[0]))
        assertEquals(3, AyahMarkers.surahOfWord(ast, surahFirsts, ps[49]))
        assertEquals(114, AyahMarkers.surahOfWord(ast, surahFirsts, js.getJSONArray("words").length() - 1))
        assertEquals("عدد السور", 114, surahFirsts.size)
    }

    /**
     * الشريط اللي بنضيفه قبل بداية كل سورة **مش بياخد من سطور النص**: الطبعة نفسها
     * بتحجز سطرين لكل بداية سورة (العنوان + البسملة). الاختبار ده بيقيس القاعدة على
     * الملف، فلو الملف اتغير الشريط يبان غلط بدل ما يفضل ياخد سطر من النص بصمت.
     */
    @Test fun surahHeadsMatchPrintLineCounts() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ps = ints(js, "page_starts")
        val ls = ints(js, "line_starts")
        val ss = ints(js, "surah_starts")
        fun pageOf(w: Int): Int {
            var p = 1
            while (p < ps.size && ps[p] <= w) p++
            return p
        }
        fun linesOf(p: Int): Int {
            val a = ps[p - 1]
            val b = if (p == ps.size) words else ps[p]
            var n = 0
            for (x in ls) if (x >= a && x < b) n++
            return n
        }
        val starts = IntArray(605)
        for (s in ss) starts[pageOf(s)]++
        var exact = 0
        var others = ArrayList<String>()
        for (p in 1..604) {
            val k = starts[p]
            val want = 15 - 2 * k
            if (linesOf(p) == want) exact++ else others.add("ص$p: k=$k lines=${linesOf(p)}")
        }
        // ٦٠١ صفحة على القاعدة بالظبط، و٣ استثناءات معروفة: أول صفحتين (افتتاحية)
        // وصفحة التوبة (سورتها بلا بسملة، فبتوفر سطر واحد).
        assertEquals("صفحات على القاعدة ١٥−٢×عدد بدايات السور", 601, exact)
        assertEquals("الاستثناءات", 3, others.size)
        assertEquals("صفحة ١", "ص1: k=1 lines=7", others[0])
        assertEquals("صفحة ٢", "ص2: k=1 lines=6", others[1])
        assertTrue("صفحة التوبة: سطر واحد زيادة (بلا بسملة)", others[2].startsWith("ص187: k=1 lines=14"))
    }

    @Test fun basmalahIsOnlyMissingFromTawbah() {
        val js = load("hafs")
        val sur = js.getJSONArray("surahs")
        val no = ArrayList<Int>()
        for (i in 0 until sur.length()) {
            if (!sur.getJSONObject(i).optBoolean("has_basmalah", true)) no.add(i + 1)
        }
        assertEquals("السور بلا بسملة", listOf(9), no)
        // نص البسملة نفسه من الملف: أول ٤ كلمات = بسملة الفاتحة (آية ١).
        val w = js.getJSONArray("words")
        assertEquals("بِسۡمِ", w.getString(0))
        assertEquals("ٱللَّهِ", w.getString(1))
        assertEquals("ٱلرَّحۡمَٰنِ", w.getString(2))
        assertEquals("ٱلرَّحِيمِ", w.getString(3))
    }

    /**
     * الشريط + البسملة بيدخلوا الـfit بـ٠٫٥٥ من ارتفاع السطر لكل واحد. الاختبار ده
     * بيثبت إن مفيش صفحة بتعدّي ١٥ صف مكافئ — يعني الشريطين مش بيزقّوا سطر نص بره الصفحة.
     */
    @Test fun decorativeRowsNeverOverflowFifteen() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ps = ints(js, "page_starts")
        val ls = ints(js, "line_starts")
        val ss = ints(js, "surah_starts").toHashSet()
        val ast = ints(js, "ayah_starts")
        val surahFirsts = firsts(js)
        val sur = js.getJSONArray("surahs")
        val hasBasm = BooleanArray(sur.length()) { sur.getJSONObject(it).optBoolean("has_basmalah", true) }
        fun pageOf(w: Int): Int {
            var p = 1
            while (p < ps.size && ps[p] <= w) p++
            return p
        }
        var worst = 0f
        var worstPage = 0
        for (p in 1..604) {
            val a = ps[p - 1]
            val b = if (p == ps.size) words else ps[p]
            var text = 0
            var deco = 0
            for (x in ls) {
                if (x < a || x >= b) continue
                text++
                if (x in ss) {
                    val sn = AyahMarkers.surahOfWord(ast, surahFirsts, x)
                    deco += 1 + (if (hasBasm.getOrNull(sn - 1) == true) 1 else 0)
                }
            }
            val rows = text + 0.55f * deco
            if (rows > worst) { worst = rows; worstPage = p }
        }
        assertTrue("أقصى صفوف $worst في صفحة $worstPage لازم <= ١٥", worst <= 15.0001f)
        assertEquals("أقصى صفحة", 3, worstPage)
    }

    @Test fun arabicAyahNumberConversion() {
        assertEquals("١٠", AyahMarkers.arabicNumber(10))
        assertEquals("٧", AyahMarkers.arabicNumber(7))
        assertEquals("١١٤", AyahMarkers.arabicNumber(114))
        assertEquals("١", AyahMarkers.arabicNumber(1))
        assertEquals("٢٨٦", AyahMarkers.arabicNumber(286))
        // الترتيب: ٠١٢٣٤٥٦٧٨٩ — مش ٠٩٨٧…
        assertEquals("١٢٣٤٥٦٧٨٩", AyahMarkers.arabicNumber(123456789))
        assertEquals("٠", AyahMarkers.arabicNumber(0))
    }

    @Test fun hafsAyahMarkerCountEqualsAyahCount() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ast = ints(js, "ayah_starts")
        val sa = firsts(js)
        assertEquals("عدد مؤشرات بدايات الآيات", 6236, ast.size)
        assertEquals("عدد السور", 114, sa.size)
        var marks = 0
        for (i in 0 until words) {
            if (AyahMarkers.numberEndingAt(ast, sa, words, i) > 0) marks++
        }
        assertEquals("عدد علامات نهاية الآية في المصحف كله", 6236, marks)
        // مجموع آيات السور من نفس الملف لازم يساوي نفس الرقم.
        val sur = js.getJSONArray("surahs")
        var sum = 0
        for (i in 0 until sur.length()) sum += sur.getJSONObject(i).optInt("ayah_count")
        assertEquals("مجموع ayah_count", 6236, sum)
    }

    @Test fun fatihaMarkersAreOneToSeven() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ast = ints(js, "ayah_starts")
        val sa = firsts(js)
        val ps = ints(js, "page_starts")
        val from = ps[0]
        val to = ps[1]
        val nums = ArrayList<Int>()
        for (i in from until to) {
            val n = AyahMarkers.numberEndingAt(ast, sa, words, i)
            if (n > 0) nums.add(n)
        }
        assertEquals("علامات صفحة الفاتحة", listOf(1, 2, 3, 4, 5, 6, 7), nums)
    }

    @Test fun imranPageStartsAtOne() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ast = ints(js, "ayah_starts")
        val sa = firsts(js)
        val ps = ints(js, "page_starts")
        val from = ps[49]
        val to = ps[50]
        val nums = ArrayList<Int>()
        for (i in from until to) {
            val n = AyahMarkers.numberEndingAt(ast, sa, words, i)
            if (n > 0) nums.add(n)
        }
        // صفحة ٥٠ تبدأ سورة آل عمران: أرقامها ١…٩، مش أرقام متصلة من البقرة.
        assertEquals("علامات صفحة ٥٠", listOf(1, 2, 3, 4, 5, 6, 7, 8, 9), nums)
    }

    @Test fun noMarkerInsideAyah() {
        val js = load("hafs")
        val words = js.getJSONArray("words").length()
        val ast = ints(js, "ayah_starts")
        val sa = firsts(js)
        // أول كلمة في آية مش آخر كلمة فيها إلا لو الآية كلمة واحدة — مفيش آية بكلمة في حفص.
        for (i in 0 until ast.size) {
            if (i + 1 < ast.size && ast[i + 1] - ast[i] > 1) {
                assertEquals("بداية آية $i مش نهايتها", 0, AyahMarkers.numberEndingAt(ast, sa, words, ast[i]))
            }
        }
    }
}
