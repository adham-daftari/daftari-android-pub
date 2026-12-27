package com.daftari.app.course

import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.quran.TajweedStore

class CourseFragment : Fragment() {
    private lateinit var root: LinearLayout
    private var tuhfa: Tuhfa? = null
    private var lines: List<String> = emptyList()

    private fun txt(t: CharSequence, size: Float = 14f, color: Int = R.color.ink, bold: Boolean = false, amiri: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null)); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        if (amiri) { typeface = resources.getFont(R.font.amiri); setLineSpacing(0f, 1.4f) }
        setPadding(0, 6, 0, 6)
    }
    private fun btn(t: String, f: () -> Unit) = com.google.android.material.button.MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
        text = t
        // ٢٤ ديسمبر ٢٠٢٦ — الزر بياخد `colorPrimary` من الثيم = الذهبي، على كارت كريمي
        // = ٢٫١٥:١. النص الذهبي على الورق هو `GOLD_INK` (٦٫٣٥:١).
        setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_INK)
        setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(requireContext(), "تعذّر فتح الدرس", Toast.LENGTH_SHORT).show() } }
    }
    private fun card() = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL; setPadding(28, 22, 28, 22); background = resources.getDrawable(R.drawable.bg_card, null)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val sv = ScrollView(requireContext())
        root = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 24, 32, 24) }
        sv.addView(root)
        try {
            tuhfa = CourseLogic.parseTuhfa(requireContext().assets.open("tuhfa.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            lines = requireContext().assets.open("tajweed_hafs.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }
        } catch (e: Throwable) { CrashGuard.log(e) }
        home()
        return sv
    }

    private fun home() {
        root.removeAllViews()
        root.addView(txt("دورة التجويد", 22f, R.color.heading, true))
        val t = tuhfa
        if (t == null || lines.isEmpty()) { root.addView(txt("تعذّر تحميل مادة الدورة.", 13f, R.color.muted)); return }
        root.addView(txt("المتن: «${t.title}» للإمام ${t.author}. الأمثلة والأسئلة مأخوذة من وسم التجويد في نص Tanzil لحفص عن عاصم.", 12f, R.color.muted))
        // مستويات: تقسيم على ترتيب المتن نفسه (ثلاثة أثلاث)، وليس تصنيفًا من عندنا
        val lessons = CourseLogic.LESSONS
        val levels = listOf("المستوى الأول — أول المتن", "المستوى الثاني — وسط المتن", "المستوى الثالث — آخر المتن")
        val per = if (lessons.isEmpty()) 1 else Math.ceil(lessons.size / 3.0).toInt()
        for ((idx, l) in lessons.withIndex()) {
            if (idx % per == 0) {
                val lv = (idx / per).coerceAtMost(2)
                // ٢٦ ديسمبر ٢٠٢٦ — كان ذهبي على ورق (٢٫١٥:١). عنوان مستوى = نص، مش زخرفة:
                // ياخد حبر العنوان. الذهبي يفضل في الحدود والنجمة بس.
                root.addView(txt(levels[lv] + " (" + U.digits("${idx + 1}") + "–" + U.digits("${Math.min(idx + per, lessons.size)}") + ")", 17f, R.color.heading, true))
            }
            val c = card(); c.addView(txt("${idx + 1}. ${l.title}", 16f, R.color.heading, true))
            c.addView(btn("فتح الدرس") { lesson(l) }); root.addView(c)
        }
        root.addView(txt("التقسيم لمستويات على ترتيب أبواب المتن نفسه (من أوله لآخره)، لا تصنيف صعوبة من عندنا.", 11f, R.color.muted))
        root.addView(card().apply {
            addView(txt("المصادر والتراخيص", 13f, R.color.heading, true))
            addView(txt("• المتن: ويكي مصدر العربية، صفحة «تحفة الأطفال» (النسخة 647566)، رخصة CC BY-SA 4.0 للنقل الرقمي، والنظم نفسه من التراث (سنة 1198 هـ). النقل الرقمي قد يحوي أخطاء إملائية فلا يُعتمد بديلًا عن النسخة المطبوعة المحققة.\n• الأمثلة: نص القرآن ووسم التجويد من Tanzil (CC BY 3.0) عبر مستودع GlobalQuran/data (Apache-2.0).\nلا يتضمن التطبيق شرحًا من تأليفه ولا فتاوى.", 11f, R.color.muted))
        })
    }

    private fun lesson(l: Lesson) {
        val t = tuhfa ?: return
        root.removeAllViews()
        root.addView(btn("رجوع") { home() })
        root.addView(txt(l.title, 20f, R.color.heading, true))
        val sec = t.sections.getOrNull(l.sectionIdx)
        if (sec != null) {
            root.addView(txt("من متن تحفة الأطفال:", 12f, R.color.muted))
            root.addView(card().apply { sec.verses.forEach { (a, b) -> addView(txt("$a   ...   $b", 17f, R.color.ink, false, true)) } })
        }
        root.addView(txt("أمثلة من القرآن (الجزء الملوّن هو موضع الحكم)", 13f, R.color.heading, true))
        for (r in l.rules) {
            val (name, color) = TajweedStore.RULES[r] ?: continue
            val exs = CourseLogic.examples(lines, r, 3)
            if (exs.isEmpty()) continue
            root.addView(txt(name, 14f, R.color.heading, true))
            for (e in exs) root.addView(card().apply {
                addView(txt(highlight(e), 22f, R.color.ink, false, true))
                addView(txt("سورة " + com.daftari.app.quran.QuranDb.SURA_NAMES[e.sura - 1] + " آية " + e.ayah, 11f, R.color.muted))
            })
        }
        root.addView(btn("اختبر نفسك") { quiz(l, 0, 0, CourseLogic.makeQuiz(lines, l.rules, 6, System.currentTimeMillis(), TajweedStore.RULES.mapValues { it.value.first })) })
    }

    private fun highlight(e: Example): CharSequence {
        val sp = SpannableString(e.text)
        val col = TajweedStore.RULES[e.rule]?.second ?: Color.BLACK
        if (e.end <= e.text.length) sp.setSpan(ForegroundColorSpan(col), e.start, e.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sp
    }

    private fun quiz(l: Lesson, i: Int, score: Int, qs: List<Question>) {
        root.removeAllViews()
        if (qs.isEmpty()) { root.addView(txt("لا توجد أسئلة متاحة.", 13f, R.color.muted)); root.addView(btn("رجوع") { lesson(l) }); return }
        if (i >= qs.size) {
            root.addView(txt("نتيجتك: " + U.digits("$score") + " من " + U.digits("${qs.size}"), 20f, R.color.heading, true))
            root.addView(btn("إعادة الاختبار") { quiz(l, 0, 0, CourseLogic.makeQuiz(lines, l.rules, 6, System.currentTimeMillis(), TajweedStore.RULES.mapValues { it.value.first })) })
            root.addView(btn("رجوع للدرس") { lesson(l) }); return
        }
        val q = qs[i]
        root.addView(txt("سؤال " + U.digits("${i + 1}") + " من " + U.digits("${qs.size}"), 13f, R.color.muted))
        root.addView(txt("ما حكم الجزء المُلوَّن؟", 16f, R.color.heading, true))
        root.addView(card().apply {
            val sp = SpannableString(q.ex.text)
            sp.setSpan(ForegroundColorSpan(Color.parseColor("#C0392B")), q.ex.start, q.ex.end.coerceAtMost(q.ex.text.length), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            addView(txt(sp, 24f, R.color.ink, false, true))
        })
        val fb = txt("", 13f, R.color.ink, true)
        var answered = false
        q.options.forEachIndexed { k, r ->
            root.addView(btn(TajweedStore.RULES[r]?.first ?: "?") {
                if (answered) return@btn; answered = true
                val ok = k == q.answerIndex
                fb.text = if (ok) "صحيح" else "الصحيح: " + (TajweedStore.RULES[q.options[q.answerIndex]]?.first ?: "") + "  (سورة " + com.daftari.app.quran.QuranDb.SURA_NAMES[q.ex.sura - 1] + " آية " + q.ex.ayah + ")"
                root.addView(btn("التالي") { quiz(l, i + 1, score + if (ok) 1 else 0, qs) })
            })
        }
        root.addView(fb)
    }
}
