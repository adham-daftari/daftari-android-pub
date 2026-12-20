package com.daftari.app.build.sys

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb

/**
 * ITM-0532 — وضع تنقل صوتي بالإيماءات يعتمد على قارئ الشاشة المدمج.
 *
 * مساحة كبيرة بتاخد كل الشاشة: سحب يمين/شمال = الآية السابقة/التالية،
 * سحب فوق/تحت = السورة التالية/السابقة. كل حركة بتتعلن بصوت قارئ الشاشة،
 * وفي أزرار بديلة بنفس الوظايف لو الإيماءات مش متاحة.
 *
 * مفيش محرك صوت جوه التطبيق: الصوت من قارئ الشاشة في النظام.
 */
class Quran53Voice : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var ayah = 1
    private var pad: View? = null

    private fun count(s: Int): Int = try { QuranDb.ayahCount(requireContext(), s) } catch (e: Throwable) { 0 }

    private fun text(s: Int, a: Int): String = try {
        QuranDb.ayahs(requireContext(), s).firstOrNull { it.first == a }?.second ?: ""
    } catch (e: Throwable) { "" }

    private fun speak(msg: String) {
        try { pad?.announceForAccessibility(msg) } catch (e: Throwable) { }
    }

    private fun label(): String {
        val total = count(sura)
        val t = text(sura, ayah)
        val head = "آية " + SA.d(requireContext(), ayah.toString()) + " من " + SA.d(requireContext(), total.toString()) +
                " في سورة " + QKit.suraName(sura)
        return if (t.isBlank()) head else head + ". " + t
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s0 = S.section(c, col, "المساحة", "اسحب في أي اتجاه", "✋")
        val area = B4.text(c, text(sura, ayah).ifBlank { "—" }, 18f, B4.ink(c, B4.Pal.NEW), false, true)
        area.setPadding(B4.dp(c, 16), B4.dp(c, 40), B4.dp(c, 16), B4.dp(c, 40))
        area.contentDescription = label()
        area.isFocusable = true
        var downX = 0f; var downY = 0f
        area.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; true }
                MotionEvent.ACTION_UP -> {
                    val dx = e.x - downX; val dy = e.y - downY
                    if (Math.abs(dx) > Math.abs(dy)) {
                        if (dx > B4.dp(c, 60)) step(1) else if (dx < -B4.dp(c, 60)) step(-1)
                    } else {
                        if (dy > B4.dp(c, 60)) changeSura(-1) else if (dy < -B4.dp(c, 60)) changeSura(1)
                    }
                    v.performClick()
                    true
                }
                else -> true
            }
        }
        pad = area
        s0.addView(area)
        S.kv(c, s0, "الموضع", "آية " + SA.d(c, ayah.toString()) + " من " + SA.d(c, count(sura).toString()) + " · " + QKit.suraName(sura))

        val s1 = S.section(c, col, "بدائل الأزرار", "الشغل نفسه متاح من الأزرار", "▭")
        val r1 = B4.hrow(c)
        val prev = B4.button(c, "السابقة", false) { step(-1) }
        prev.contentDescription = "زر: الآية السابقة"
        val next = B4.button(c, "التالية", true) { step(1) }
        next.contentDescription = "زر: الآية التالية"
        r1.addView(prev); r1.addView(next)
        s1.addView(r1)
        val r2 = B4.hrow(c)
        val ps = B4.button(c, "سورة قبل", false) { changeSura(-1) }
        ps.contentDescription = "زر: السورة السابقة"
        val ns = B4.button(c, "سورة بعد", false) { changeSura(1) }
        ns.contentDescription = "زر: السورة التالية"
        r2.addView(ps); r2.addView(ns)
        s1.addView(r2)
        val again = B4.button(c, "أعد الوصف", false) { speak(label()) }
        again.contentDescription = "زر: يعيد قراءة وصف الآية الحالية"
        s1.addView(again)

        val s2 = S.section(c, col, "الإيماءات", "", "⇄")
        S.kv(c, s2, "سحب يمين", "الآية التالية")
        S.kv(c, s2, "سحب شمال", "الآية السابقة")
        S.kv(c, s2, "سحب لفوق", "السورة التالية")
        S.kv(c, s2, "سحب لتحت", "السورة السابقة")
        S.note(c, s2, "لو قارئ الشاشة شغال بوضع اللمس، ممكن ياخد السحب لنفسه — ساعتها استخدم الأزرار البديلة.")

        B4.footer(c, col, "الوضع ده بيستخدم قارئ الشاشة المدمج. مفيش صوت جوه التطبيق، ومفيش تحميل أصوات.")
    }

    private fun step(d: Int) {
        val total = count(sura)
        val n = ayah + d
        if (total > 0 && n in 1..total) { ayah = n; reload(); speak(label()) }
        else if (d > 0 && sura < 114) { sura += 1; ayah = 1; reload(); speak(label()) }
        else if (d < 0 && sura > 1) { sura -= 1; ayah = count(sura).coerceAtLeast(1); reload(); speak(label()) }
    }

    private fun changeSura(d: Int) {
        sura = ((sura - 1 + d + 114) % 114) + 1
        ayah = 1
        reload()
        speak("سورة " + QKit.suraName(sura) + "، " + SA.d(requireContext(), count(sura).toString()) + " آية")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "تنقل صوتي بالإيماءات", "ITM-0532 · بقارئ الشاشة المدمج", "")
        col = cc
        reload()
        return sc
    }
}
