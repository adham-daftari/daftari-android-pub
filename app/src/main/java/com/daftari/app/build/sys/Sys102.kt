package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-102 — ثلاثة تخطيطات للرئيسية: هادئ، غني، مسجد.
 *
 * المعاينة بترسم الثلاثة بنفس مكوّنات التطبيق.
 *
 * ٢٣ ديسمبر ٢٠٢٦ — **`s102_home` مش مستخدم.** السطر ده كان بيقول إن المختار بيتحفظ في
 * `s102_home`، والمفتاح مش بيتكتب ولا بيتقرا في أي مكان في الشجرة. الكنترول اتشال
 * ٢٠ ديسمبر (الرئيسية ثابتة)، والشاشة معاينة بس — والفوتر بيقول كده صريح.
 * التعليق القديم كان بيوعد بحفظ مش موجود، والوعد اللي في الكود بيتقرا كحقيقة.
 */
class Sys102 : Fragment() {
    private lateinit var col: LinearLayout
    private val modes = listOf("هادئ", "غني", "مسجد")

    private fun mock(c: android.content.Context, mode: Int, on: Boolean): View {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = B4.rounded(c, if (mode == 2) B4.navy(c) else B4.cream(c), 18,
                if (on) B4.emeraldInk(c) else B4.line(c), if (on) 2 else 1)
            setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
            isClickable = true
        }
        val titleColor = if (mode == 2) B4.cream(c) else B4.ink(c)
        val subColor = if (mode == 2) B4.onNavySoft(c) else B4.muted(c)
        // ٢٥ ديسمبر ٢٠٢٦ — عنوان «مسجد» على الكحلي كان `gold()` = زمردي `#0F3D2E` = ١٫٥٤:١.
        box.addView(B4.text(c, modes[mode], 13f, if (mode == 2) B4.goldOnDark(c) else B4.blue(c), bold = true))
        when (mode) {
            0 -> {
                box.addView(B4.text(c, SA.d(c, "5:09 الفجر"), 20f, titleColor, bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
                listOf("آية اليوم", "وردك", "المهام").forEach {
                    box.addView(B4.text(c, "· " + it, 12f, subColor).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
                }
            }
            1 -> {
                box.addView(B4.text(c, SA.d(c, "5:09 الفجر · بعد 42 دقيقة"), 16f, titleColor, bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
                box.addView(B4.bar(c, 0.6f, 5).apply { layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 5)).apply { topMargin = B4.dp(c, 8) } })
                val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
                listOf("ورد", "مهام", "سبحة").forEach {
                    row.addView(B4.text(c, it, 11f, titleColor, bold = true).apply {
                        gravity = Gravity.CENTER
                        background = B4.rounded(c, B4.soft(c), 10)
                        setPadding(B4.dp(c, 8), B4.dp(c, 4), B4.dp(c, 8), B4.dp(c, 4))
                    }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
                }
                box.addView(row)
            }
            else -> {
                box.addView(B4.text(c, "﴿ إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَّوْقُوتًا ﴾",
                    14f, B4.cream(c), amiri = true).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
                // ٢٤ ديسمبر ٢٠٢٦ — **«النساء: 103» كانت بتتعرض «103: النساء»** في اللقطة.
                // الكود سليم؛ العيب إن رقم مجرّد جنب نقطتين في فقرة عربية بيتقفّل لليسار.
                // الشكل اللي أثبت نفسه في التطبيق هو **كلمة قبل الرقم** («آية ١٠٣ من سورة
                // النساء») — فبقى «سورة النساء · الآية 103».
                box.addView(B4.text(c, SA.d(c, "سورة النساء · الآية 103"), 10f, B4.goldOnDark(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                box.addView(B4.text(c, SA.d(c, "5:09 الفجر · 6:21 الشروق"), 12f, subColor).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            }
        }
        return box
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = 0

        // ٢٠ ديسمبر ٢٠٢٦ — الكنترول اتشال: الرئيسية ثابتة (قرار صاحب التطبيق: التابات زي ما هي).
        val s = S.section(c, col, "أشكال الرئيسية", "معاينة — الشكل الحالي ثابت", "▦")
        modes.forEachIndexed { idx, name ->
            s.addView(mock(c, idx, idx == cur))
        }

        val d = S.section(c, col, "الفرق بينهم", "الاختيار بيغيّر كثافة المحتوى بس", "◉")
        S.kv(c, d, "هادئ", "مواقيت وسطور قصيرة — أقل محتوى في الشاشة")
        S.kv(c, d, "غني", "كارت مواقيت + شريط إنجاز + اختصارات")
        S.kv(c, d, "مسجد", "خلفية كحلية وآية بخط المصحف في الرأس")
        S.note(c, d, "التخطيط مش بيغيّر أي بيانات ولا بيخفي وظيفة: نفس الوحدات ونفس الإعدادات في التلاتة.")
        // ٢٢ ديسمبر ٢٠٢٦ — **السطر ده كان بيوعد بحفظ، ومفيش حفظ.** الكنترول اتشال
        // ٢٠ ديسمبر والاختيار مش بيتكتب في أي مفتاح، فالجملة بقت كذبة صغيرة في شاشة
        // صادقة. الوعد اللي بيتقال للمستخدم لازم يكون حاصل.
        B4.footer(c, col, "معاينة بس — مفيش اختيار بيتحفظ، والشكل الحالي ثابت")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تخطيطات الرئيسية", "SYS-102 · هادئ · غني · مسجد")
        col = c0; reload(); return sv
    }
}
