package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-26 — ترتيب أقسام الرئيسية: **ثابت، مش كنترول**.
 *
 * ٢٠ ديسمبر ٢٠٢٦ — الكنترول اتشال بقرار: المستخدم طلب إن التابات تفضل زي ما هي والمزيد
 * آخر واحد، فمفيش ترتيب بيتغيّر أصلًا. زرار بيحفظ ترتيب والرئيسية ما بتتغيّرش أسوأ من
 * إنه ما يكونش موجود. الشاشة بقت **تعرض** الترتيب الفعلي بس، والمفتاح `s26_sections`
 * سايبه في التخزين زي ما هو (مش بيتكتب من هنا تاني) لحد ما يتقرر يتشال خلاص.
 */
class Sys26 : Fragment() {
    private lateinit var col: LinearLayout

    private val sections = listOf(
        "prayer" to "المواقيت والأذان",
        "texts" to "آية وحديث اليوم",
        "progress" to "شريط إنجاز اليوم",
        "units" to "شبكة الوحدات"
    )

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **المفتاح `s26_sections` اتشال من الشجرة.**
     *
     * كان بيتقرا هنا ومفيش حاجة بتكتبه. والكتابة كانت هتبقى وعد كاذب: الرئيسية نفسها
     * مش بتقرا أي ترتيب — ترتيبها ثابت في كودها. وقرار صاحب التطبيق (من محادثته عن
     * تخصيص التابات): «سيبها زي ما هي والمزيد آخر». فالترتيب **ثابت بقرار**، والشاشة
     * بتقول ده صريح — مش بتوعد بتغيير مش موجود.
     */
    private fun order(c: android.content.Context): MutableList<String> =
        sections.map { it.first }.toMutableList()

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = order(c)

        val s = S.section(c, col, "ترتيب الأقسام", "ثابت — مفيش إعادة ترتيب", "▤")
        cur.forEachIndexed { idx, key ->
            val name = sections.firstOrNull { it.first == key }?.second ?: key
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            row.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + name, 13f, B4.ink(c), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "ثابت", 11f, B4.muted(c)))
            s.addView(row)
            B4.hr(c, s, 0, 0)
        }
        S.note(c, s, "الترتيب ده هو ترتيب الرئيسية نفسه. مفيش سهم ولا سحب: الشاشة بتقول الوضع " +
            "زي ما هو بدل ما توعد بتغيير مش موجود.")
        B4.footer(c, col, "الرأس والمواقيت أول حاجة · المزيد آخر واحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ترتيب الرئيسية", "SYS-26 · ترتيب الأقسام")
        col = c0; reload(); return sv
    }
}
