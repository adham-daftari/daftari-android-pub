package com.daftari.app.course

import com.daftari.app.quran.TajweedStore
import org.json.JSONObject
import java.util.Random

/** أمثلة وأسئلة دورة التجويد: كلها مولَّدة من وسم تجويد Tanzil نفسه (لا نص كتبته أنا). */
data class Example(val sura: Int, val ayah: Int, val text: String, val rule: Char, val start: Int, val end: Int)
data class Question(val ex: Example, val options: List<Char>, val answerIndex: Int)
data class Lesson(val title: String, val rules: String, val sectionIdx: Int)
data class Section(val title: String, val verses: List<Pair<String, String>>)
data class Tuhfa(val title: String, val author: String, val source: String, val sections: List<Section>)

object CourseLogic {
    /** الدروس: عنوان القسم في المتن (ويكي مصدر) ← الأحكام الملونة المقابلة في وسم Tanzil */
    val LESSONS = listOf(
        Lesson("النون الساكنة والتنوين", "auif", 1),   // إدغام بغنة، بلا غنة، إقلاب، إخفاء
        Lesson("الميم والنون المشددتان", "g", 2),
        Lesson("الميم الساكنة", "cw", 3),
        Lesson("لام آل", "lh", 4),
        Lesson("المثلان والمتقاربان والمتجانسان", "db", 5),
        Lesson("أحكام المد", "nopm", 7)
    )

    fun parseTuhfa(json: String): Tuhfa {
        val o = JSONObject(json)
        val a = o.getJSONArray("sections")
        val secs = (0 until a.length()).map { i ->
            val s = a.getJSONObject(i); val v = s.getJSONArray("verses")
            Section(s.getString("title"), (0 until v.length()).map { k -> v.getJSONArray(k).let { it.getString(0) to it.getString(1) } })
        }
        return Tuhfa(o.getString("title"), o.getString("author"), o.getString("source"), secs)
    }

    /** n أمثلة موزعة على المصحف للحكم rule، من آيات قصيرة (≤ maxLen حرفًا) */
    fun examples(lines: List<String>, rule: Char, n: Int, maxLen: Int = 70): List<Example> {
        val cand = ArrayList<Example>()
        for (g in lines.indices) {
            val ay = TajweedStore.parseLine(lines[g])
            if (ay.text.length > maxLen) continue
            val sp = ay.spans.firstOrNull { it.rule == rule } ?: continue
            val (s, a) = TajweedStore.locate(g)
            cand.add(Example(s, a, ay.text, rule, sp.start, sp.end))
        }
        if (cand.isEmpty()) return emptyList()
        if (cand.size <= n) return cand
        return (0 until n).map { cand[it * cand.size / n] }
    }

    fun makeQuiz(lines: List<String>, rules: String, count: Int, seed: Long, names: Map<Char, String>): List<Question> {
        val rnd = Random(seed)
        val pool = rules.flatMap { r -> examples(lines, r, 12) }.shuffled(rnd)
        val allNames = names.filter { it.key in "auifgcwlhdbnopmq" }
        val out = ArrayList<Question>()
        for (ex in pool.take(count)) {
            val wrong = rules.filter { it != ex.rule && names[it] != names[ex.rule] }.toMutableList()
            val extra = allNames.keys.filter { it != ex.rule && it !in wrong && names[it] != names[ex.rule] }.shuffled(rnd)
            for (e in extra) { if (wrong.size >= 3) break; wrong.add(e) }
            val opts = (wrong.shuffled(rnd).take(3) + ex.rule).shuffled(rnd)
            out.add(Question(ex, opts, opts.indexOf(ex.rule)))
        }
        return out
    }
}
