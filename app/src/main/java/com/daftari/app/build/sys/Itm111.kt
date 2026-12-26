package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.io.File

/**
 * ITM-0111 — شرح بناء الـ APK خطوة بخطوة + قائمة بكل الملفات الصوتية والمحتوى
 * اللي المستخدم بيضيفه بنفسه ومكان وضع كل ملف.
 *
 * الخطوات نفسها موجودة في `assets/docs/build.md` (مأخوذة من `tools/build.sh` الفعلي)،
 * والقايمة في `assets/docs/content-checklist.md`. الشاشة دي بتقرا الملفين من الأصول
 * وبتعرضهم، وبتقول صريح لو ملف مش موجود — مش بتخترع محتواه.
 */
object SysBDocs {

    const val BUILD = "docs/build.md"
    const val CONTENT = "docs/content-checklist.md"

    fun build(c: android.content.Context): String = SB.asset(c, BUILD) ?: ""
    fun content(c: android.content.Context): String = SB.asset(c, CONTENT) ?: ""

    /** خطوات مختصرة للملخص — أول مستوى عناوين في build.md. */
    fun steps(md: String): List<String> {
        val out = ArrayList<String>()
        for (line in md.lines()) {
            if (line.startsWith("## ")) out.add(line.removePrefix("## ").trim())
        }
        return out
    }

    fun checklist(md: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        for (line in md.lines()) {
            val t = line.trim()
            if (!t.startsWith("|")) continue
            if (t.startsWith("|---") || t.startsWith("| إيه") || t.startsWith("| المعرّف")) continue
            val cells = t.trim('|').split("|").map { it.trim() }
            if (cells.size >= 2 && cells[0].isNotBlank()) rows.add(cells)
        }
        return rows
    }

    fun audioDir(c: android.content.Context): File = SB.sub(c, "audio")
}

class Itm111 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val build = SysBDocs.build(c)
        val content = SysBDocs.content(c)
        SB.banner(
            c, col,
            "دليل البناء: " + (if (build.isBlank()) "الملف مش موجود" else "موجود") +
                " · قايمة المحتوى: " + (if (content.isBlank()) "الملف مش موجود" else "موجودة"),
            if (build.isNotBlank() && content.isNotBlank()) B4.ok(c) else B4.bad(c)
        )

        val s = S.section(c, col, "خطوات البناء", "من build.md — مش إرشادات عامة", "▤")
        val steps = SysBDocs.steps(build)
        if (steps.isEmpty()) {
            S.empty(c, s, "خطوات البناء مش متاحة في النسخة دي.")
        } else {
            steps.forEachIndexed { i, t -> SB.kv(c, s, SB.n(c, (i + 1).toLong()), t) }
            // ٢٦ ديسمبر ٢٠٢٦ — مسار ملف داخلي كان بيظهر للمستخدم. اتشال: بنقول اللي الشاشة بتعمله بس.
            S.note(c, s, "الشاشة دي بتعرض عناوين الخطوات. الأوامر التفصيلية مش جزء من النسخة اللي بتتسطّب.")
        }

        val q = S.section(c, col, "قايمة المحتوى", "كل ملف ومكانه", "▦")
        val rows = SysBDocs.checklist(content)
        if (rows.isEmpty()) {
            S.empty(c, q, "assets/docs/content-checklist.md مش موجود.")
        } else {
            B4.tableHead(c, q, listOf("إيه", "المكان"))
            for (r in rows) B4.tableRow(c, q, listOf(r[0], if (r.size > 1) r[1] else ""))
        }

        val a = S.section(c, col, "مجلد الصوت", "الملفات اللي أنت بتحطها", "♪")
        val files = try { SysBDocs.audioDir(c).listFiles()?.map { it.name }?.sorted() ?: emptyList() } catch (e: Throwable) { emptyList() }
        SB.kv(c, a, "المسار", "files/sysb/audio", B4.accentInk(c))
        SB.kv(c, a, "عدد الملفات", SB.n(c, files.size.toLong()))
        if (files.isEmpty()) S.empty(c, a, "المجلد فاضي — حط ملفاتك هنا وهيظهر لك في شاشة مدير الصوتيات.")
        else files.take(10).forEach { n -> SB.kv(c, a, n, "") }

        val t = S.section(c, col, "اللي ما أقدرش أعمله", "بصراحة", "⚑")
        S.note(c, t, "مفيش ملفات صوت ولا مصحف في الشجرة دي، وأنا ما أضفتش محتوى من عندي. القايمة بتقول مكان كل ملف — المحتوى نفسه أنت اللي بتحطه.")
        S.note(c, t, "ما بنيتش APK هنا. الخطوات من tools/build.sh الفعلي، ومكتوب فيها إن علامة النجاح EXIT=0 + /tmp/build.done.")
        B4.footer(c, col, "خطوات البناء + قايمة المحتوى")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "دليل البناء والمحتوى", "الخطوات ومكان كل ملف")
        col = c0; reload(); return sv
    }
}
