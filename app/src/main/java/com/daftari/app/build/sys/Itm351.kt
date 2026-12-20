package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0351 — لغات الواجهة الثمانية، ودعم الأرقام العربية والهندية.
 *
 * اللي كان: عربي + RTL، ولغات تانية لأ. اللي هنا: الثمانية مسجّلين في محرك واحد
 * ([SysBLang]) باتجاه كل لغة وحالة ترجمتها، ونظام الأرقام بيتظبط من نفس الشاشة.
 *
 * **مش بترجم بمترجم آلي وأقول معتمد.** العربي والإنجليزي مكتوبين، والستة الباقية
 * معلَّمة `TODO(ترجمة)` لحد ما مترجم يكتبها — والرقم في الشاشة بيقول كام مفتاح
 * مترجم فعلًا لكل لغة.
 */
class Itm351 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = SysBLang.code(c)
        val digits = com.daftari.app.data.Prefs(c).arabicDigits

        val head = SB.n(c, SysBLang.totalKeys().toLong())
        SB.banner(c, col, "مفاتيح الواجهة المعروفة: " + head + " — والعربي والإنجليزي بس هما اللي مكتوبين.", B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "اللغات", "8 لغات · اتجاهها · حالة ترجمتها", "⌂")
        B4.tableHead(c, s, listOf("اللغة", "الاتجاه", "مترجم", "الحالة"))
        SysBLang.locales.forEach { loc ->
            val cov = SysBLang.coverage(loc.code)
            val covText = SB.n(c, cov.toLong())
            B4.tableRow(c, s, listOf(loc.name + " (" + loc.code + ")", if (loc.rtl) "RTL" else "LTR", covText, loc.status))
        }
        SB.kv(c, s, "اللغة الحالية", cur + " — " + SysBLang.dir(c), B4.gold(c))
        S.note(c, s, "الاتجاه بيتغيّر مع اللغة (العربي والأردي RTL والباقي LTR). الترجمة بتتحسب من جدول المفاتيح، مش من عدد اللغات.")

        val pick = S.section(c, col, "اختيار اللغة", "بيتحفظ على الجهاز", "◉")
        val codes = SysBLang.locales.map { it.code }
        val labels = SysBLang.locales.map { if (it.code == "ar") "العربية" else it.code }
        val row = S.seg(c, labels, codes.indexOf(cur).coerceAtLeast(0)) { i ->
            SysBLang.setCode(c, codes[i]); reload()
        }
        pick.addView(row)
        S.note(c, pick, "الشاشة دي بتسجّل اختيارك وبتعرض اتجاه الكتابة. تغيير اتجاه التطبيق كله بيحتاج إعادة تشغيل بعد ما الاختيار يتطبق.")

        val d = S.section(c, col, "الأرقام", "غربية 123 أو هندية 0123", "▦")
        B4.row(c, d, "الأرقام الهندية", if (digits) "مفعّلة" else "مقفولة", B4.toggle(c, digits))
        d.getChildAt(d.childCount - 1).setOnClickListener {
            val v = !digits
            com.daftari.app.data.Prefs(c).arabicDigits = v
            com.daftari.app.U.arabicMode = v
            reload()
        }
        val sample = "المواقيت: 05:09 · 12:31 · 18:44"
        SB.kv(c, d, "بالغربية", com.daftari.app.U.digits(sample, false)) // digits-ok: مقارنة النظامين مقصودة هنا
        SB.kv(c, d, "بالهندية", com.daftari.app.U.digits(sample, true)) // digits-ok: مقارنة النظامين مقصودة هنا
        S.note(c, d, "قرار المستخدم المسجّل: الأرقام الغربية 1 2 3 4 هي الافتراضي، والهندية اختيار. الاختيار بيحفظ في Prefs.arabicDigits وبيقراه U.digits في كل عرض.")
        B4.footer(c, col, "8 لغات مسجّلة · مترجم واحد ومعلَن")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "لغات الواجهة", "ثمانية مسجّلين · والأرقام بنظامين")
        col = c0; reload(); return sv
    }
}
