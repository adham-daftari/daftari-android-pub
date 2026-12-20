package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine

/**
 * ITM-0543 — حمية الشاشة وقت العبادة (اختياري).
 *
 * **اللي بيحصل فعلًا:** إشعار محلي قبل كل صلاة، وتسجيل إنك التزمت. التطبيق **مش بيقفل
 * الشاشة ولا بيمنع تطبيقات تانية** — ده محتاج إذن «الوصول» أو صلاحية مدير الجهاز،
 * ومش هطلبه من غير سبب. الاختيار بيقفله المستخدم بنفسه، والشاشة بتقول ده صريح.
 */
class Sys543 : Fragment() {
    private lateinit var col: LinearLayout

    private fun windowNow(prefs: Prefs): String = try {
        val t = PrayerEngine.timesFor(prefs, java.time.LocalDate.now())
        val now = com.daftari.app.U.nowMinutes()
        var out = "مفيش صلاة قريبة"
        for (p in PrayerEngine.FIVE) {
            val d = t[p]?.let { PrayerEngine.dateWithOffset(prefs, p, it) } ?: continue
            val m = d.hours * 60 + d.minutes
            if (m >= now && m - now <= 20) out = p + " بعد " + S2.n(m - now) + " دقيقة"
        }
        out
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); "غير معروف" }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val on = p.getBool("s543_on", false)
        val kept = p.getInt("s543_kept", 0)
        val s = S.section(c, col, "حمية الشاشة وقت العبادة", "اختياري · إشعار وتسجيل", "◈")
        S.kv(c, s, "الحالة", if (on) "مفعّلة" else "مقفولة", bold = true, color = if (on) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "الصلاة القريبة", windowNow(Prefs(c)), bold = true)
        S.kv(c, s, "مرات التزمت", S2.n(kept), bold = true)
        S.note(c, s, "التطبيق ما بيقفلش شاشتك ولا بيمنع تطبيقات. الإشعار بيقول لك «وقت الصلاة» ويسجّل إنك التزمت — القرار بيدك.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "الإعداد", "قبل كل صلاة", "◇")
        // ٢٠ ديسمبر ٢٠٢٦ — التوجل اتخفي: المفتاح مكانش بيقراه حد، والوعد «إشعار قبل الصلاة»
        // مش متحقق. كنترول مخفي أهون من كنترول كذاب — لحد ما يتوصل.
        B4.text(c, "الحمية مش مفعّلة في النسخة دي: الإشعار المجدول قبل الصلاة لسه ما اتبناش.", 12.5f, B4.muted(c, B4.Pal.NEW))
        card.addView(B4.button(c, "سجّل التزام اليوم") {
            p.putInt("s543_kept", kept + 1)
            S.info(requireContext(), "تم", "التزام النهارده اتسجّل.")
            reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        card.addView(B4.button(c, "صفّر العداد", filled = false) {
            p.putInt("s543_kept", 0); reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })

        val why = B4.card(c, col)
        B4.cardHead(c, why, "ليه ما بنقفلش الشاشة", "حدّ تقني حقيقي", "◇")
        why.addView(B4.text(c, "قفل الشاشة أو منع تطبيقات تانية محتاج إذن «الوصول» (Accessibility) أو مدير الجهاز.", 12.5f, B4.ink(c, B4.Pal.NEW)))
        why.addView(B4.text(c, "الأذونات دي بتفتح قراءة كل حاجة على الشاشة، ومش هطلبها لبند اختياري.", 12.5f, B4.ink(c, B4.Pal.NEW)))
        why.addView(B4.text(c, "البديل: إشعار محلي + تسجيل التزام. ده اللي اتعمل.", 12.5f, B4.gold(c), bold = true))

        B4.footer(c, col, "إشعار وتسجيل · بلا أذونات خطرة")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حمية الشاشة", "ITM-0543 · اختياري")
        col = c0
        reload()
        return sv
    }
}
