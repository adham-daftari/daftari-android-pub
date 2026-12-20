package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0472 — قالب قصة يسمح بإضافة قصة جديدة بملف JSON دون تعديل الكود.
 *
 * اللي كان: إضافة قصة «ممكنة تقنيًا» في الكتالوج. اللي هنا: مجلد
 * `assets/stories/` بيتقرا وقت التشغيل — أي ملف `.json` فيه بيظهر تلقائيًا.
 * القالب موثّق في `assets/stories/README.md`، والمثال موجود.
 *
 * القاعدة: قصة دينية بلا `source` بتظهر بعلامة **TODO(مصدر)** — بتظهر ناقصة،
 * مش بتتخفي ومش بتتزوّر.
 */
object SysBStories {

    const val FORMAT = "daftari-story/1"

    class Story(
        val file: String,
        val id: String,
        val title: String,
        val source: String,
        val level: String,
        val demo: Boolean,
        val pages: List<Pair<String, String>>,
        val moral: String
    )

    fun load(c: Context): List<Story> {
        val out = ArrayList<Story>()
        val names = try { c.assets.list("stories") } catch (e: Throwable) { null } ?: return out
        for (n in names) {
            if (!n.endsWith(".json")) continue
            val o = SB.jsonAsset(c, "stories/" + n) ?: continue
            if (o.optString("format", "") != FORMAT) continue
            val pages = ArrayList<Pair<String, String>>()
            val arr = o.optJSONArray("pages")
            if (arr != null) for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                pages.add(p.optString("text", "") to p.optString("note", ""))
            }
            out.add(
                Story(
                    n,
                    o.optString("id", n),
                    o.optString("title", n),
                    o.optString("source", ""),
                    o.optString("level", ""),
                    o.optBoolean("demo", false),
                    pages,
                    o.optString("moral", "")
                )
            )
        }
        return out
    }
}

class Itm472 : Fragment() {

    private lateinit var col: LinearLayout
    private var opened = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBStories.load(c)

        val line = SB.n(c, all.size.toLong()) + " قصة في assets/stories · بتتقرا وقت التشغيل"
        SB.banner(c, col, line, if (all.isEmpty()) B4.gold(c) else B4.ok(c))

        val s = S.section(c, col, "القصص", "أي ملف JSON جديد بيظهر لوحده", "▤")
        if (all.isEmpty()) S.empty(c, s, "مفيش قصص في هذه النسخة. المحتوى يُضاف مع تحديث قادم.")
        all.forEach { st ->
            B4.hr(c, s, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, st.title, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            if (st.demo) head.addView(B4.pill(c, "تجريبي", false))
            s.addView(head)
            val pagesCount = SB.n(c, st.pages.size.toLong())
            s.addView(B4.text(c, st.file + " · " + st.level + " · " + pagesCount + " صفحة", 10.5f, B4.muted(c, B4.Pal.NEW)))
            if (st.source.isBlank()) s.addView(B4.text(c, "القصة بلا مصدر", 11f, B4.bad(c)))
            else s.addView(B4.text(c, st.source, 10.5f, B4.muted(c, B4.Pal.NEW)))
            SB.action(c, s, if (opened == st.id) "اقفل" else "اقرا", false) {
                opened = if (opened == st.id) "" else st.id
                reload()
            }
            if (opened == st.id) {
                st.pages.forEachIndexed { i, p ->
                    val card = LinearLayout(c).apply {
                        orientation = LinearLayout.VERTICAL
                        background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
                        setPadding(B4.dp(c, 10), B4.dp(c, 8), B4.dp(c, 10), B4.dp(c, 8))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
                    }
                    card.addView(B4.text(c, SB.n(c, (i + 1).toLong()) + ". " + p.first, 13f, B4.ink(c, B4.Pal.NEW)))
                    if (p.second.isNotBlank()) {
                        card.addView(B4.text(c, p.second, 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
                    }
                    s.addView(card)
                }
                if (st.moral.isNotBlank()) {
                    s.addView(B4.text(c, "العبرة: " + st.moral, 12f, B4.gold(c)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
                }
            }
        }

        val t = S.section(c, col, "القالب", "الحقول المطلوبة", "⌘")
        S.note(c, t, "format = daftari-story/1 · id · title · source · level · demo · pages[{text, note}] · moral.")
        S.note(c, t, "أي ملف شكله مش متطابق بيتخطى بهدوء. الملف الموثّق: assets/stories/README.md.")
        S.note(c, t, "القصة التجريبية في المجلد موسومة «تجريبي» ومصدرها بيقول إنها مثال قالب — مش نص ديني.")
        B4.footer(c, col, "قالب JSON · إضافة بلا كود")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "القصص", "قالب JSON — إضافة بلا تعديل كود")
        col = c0; reload(); return sv
    }
}
