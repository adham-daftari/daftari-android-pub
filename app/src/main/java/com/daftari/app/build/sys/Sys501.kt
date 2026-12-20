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
 * ITM-0501 — شرح مبسّط لرصد الشمس، مع تنبيه عدم النظر المباشر، وعمل في ساعات النهار فقط
 * وإخبار المستخدم بذلك في الليل.
 *
 * الشاشة بتقرا مواقيت اليوم من `PrayerEngine` نفسه (مش من أسماء مكتوبة بالإيد)، فحالة
 * «نهار/ليل» محسوبة من مواقيت المستخدم على جهازه.
 */
class Sys501 : Fragment() {
    private lateinit var col: LinearLayout

    /** نهار · ليل · غير معروف — من غير ما نخترع حالة لما المواقيت مش محسوبة. */
    private fun phase(prefs: Prefs): String {
        return try {
            val t = PrayerEngine.timesFor(prefs, java.time.LocalDate.now())
            if (t.size < 4) "غير معروف" else {
                val now = com.daftari.app.U.nowMinutes()
                fun m(p: String): Int = t[p]?.let { PrayerEngine.dateWithOffset(prefs, p, it).hours * 60 + PrayerEngine.dateWithOffset(prefs, p, it).minutes } ?: 0
                val sunrise = m(PrayerEngine.PRAYERS[1])
                val maghrib = m(PrayerEngine.FIVE[3])
                if (now in sunrise..maghrib) "نهار" else "ليل"
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); "غير معروف" }
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val prefs = Prefs(c)
        val phaseNow = phase(prefs)
        val s = S.section(c, col, "رصد الشمس", "شرح مبسّط · بلا نظر مباشر", "◈")
        S.kv(c, s, "الحالة الآن", when (phaseNow) { "نهار" -> "نهار — الرصد ممكن"; "ليل" -> "ليل — الرصد مقفول"; else -> "غير معروف — المواقيت مش محسوبة" },
            bold = true, color = if (phaseNow == "نهار") B4.ok(c) else B4.bad(c))
        S.note(c, s, "الشاشة بتشتغل في ساعات النهار بس، وبالليل بتقولك كده بدل ما تسيبك تحاول.")

        val warn = B4.card(c, col)
        B4.cardHead(c, warn, "تنبيه أمان", "اقرأه قبل أي محاولة", "◇")
        warn.addView(B4.text(c, "· ما تبصّش للشمس مباشرة — ولا ثانية واحدة، ولا بنظارة شمس.", 13f, B4.bad(c), bold = true))
        warn.addView(B4.text(c, "· الرصد بيحتاج وسيلة آمنة (سطح عاكس أو مرشح مخصص للرصد).", 13f, B4.ink(c, B4.Pal.NEW)))
        warn.addView(B4.text(c, "· لو مش متأكد إن الوسيلة آمنة، متعملش الرصد.", 13f, B4.ink(c, B4.Pal.NEW)))

        val how = B4.card(c, col)
        B4.cardHead(c, how, "الطريقة ببساطة", "ثلاث خطوات", "◇")
        how.addView(B4.text(c, "1 · حدد موعدًا قبل الشروق أو قبل الغروب (الطرف الأسهل رصدًا).", 12.5f, B4.ink(c, B4.Pal.NEW)))
        how.addView(B4.text(c, "2 · سجّل الوقت اللي شفت فيه الطرف أو اختفى.", 12.5f, B4.ink(c, B4.Pal.NEW)))
        how.addView(B4.text(c, "3 · سجّل صفاء الجو وملاحظتك، عشان تقارن بعدين.", 12.5f, B4.ink(c, B4.Pal.NEW)))

        if (phaseNow != "نهار") {
            val off = B4.card(c, col)
            B4.cardHead(c, off, "الرصد مقفول الآن", "بيرجع في النهار", "◇")
            S.kv(c, off, "السبب", "الشمس تحت الأفق — مفيش رصد", bold = true)
        } else {
            col.addView(B4.button(c, "افتح دفتر الرصد") {
                S2.go(com.daftari.app.build.pray.PrayDawn())
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        }

        B4.footer(c, col, "المواقيت من محرك التطبيق · مفيش بيانات شمس محسوبة هنا")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "رصد الشمس", "ITM-0501 · أمان وفترة")
        col = c0
        reload()
        return sv
    }
}
