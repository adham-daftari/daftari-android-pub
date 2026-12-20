package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0427 — مسار الحروف: المفردة · أشكال الحرف · الحركات · السكون · الشدة · التنوين ·
 * المدود · التاء المربوطة · أل الشمسية والقمرية.
 *
 * **اللي في الكود بيانات لغة، مش نص ديني:** أسماء الحروف الثمانية والعشرين، وتصنيفها
 * شمسية/قمرية، وأسماء الحركات. **أشكال الحرف** في أول/وسط/آخر الكلمة بتيجي من
 * `library2/letters.json` (قالب فاضي بمصدره) لأن الشكل لازم يطابق مرجعًا لا يُكتب من الذاكرة.
 */
class Sys427 : Fragment() {
    private lateinit var col: LinearLayout
    private var level = 0

    private val letters: List<Triple<String, String, Boolean>> get() = S2.LETTERS

    private val stages = listOf(
        "الحروف المفردة", "أشكال الحرف", "الحركات", "السكون والشدة", "التنوين",
        "المدود", "التاء المربوطة", "أل الشمسية والقمرية", "آيات قصيرة"
    )

    private val harakat = listOf(
        "الفتحة" to "ـَ", "الضمة" to "ـُ", "الكسرة" to "ـِ",
        "السكون" to "ـْ", "الشدة" to "ـّ",
        "تنوين الفتح" to "ـً", "تنوين الضم" to "ـٌ", "تنوين الكسر" to "ـٍ"
    )

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val s = S.section(c, col, "مسار الحروف", "المستوى " + S2.n(level + 1) + " من " + S2.n(stages.size), "◈")
        S.kv(c, s, "المستوى الحالي", stages[level.coerceIn(0, stages.size - 1)], bold = true) // digits-ok: اسم مستوى نصي من stages بلا أرقام — .size جوّه الفهرس بس
        S.note(c, s, "الحروف وأسماؤها وتصنيفها شمسية/قمرية بيانات لغة ثابتة. أشكال الحرف في أول ووسط وآخر الكلمة بتتحمّل من ملف أشكال الحروف بمصدرها — مفيش شكل مكتوب من الذاكرة.")

