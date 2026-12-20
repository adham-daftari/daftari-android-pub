package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-131 — محاذاة بالكشيدة وعدم قص التشكيل واختبار الشدة المركبة.
 *
 * اللي كان: `Typography` بيتعامل مع التشكيل، و`Kashida` موجود في المشروع.
 * اللي هنا: المحاذاة **مقيسة** قدام المستخدم — العرض قبل وبعد، وهل اتضافت كشيدة
 * فعلًا، وسطر زايد تحت العنوان عشان الشدة والحركات ما تتقصّش.
 *
 * الأرقام كلها من `Paint.measureText` الحقيقي على خط الشاشة، مش تقدير.
 */
class Sys131 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        SB.banner(c, col, "العرض قبل وبعد المحاذاة مقيس بالخط نفسه — والكشيدة بتتوزّع على الفراغات", B4.blue(c, B4.Pal.NEW))

        val title = "سورة الفاتحة"
        val tv = B4.text(c, title, 20f, B4.ink(c, B4.Pal.NEW), bold = true)
        val p = tv.paint
        val target = B4.dp(c, 280).toFloat()
        val before = p.measureText(title)
        val justified = com.daftari.app.ui.design.Typography.justifyTitle(p, title, target)
        val after = p.measureText(justified)

        val s = S.section(c, col, "المحاذاة", "العنوان على عرض محدّد", "◧")
        SB.kv(c, s, "العرض المستهدف", SB.f(c, "%.0f px", target))
        SB.kv(c, s, "قبل", SB.f(c, "%.0f px", before))
        SB.kv(c, s, "بعد", SB.f(c, "%.0f px", after), B4.gold(c))
        SB.kv(c, s, "الفرق", SB.f(c, "%.0f px", after - before))
        SB.kv(c, s, "فيه كشيدة؟", if (com.daftari.app.ui.design.Kashida.hasKashida(justified)) "أيوه" else "لأ", B4.ok(c))

        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            setPadding(B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        box.addView(B4.text(c, "قبل:", 10.5f, B4.muted(c, B4.Pal.NEW)))
        box.addView(B4.text(c, title, 20f, B4.ink(c, B4.Pal.NEW), bold = true))
        box.addView(B4.text(c, "بعد:", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        box.addView(B4.text(c, justified, 20f, B4.ink(c, B4.Pal.NEW), bold = true))
        s.addView(box)

        val k = S.section(c, col, "الكشيدة على فراغات", "بحد أقصى لكل فراغ", "▤")
        val k1 = com.daftari.app.ui.design.Kashida.justify(title, { str -> p.measureText(str) }, target, 1)
        val k2 = com.daftari.app.ui.design.Kashida.justify(title, { str -> p.measureText(str) }, target, 2)
        SB.kv(c, k, "كشيدة واحدة لكل فراغ", SB.f(c, "%.0f px", p.measureText(k1)))
        SB.kv(c, k, "كشيدتان لكل فراغ", SB.f(c, "%.0f px", p.measureText(k2)))
        k.addView(B4.text(c, k2, 20f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 8), 0, 0) })

        val sh = S.section(c, col, "الشدة المركبة والتشكيل", "السطر بياخد مسافة زيادة عشان ما يتقصّش", "◉")
        val shadda = "مُحَمَّدٌ الله"
        val tv2 = B4.text(c, shadda, 22f, B4.ink(c, B4.Pal.NEW), bold = true)
        val extra = com.daftari.app.ui.design.Typography.titleExtraSpacingSp(22f)
        SB.kv(c, sh, "عرض النص المشكّل", SB.f(c, "%.0f px", tv2.paint.measureText(shadda)))
        SB.kv(c, sh, "مسافة إضافية تحت السطر", SB.f(c, "%.1f sp", extra), B4.gold(c))
        val shBox = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 12)
            setPadding(B4.dp(c, 10), B4.dp(c, 6), B4.dp(c, 10), B4.dp(c, 6))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        shBox.addView(B4.text(c, shadda, 22f, B4.ink(c, B4.Pal.NEW), bold = true, amiri = true).apply { gravity = Gravity.CENTER })
        sh.addView(shBox)
        S.note(c, sh, "الشدة والحركات بترسم فوق الحرف، فلو ارتفاع السطر مساوي لحجم الخط بالظبط بتتقصّ من فوق. المسافة الإضافية دي بتغطيها.")

        val r = S.section(c, col, "الحد", "اللي مش متحقق", "⚑")
        S.note(c, r, "المحاذاة بالكشيدة بتتعامل مع العربية بس. النص المختلط (عربي + لاتيني) بيتعزل بـU.bidi قبل القياس — الشاشة دي بتقيس العربية الخالصة.")
        B4.footer(c, col, "المحاذاة والتشكيل بأرقام مقيسة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الكشيدة والتشكيل", "محاذاة بالعرض · عدم قص الشدة")
        col = c0; reload(); return sv
    }
}
