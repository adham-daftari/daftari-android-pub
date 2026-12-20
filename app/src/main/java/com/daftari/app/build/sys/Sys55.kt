package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-55 — دعم عربي RTL كامل وإنجليزي عند الحاجة والنصوص المختلطة.
 *
 * اللي كان: RTL مدعوم، وإنجليزي لأ. اللي هنا: محرك لغة واحد ([SysBLang]) بيحدد
 * رمز اللغة واتجاهها، وترجمة مفاتيح الواجهة بالعربي والإنجليزي، وعزل الاتجاه
 * للنصوص المختلطة بـ`U.bidi` (الموجودة أصلًا في المشروع).
 *
 * الحد: ترجمة الشاشات كلها للإنجليزي محتاجة مترجم + تعديل كل شاشة تقرا المفتاح؛
 * الربط في `MainActivity` مكتوب في مؤجَّل.
 */
class Sys55 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val code = SysBLang.code(c)
        val cov = SysBLang.coverage(code)

        val s = S.section(c, col, "اللغة", "العربي أولًا — الإنجليزي اختياري", "⌂")
        s.addView(S.seg(c, listOf("العربية", "English"), if (code == "en") 1 else 0) { i ->
            SysBLang.setCode(c, if (i == 1) "en" else "ar")
            reload()
        })
        SB.kv(c, s, "رمز اللغة", code)
        SB.kv(c, s, "الاتجاه", SysBLang.dir(c), B4.gold(c))
        SB.kv(c, s, "مفاتيح مترجمة", SB.n(c, cov.toLong()) + " من " + SB.n(c, SysBLang.totalKeys().toLong()))
        SB.kv(c, s, "نموذج", SysBLang.t(c, "save") + " · " + SysBLang.t(c, "retry") + " · " + SysBLang.t(c, "offline"))

        val m = S.section(c, col, "النصوص المختلطة", "عربي + لاتيني + أرقام في سطر واحد", "◧")
        val raw = "النسخة 3.65.0 صدرت 2026-12-17 الساعة 09:41 (build 155)"
        m.addView(B4.text(c, "بدون عزل:", 11f, B4.muted(c, B4.Pal.NEW)))
        m.addView(B4.text(c, raw, 12.5f, B4.ink(c, B4.Pal.NEW)))
        m.addView(B4.text(c, "بعزل الاتجاه (U.bidi):", 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        m.addView(B4.text(c, com.daftari.app.U.bidi(raw), 12.5f, B4.ink(c, B4.Pal.NEW)))
        S.note(c, m, "العزل بيحط علامات اتجاه حول المقطع اللاتيني، فالرقم والكلمة ما يتفصلوش ولا يتقلبوا. الفرق بيبان أوضح لما الرقم يلتصق بعلامة ترقيم أو قوس.")

        val d = S.section(c, col, "الأرقام في النص المختلط", "نفس الرقم بالنظامين", "▦")
        val latin = com.daftari.app.U.digits("1234567890", false) // digits-ok: عرض مقصود للنظامين جنب بعضه
        val hindi = com.daftari.app.U.digits("1234567890", true) // digits-ok: عرض مقصود للنظامين جنب بعضه
        SB.kv(c, d, "غربية", latin)
        SB.kv(c, d, "هندية", hindi)
        S.note(c, d, "التحويل بيحصل وقت العرض عبر U.digits؛ النص في الكود بيفضل لاتيني. الأرقام اللي جوه اسم ملف أو كود بتفضل لاتينية دايمًا.")

        val t = S.section(c, col, "مفاتيح الواجهة", "العربي والإنجليزي مكتوبين", "☰")
        B4.tableHead(c, t, listOf("المفتاح", "العربية", "English"))
        SysBLang.keys().forEach { k ->
            B4.tableRow(c, t, listOf(k, SysBLang.arOf(k), SysBLang.enOf(k)))
        }
        S.note(c, t, "الست لغات الباقية (تركي · أردي · إندونيسي · فرنسي · بنغالي · ملايو) لسه من غير ترجمة — ومش مكتوبة بترجمة آلية على إنها معتمدة.")
        B4.footer(c, col, "محرك لغة واحد + عزل اتجاه")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "اللغة والاتجاه", "RTL كامل · إنجليزي · نصوص مختلطة")
        col = c0; reload(); return sv
    }
}
