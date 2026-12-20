package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0528 — حلقة ذكر تُغلق بمجموع.
 *
 * كل اللي بيتحسب داخل الحلقة **بيتنسى عند الإغلاق**، وما بيتخزّن إلا **مجموع المستخدم** في سجله.
 * أذونات القرب مكتوبة بشرح واضح، و**بين الأجهزة مؤجل** بقرار المالك (التطبيق شخصي على جهاز واحد)،
 * فالحلقة هنا على جهاز واحد وبتغلق بمجموع.
 */
class Sys528 : Fragment() {
    private lateinit var col: LinearLayout
    private var count = 0
    private var open = false

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val log = S.store(c, "s528").list()
        val s = S.section(c, col, "حلقة تُغلق بمجموع", "ما في الحلقة ينسى · يبقى المجموع", "◈")
        S.kv(c, s, "الحلقة", if (open) "مفتوحة" else "مقفولة", bold = true,
            color = if (open) B4.gold(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "العدّاد الحالي", if (count == 0) "لا شيء" else S2.n(count), bold = true)
        S.kv(c, s, "المجاميع المحفوظة", S2.n(log.size), bold = true)
        S.note(c, s, "المجاميع بس اللي بتتحفظ. عدّاد الحلقة نفسه بيتمسح عند الإغلاق — ده نص البند.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "الحلقة", "افتح · سبّح · اقفل", "◇")
        val big = B4.text(c, S2.n(count), 64f, B4.ink(c, B4.Pal.NEW), bold = true)
        big.gravity = android.view.Gravity.CENTER
        card.addView(big, LinearLayout.LayoutParams(-1, -2))
        if (!open) {
            card.addView(B4.button(c, "افتح حلقة جديدة") { count = 0; open = true; reload() },
                LinearLayout.LayoutParams(-1, -2))
        } else {
            card.addView(B4.button(c, "سبّح") { count++; reload() },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            card.addView(B4.button(c, "اقفل وامسح التفاصيل", filled = false) {
                val o = JSONObject()
                o.put("total", count)
                o.put("d", java.time.LocalDate.now().toString() + " " + java.time.LocalTime.now().withNano(0).toString())
                S.store(requireContext(), "s528").add(o)
                count = 0
                open = false
                S.info(requireContext(), "اتقفلت", "المجموع اتحفظ، وتفاصيل الحلقة اتمسحت.")
                reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        val perm = B4.card(c, col)
        B4.cardHead(c, perm, "أذونات القرب", "شرح قبل أي طلب", "◇")
        S.kv(c, perm, "الحالة", "مش مطلوبة — الحلقة على جهاز واحد", bold = true)
        S.kv(c, perm, "بين الأجهزة", "مؤجل بقرار المالك", bold = true, color = B4.gold(c))
        S.note(c, perm, "لو اشتغلت بين الأجهزة بعدين، هتطلب إذن البلوتوث والقرب بشرح، وباختيار صريح منك — مش تلقائي.")

        val hist = B4.card(c, col)
        B4.cardHead(c, hist, "سجل المجاميع", "بلا تفاصيل", "◇")
        if (log.isEmpty()) S.empty(c, hist, "مفيش مجاميع بعد")
        for (o in log.reversed().take(12)) S.kv(c, hist, o.optString("d"), S2.n(o.optInt("total", 0)))

        B4.footer(c, col, "جهاز واحد · المجموع بس بيتحفظ")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حلقة تُغلق", "ITM-0528 · مجموع بلا تفاصيل")
        col = c0
        reload()
        return sv
    }
}
