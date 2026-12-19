package com.daftari.app

import com.daftari.app.course.CourseLogic
import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import com.daftari.app.library.LibraryJson
import com.daftari.app.podcast.PodcastStore
import com.daftari.app.quran.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class LogicV2Test {
    private fun asset(n: String) = File("src/main/assets/$n").readText(Charsets.UTF_8)

    @Test fun tajweedFileHas6236AyahsAndValidSpans() {
        val lines = asset("tajweed_hafs.txt").split("\n").filter { it.isNotEmpty() }
        assertEquals(6236, lines.size)
        assertEquals(6236, TajweedStore.TOTAL)
        var spans = 0
        for (l in lines) { val a = TajweedStore.parseLine(l); for (s in a.spans) { assertTrue(s.start in 0 until s.end && s.end <= a.text.length); assertTrue(TajweedStore.RULES.containsKey(s.rule)); spans++ } }
        assertTrue(spans > 50000)
    }
    @Test fun locateMapsGlobalIndex() {
        assertEquals(1 to 1, TajweedStore.locate(0)); assertEquals(1 to 7, TajweedStore.locate(6)); assertEquals(2 to 1, TajweedStore.locate(7))
        assertEquals(114 to 6, TajweedStore.locate(6235))
    }
    @Test fun courseExamplesAndQuizAreConsistent() {
        val lines = asset("tajweed_hafs.txt").split("\n").filter { it.isNotEmpty() }
        val names = TajweedStore.RULES.mapValues { it.value.first }
        for (l in CourseLogic.LESSONS) for (r in l.rules) {
            val ex = CourseLogic.examples(lines, r, 3)
            assertTrue("لا أمثلة للحكم $r", ex.isNotEmpty())
            for (e in ex) { assertTrue(e.end <= e.text.length); assertTrue(e.sura in 1..114) }
        }
        for (l in CourseLogic.LESSONS) {
            val qs = CourseLogic.makeQuiz(lines, l.rules, 6, 42, names)
            assertTrue(qs.isNotEmpty())
            for (q in qs) { assertEquals(q.ex.rule, q.options[q.answerIndex]); assertEquals(q.options.size, q.options.toSet().size) }
        }
    }
    @Test fun tuhfaAssetParses() {
        val t = CourseLogic.parseTuhfa(asset("tuhfa.json"))
        assertEquals(10, t.sections.size)
        assertTrue(t.sections.sumOf { it.verses.size } > 55)
        for (l in CourseLogic.LESSONS) assertTrue(l.sectionIdx < t.sections.size)
    }
    /**
     * ١٤ ديسمبر ٢٠٢٦: كان بيقرا `arbaeen.json` — ملف مش موجود في أي مكان في الـassets،
     * والشاشة نفسها (`Screens1`) بتقرا من `Arbaeen.items` اللي بيقرا ملف المكتبة.
     * يعني الاختبار كان بيتحقق من مصدر تاني غير اللي التطبيق بيقرا منه.
     * بقى بيقرا نفس الملف اللي `Arbaeen.FILE` بيشاور عليه، بنفس نداء `LibraryJson.parse`.
     * مقيس: الملف ٤٣ سطر = هيدر + ٤٢ مدخل، ونص «إنما الأعمال بالنيات» موجود في مدخل واحد.
     */
    @Test fun arbaeenBookHas42Items() {
        val b = LibraryJson.parse("940_arbaeen-nawawiya", asset("library/books/940_arbaeen-nawawiya.001.jsonl"))
        assertEquals(42, b.items.size)
        assertTrue(b.items.all { it.text.length > 50 && !it.text.contains("{{") })
        assertTrue(b.items.any { it.text.contains("إنما الأعمال بالنيات") })
    }
    @Test fun recitersAssetAndTiming() {
        val r = Reciters.parse(asset("reciters.json"))
        assertEquals(24, r.size)
        assertTrue(r.all { it.folder.startsWith("https://cdn.mp3quran.net/audio/") && it.folder.endsWith("/") })
        assertEquals("https://cdn.mp3quran.net/audio/mahmoud-husary/r1/001.mp3", r.first { it.id == 118 }.url(1))
        val t = AyahTiming.parse("""[{"ayah":1,"start_time":0,"end_time":1000},{"ayah":2,"start_time":1000,"end_time":3000},{"ayah":3,"start_time":3000,"end_time":3000}]""")
        assertEquals(2, t.size)
        assertEquals(2, AyahTiming.ayahAt(t, 1500)); assertEquals(1, AyahTiming.ayahAt(t, 10))
        assertEquals(0 to 3000, AyahTiming.range(t, 1, 2)); assertNull(AyahTiming.range(t, 1, 9))
    }
    @Test fun rssParses() {
        val xml = """<?xml version="1.0"?><rss xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"><channel>
            <item><title>ح1</title><guid>g1</guid><pubDate>Mon, 01 Jan 2024 10:00:00 GMT</pubDate><enclosure url="https://x/a.mp3" type="audio/mpeg"/><itunes:duration>12:30</itunes:duration></item>
            <item><title>بلا صوت</title></item></channel></rss>"""
        val e = PodcastStore.parse(xml.toByteArray())
        assertEquals(1, e.size); assertEquals("https://x/a.mp3", e[0].audioUrl); assertEquals("12:30", e[0].duration)
    }
    @Test fun todoFilters() {
        val today = LocalDate.of(2026, 12, 8)
        fun t(id: String, d: String, done: Boolean = false) = Todo(id, id, d, -1, 1, done, "")
        val l = listOf(t("a", "2026-12-08"), t("b", "2026-12-12"), t("c", "2027-01-20"), t("d", ""), t("e", "2026-12-08", true))
        assertEquals(listOf("a", "d", "e"), TodoStore.filter(l, "day", today).map { it.id }.sorted())
        assertTrue(TodoStore.filter(l, "week", today).map { it.id }.containsAll(listOf("a", "b", "d")))
        assertFalse(TodoStore.filter(l, "month", today).map { it.id }.contains("c"))
        assertEquals(5, TodoStore.filter(l, "all", today).size)
        assertTrue(TodoStore.filter(l, "all", today).last().done) // المنتهية آخرًا
    }
}
