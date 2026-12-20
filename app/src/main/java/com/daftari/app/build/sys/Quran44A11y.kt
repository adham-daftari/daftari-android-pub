package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb

/**
 * ITM-0446 — قارئ الشاشة: وصف الأزرار والأقسام، وتسمية الآيات بأرقامها.
 *
 * الشاشة دي بتشتغل مع TalkBack المدمج في النظام: كل زر وكل قسم ليه `contentDescription`
 * بيقول اسمه ووظيفته، والآية بتتسمى برقمها ورقم سورتها وعدد آيات السورة.
 * مفيش محرك صوت جوه التطبيق — الصوت من قارئ الشاشة نفسه.
 */
class Quran44A11y : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var ayah = 1

    private fun text(s: Int, a: Int): String = try {
        QuranDb.ayahs(requireContext(), s).firstOrNull { it.first == a }?.second ?: ""
    } catch (e: Throwable) { "" }

    private fun count(s: Int): Int = try { QuranDb.ayahCount(requireContext(), s) } catch (e: Throwable) { 0 }

    private fun announce(v: View, msg: String) {
        try { v.announceForAccessibility(msg) } catch (e: Throwable) { }
    }

    private fun label(): String {
        val total = count(sura)
        val t = text(sura, ayah)
        val head = "آية رقم " + SA.d(requireContext(), ayah.toString()) +
                " من سورة " + QKit.suraName(sura) +
                " — السورة فيها " + SA.d(requireContext(), total.toString()) + " آية"
        return if (t.isBlank()) head + ". نص الآية مش موجود في القاعدة." else head + ". " + t
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s0 = S.section(c, col, "الآية الحالية", "قارئ الشاشة بيقرا اللي تحت", "◉")
        val tv = B4.text(c, text(sura, ayah).ifBlank { "—" }, 19f, B4.ink(c, B4.Pal.NEW), false, true)
        tv.contentDescription = label()
        s0.addView(tv)
        S.kv(c, s0, "الموضع", "آية " + SA.d(c, ayah.toString()) + " من " + SA.d(c, count(sura).toString()) +
                " في " + QKit.suraName(sura))
        val listen = B4.button(c, "اقرا الوصف بصوت قارئ الشاشة", true) { announce(tv, label()) }
        listen.contentDescription = "زر: يقرا وصف الآية الحالية بصوت قارئ الشاشة"
        s0.addView(listen)

        val s1 = S.section(c, col, "تنقل", "زرّين كبار، كل واحد موصوف", "⇄")
        val row = B4.hrow(c)
        val prev = B4.button(c, "الآية السابقة", false) { move(-1) }
        prev.contentDescription = "زر: الآية السابقة"
        val next = B4.button(c, "الآية التالية", true) { move(1) }
        next.contentDescription = "زر: الآية التالية"
        row.addView(prev); row.addView(next)
        s1.addView(row)
        val row2 = B4.hrow(c)
        val ps = B4.button(c, "السورة السابقة", false) { sura = if (sura > 1) sura - 1 else 114; ayah = 1; reload(); announce(row2, "سورة " + QKit.suraName(sura)) }
        ps.contentDescription = "زر: السورة السابقة"
        val ns = B4.button(c, "السورة التالية", false) { sura = if (sura < 114) sura + 1 else 1; ayah = 1; reload(); announce(row2, "سورة " + QKit.suraName(sura)) }
        ns.contentDescription = "زر: السورة التالية"
        row2.addView(ps); row2.addView(ns)
        s1.addView(row2)
        s1.addView(B4.button(c, "اختار سورة ورقم آية", false) {
            S.ask(c, "الموضع", listOf("السورة (رقم)" to sura.toString(), "الآية (رقم)" to ayah.toString()), setOf(0, 1)) { v ->
                val s = S.num(v.getOrElse(0) { "1" }).toInt()
                val a = S.num(v.getOrElse(1) { "1" }).toInt()
                if (s in 1..114 && a > 0) { sura = s; ayah = a.coerceAtMost(count(s).coerceAtLeast(1)); reload() }
                else S.note(c, col, "سورة 1–114 وآية أكبر من صفر.")
            }
        })

        val s2 = S.section(c, col, "وصف الشاشة", "اللي بيسمعه قارئ الشاشة في كل قسم", "☰")
        S.kv(c, s2, "قسم 1", "الآية الحالية — نصها ورقمها ورقم سورتها وعدد آيات السورة")
        S.kv(c, s2, "قسم 2", "تنقل — أربع أزرار: السابقة، التالية، السورة السابقة، السورة التالية")
        S.kv(c, s2, "قسم 3", "وصف الشاشة — القسم اللي انت فيه دلوقتي")
        S.note(c, s2, "كل زر هنا ليه وصف مستقل بيبدأ بـ«زر:» عشان قارئ الشاشة يفرّقه عن النص العادي.")

        B4.footer(c, col, "الشاشة بتستخدم قارئ الشاشة المدمج في النظام. لو قارئ الشاشة مقفول، الوصف بيتسجل بس مش بيتقرا.")
    }

    private fun move(d: Int) {
        val total = count(sura)
        val n = ayah + d
        if (total > 0 && n in 1..total) { ayah = n; reload() }
        else if (d > 0 && sura < 114) { sura += 1; ayah = 1; reload() }
        else if (d < 0 && sura > 1) { sura -= 1; ayah = count(sura); reload() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "قراءة بقارئ الشاشة", "ITM-0446 · وصف الأزرار وتسمية الآيات", "")
        col = cc
        reload()
        return sc
    }
}