        col.addView(S2.chips(c, stages, level) { i -> level = i; reload() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val card = B4.card(c, col)
        when (level) {
            0 -> {
                B4.cardHead(c, card, "الحروف المفردة", "28 حرفًا", "◇")
                val row = B4.hrow(c)
                for (t in letters) {
                    val cell = B4.text(c, t.first, 22f, B4.ink(c, B4.Pal.NEW), bold = true)
                    cell.setPadding(B4.dp(c, 6), B4.dp(c, 4), B4.dp(c, 6), B4.dp(c, 4))
                    row.addView(cell, LinearLayout.LayoutParams(-2, -2))
                }
                card.addView(row)
                S.note(c, card, "اضغط «درس نطق» من المدرسة تسمع الحرف وتختبر نفسك.")
            }
            1 -> {
                B4.cardHead(c, card, "أشكال الحرف", "أول · وسط · آخر الكلمة", "◇")
                // ٢٠ ديسمبر ٢٠٢٦ — كان `load` كشرط عرض، و`load` بيعدّ المداخل غير الموثّقة
                // محتوى: ملف كله مداخل بلا مصدر كان هيطلع شاشة فاضية **بلا** بطاقة توضيح.
                // `visible` هو اللي بيطابق اللي بيتعرض فعلًا.
                // ٢٠ ديسمبر ٢٠٢٦ — كان `visible` بلا فلتر تاج، فالـ٤٣ مدخل (٢٨ شكل + ١٥ آية)
                // بيظهروا كلهم تحت «أشكال الحرف». التاجين متاخدين **من الملف نفسه**:
                // «أشكال الحروف» = ٢٨، «آيات قصيرة» = ١٥.
                val forms = com.daftari.app.build.pray.Content.ofTag(c, "letters", "أشكال الحروف")
                if (forms.isEmpty()) S2.empty(c, card, "أشكال الحروف", "letters")
                for (e in forms) {
                    card.addView(B4.text(c, e.title + ": " + e.body, 18f, B4.ink(c, B4.Pal.NEW), bold = true))
                    card.addView(B4.text(c, "المصدر: " + e.source, 10.5f, B4.muted(c, B4.Pal.NEW)))
                }
            }
            2 -> {
                B4.cardHead(c, card, "الحركات", "الشكل واسمه", "◇")
                for (h in harakat) {
                    val row = B4.hrow(c)
                    row.addView(B4.text(c, h.first, 13f, B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(B4.text(c, "ـ" + h.second, 20f, B4.ink(c, B4.Pal.NEW), bold = true))
                    card.addView(row)
                    B4.hr(c, card, 2, 2)
                }
            }
            3 -> {
                B4.cardHead(c, card, "السكون والشدة", "الحرف الساكن والمضعّف", "◇")
                card.addView(B4.text(c, "السكون: حرف بلا حركة — مَـنْ", 15f, B4.ink(c, B4.Pal.NEW)))
                card.addView(B4.text(c, "الشدة: حرفان في حرف — رَبّ = رَبْب", 15f, B4.ink(c, B4.Pal.NEW)))
                S.note(c, card, "أمثلة توضيحية للحرف، مش نص شرعي.")
            }
            4 -> {
                B4.cardHead(c, card, "التنوين", "فتح · ضم · كسر", "◇")
                card.addView(B4.text(c, "تنوين الفتح: كِتَابًا", 15f, B4.ink(c, B4.Pal.NEW)))
                card.addView(B4.text(c, "تنوين الضم: كِتَابٌ", 15f, B4.ink(c, B4.Pal.NEW)))
                card.addView(B4.text(c, "تنوين الكسر: كِتَابٍ", 15f, B4.ink(c, B4.Pal.NEW)))
            }
            5 -> {
                B4.cardHead(c, card, "المدود", "ألف · واو · ياء", "◇")
                card.addView(B4.text(c, "مد بالألف: قَالَ", 15f, B4.ink(c, B4.Pal.NEW)))
                card.addView(B4.text(c, "مد بالواو: يَقُولُ", 15f, B4.ink(c, B4.Pal.NEW)))
                card.addView(B4.text(c, "مد بالياء: قِيلَ", 15f, B4.ink(c, B4.Pal.NEW)))
            }
            6 -> {
                B4.cardHead(c, card, "التاء المربوطة", "تُنطق هاءً في الوقف", "◇")
                card.addView(B4.text(c, "رَحْمَة · جَنَّة · صَلَاة", 18f, B4.ink(c, B4.Pal.NEW)))
                S.note(c, card, "الفرق بين التاء المربوطة (ة) والهاء (ه) في آخر الكلمة.")
            }
            7 -> {
                B4.cardHead(c, card, "أل الشمسية والقمرية", "الحرف اللي بعد «ال»", "◇")
                val sun = letters.filter { it.third }.joinToString(" ") { it.first }
                val moon = letters.filter { !it.third }.joinToString(" ") { it.first }
                card.addView(B4.text(c, "الشمسية (تُدغم): " + sun, 16f, B4.ink(c, B4.Pal.NEW), bold = true))
                card.addView(B4.text(c, "القمرية (تُظهر): " + moon, 16f, B4.ink(c, B4.Pal.NEW), bold = true))
                S.note(c, card, "الشمسية 14 والقمرية 14 — من نفس جدول الحروف فوق.")
            }
            else -> {
                B4.cardHead(c, card, "قراءة آيات قصيرة", "لما المستوى ده يفتح", "◇")
                // ٢٠ ديسمبر ٢٠٢٦ — المرحلة كانت `S2.empty` ثابت ومش بتقرا الملف، والآيات
                // (١٥ مدخل) موجودة في `library2/letters.json` ومش بتظهر. بقت بتقراهم.
                val ayat = com.daftari.app.build.pray.Content.ofTag(c, "letters", "آيات قصيرة")
                if (ayat.isEmpty()) S2.empty(c, card, "نصوص الآيات القصيرة", "letters")
                for (e in ayat) {
                    card.addView(B4.text(c, e.title + ": " + e.body, 18f, B4.ink(c, B4.Pal.NEW), bold = true))
                    card.addView(B4.text(c, "المصدر: " + e.source, 10.5f, B4.muted(c, B4.Pal.NEW)))
                }
                S.note(c, card, "الآيات بتيجي من مصحف التطبيق نفسه بمصدرها، مش مكتوبة هنا.")
            }
        }

        card.addView(B4.button(c, if (p.getBool("s426_lvl_" + (level + 1), false)) "المستوى مكتمل ✓" else "علّم المستوى كمكتمل") {
            p.putBool("s426_lvl_" + (level + 1), true)
            S.info(requireContext(), "تم", "المستوى اتعلّم كمكتمل.")
            reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "بيانات لغة محلية · الأشكال من ملف بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مسار الحروف", "ITM-0427 · من الحرف للآية")
        col = c0
        level = (arguments?.getInt("level", 0) ?: 0).coerceIn(0, stages.size - 1)
        reload()
        return sv
    }

    companion object {
        fun new(level: Int): Sys427 = Sys427().apply { arguments = Bundle().apply { putInt("level", level) } }
    }
}
