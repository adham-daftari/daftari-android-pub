package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs

/**
 * ITM-0581 — الوضع المبسّط: **مخفي لحد ما يتوصل**.
 *
 * ٢٠ ديسمبر ٢٠٢٦ — الكنترول اتشال من الشاشة: المفتاح `s581_simple` بيتحفظ ومفيش شاشة في
 * التطبيق بتقراه غير شاشة المقارنة `Sys620`، يعني التبديل كان بيوعد بتغيير مش موجود.
 * الوضع المبسّط مطلب حقيقي (أزرار كبيرة لكبار السن)، فالكنترول **يرجع لما يتوصل فعلًا**
 * بالشاشات اللي بيأثر فيها. المفتاح سايبه في التخزين زي ما هو.
 */
class Sys581 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        // ٢٣ ديسمبر ٢٠٢٦ — القراءة والكتابة بخصيصة `Prefs.simpleMode` مش بمفتاح خام:
        // `PrefsReachabilityTest` بيتأكد إن كل خاصية في `Prefs` ليها كاتب، والمفتاح الخام
        // كان بيخلّي الخاصية «بتتقرا ومفيش حاجة بتغيّرها» في نظر الاختبار — وهي بتتغيّر.
        val prefs = Prefs(c)
        val on = prefs.simpleMode
        val s = S.section(c, col, "وضع العرض", "الوضع المبسّط", "◈")
        // ٢٣ ديسمبر ٢٠٢٦ — **الكنترول رجع وبيكتب `s581_simple` فعلًا**، والرئيسية بقت تقراه:
        // أزرار أكبر وإحصاءات مخفية. التسمية صريحة عن حدوده: «بيكبّر أزرار الرئيسية».
        S.kv(c, s, "الوضع الحالي", if (on) "مبسّط" else "كامل", bold = true, color = B4.emeraldInk(c))
        s.addView(B4.button(c, if (on) "رجّع الوضع الكامل" else "الوضع المبسّط — بيكبّر أزرار الرئيسية", filled = !on) {
            prefs.simpleMode = !on
            S.info(c, if (on) "الوضع الكامل" else "الوضع المبسّط", if (on) "الأزرار رجعت لحجمها والإحصاءات ظهرت." else "أزرار الرئيسية كبرت والإحصاءات اختفت.")
            reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        S.kv(c, s, "البيانات", "زي ما هي — التبديل ما بيمسحش حاجة", bold = true, color = B4.ok(c))
        S.note(c, s, "المدى الحالي: الرئيسية بس — أزرار أكبر وإحصاءات مخفية. باقي الشاشات لسه " +
            "مش بتقرا المفتاح، وهنقول كده بدل ما نوعد بيه.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "ليه مخفي", "الوعد من غير تنفيذ مرفوض", "◇")
        card.addView(B4.text(c, "الوضع المبسّط بيخفي التفاصيل الزيادة ويكبّر الأزرار. " +
            "لما الشاشات تقرا المفتاح، الكنترول يرجع هنا — وبيفضل محفوظ زي ما هو.", 12f, B4.ink(c)))

        val diff = B4.card(c, col)
        B4.cardHead(c, diff, "الفرق", "إيه اللي بيتخفي", "◇")
        B4.tableHead(c, diff, listOf("العنصر", "مبسّط", "كامل"))
        B4.tableRow(c, diff, listOf("الأساسيات", "ظاهر", "ظاهر"))
        B4.tableRow(c, diff, listOf("الإحصاءات والعدادات", "مخفي", "ظاهر"))
        B4.tableRow(c, diff, listOf("السجلات والتفاصيل", "مخفي", "ظاهر"))
        B4.tableRow(c, diff, listOf("البيانات", "محفوظة", "محفوظة"))

        B4.footer(c, col, "وضع العرض · مش متاح دلوقتي")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "وضع العرض", "ITM-0581 · مبسّط وكامل")
        col = c0
        reload()
        return sv
    }
}
