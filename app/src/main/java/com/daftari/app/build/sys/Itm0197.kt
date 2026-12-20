package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0197 — وضع السيارة: وسائط صوتية آمنة على شاشة Android Auto.
 *
 * الشاشة بتقول الحقيقة عن الجهاز اللي هي شغالة عليه: هل خدمة الوسائط معلنة في الحزمة
 * المثبتة (`PackageManager.queryIntentServices`) وهل وصف السيارة معلن؟ مفيش ادعاء إن
 * الوضع شغال لما ما يكونش. والملفات اللي هتظهر في العربية هي نفس الملفات اللي سجل
 * التراخيص سمح بها — مفيش ملف بيتشغّل في السيارة باستثناء.
 */
class Itm0197 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val declared = SysCarMedia.declared(c)
        val desc = SysCarMedia.carDescPresent(c)
        val files = SysCarMedia.playable(c)
        val pick = SA.s(c, "s197_pick", "")

        val s = S.section(c, col, "الحالة على هذا الجهاز",
            if (declared) "الخدمة معلنة" else "مش متاح في النسخة المثبتة", "◈")
        if (!declared) {
            S.empty(c, s, "وضع السيارة مش متاح في النسخة المثبتة",
                "الشاشة بتتعرّف على الخدمة أول ما تتعلن في البناء الجاي — مش حاجة ناقصة عندك")
            S.note(c, s, "الفحص حقيقي: التطبيق بيسأل نظام أندرويد عن خدمة وسائط معلنة، مش بيفترض.")
        } else {
            S.kv(c, s, "خدمة الوسائط", "معلنة ومتاحة", bold = true, color = B4.ok(c))
            S.kv(c, s, "وصف السيارة", if (desc) "معلن" else "ناقص — السيارة مش هتلاقي التطبيق",
                bold = true, color = if (desc) B4.ok(c) else B4.bad(c))
        }
        S.kv(c, s, "ملفات مسموح بها", SA.d(c, files.size.toString()) + " ملف")

        val list = S.section(c, col, "اللي هيظهر في العربية", "نفس سجل التراخيص", "▤")
        if (files.isEmpty()) {
            S.empty(c, list, "مفيش ملف صوتي بترخيص مكتمل",
                "سجّل الملف في سجل التراخيص — والسيارة هتعرضه بعد كده")
            S.note(c, list, "الملف اللي ترخيصه ناقص ما بيظهرش في العربية، زي ما ما بيشغّلش في التطبيق.")
        } else {
            files.take(12).forEach { name ->
                val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
                row.addView(B4.text(c, name, 13f, B4.ink(c, B4.Pal.NEW), bold = name == pick),
                    LinearLayout.LayoutParams(0, -2, 1f))
                if (name == pick) row.addView(B4.goldPill(c, "الافتراضي"))
                row.isClickable = true
                row.setOnClickListener { SA.setS(c, "s197_pick", name); reload() }
                list.addView(row)
                B4.hr(c, list, 0, 0)
            }
            if (files.size > 12) S.note(c, list, "معروض " + SA.d(c, "12") + " من " + SA.d(c, files.size.toString()) +
                " — الباقي ظاهر في العربية كله.")
            S.note(c, list, if (pick.isBlank()) "اختر ملف ليكون الافتراضي؛ السيارة بتبدأ بيه أول ما تتوصل."
            else "الافتراضي: " + pick + ". دوس على أي ملف تغيّره.")
        }

        val r = S.section(c, col, "قواعد الشاشة الآمنة", "اللي السيارة بتفرضه", "◉")
        SysCarMedia.rules.forEach { (head, body) ->
            r.addView(B4.text(c, head, 13f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            r.addView(B4.text(c, body, 12f, B4.muted(c, B4.Pal.NEW)))
        }
        S.note(c, r, "كل اللي بيحصل في العربية محلي: مفيش إرسال، ومفيش معرّف، ومفيش تحليلات.")
        B4.footer(c, col, "التشغيل في العربية بيمر على بوابة الترخيص — مفيش استثناء للسيارة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "وضع السيارة", "ITM-0197 · وسائط آمنة")
        col = c0; reload(); return sv
    }
}
