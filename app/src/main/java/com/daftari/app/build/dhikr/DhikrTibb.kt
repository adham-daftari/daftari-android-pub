package com.daftari.app.build.dhikr

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.build.pray.Content

/**
 * ITM-0047 — الطب النبوي والرقية الشرعية.
 *
 * **اللي اتعمل:** قسمان: (١) **الرقية الشرعية** موجودة فعلًا في التطبيق (شاشة «الدعاء والرقية»
 * بتقرا من القرآن ومن الصحيحين) والشاشة دي بتوصلك بيها؛ (٢) **الطب النبوي** جدول جاهز في
 * `library2/tibb.json` بمصدره ودرجته، وحارس اعتماد، وتنبيه طبي مع كل مدخل.
 *
 * **اللي مش هنا:** أي نص من الطب النبوي. «ما صح في الحبة السوداء والعسل والحجامة» محتاج
 * تخريجًا ودرجة صحة لكل حديث — ما كتبتش ولا واحد من عندي.
 */
class DhikrTibb : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "الطب النبوي والرقية", "الرقية موجودة، والطب النبوي محتاج مصدر")
        val col = sc.col

        val warn = B2.card(ctx, 12, 12, 14)
        col.addView(warn)
        warn.addView(B2.t(ctx, "تنبيه طبي", 14f, B2.GOLD_INK, bold = true))
        warn.addView(B2.t(ctx, "الطب النبوي مش بديل عن الطبيب. أي مرض أو عرض محتاج تشخيصًا وعلاجًا طبيًا، والرقية الشرعية سبب شرعي مش بديل دواء.", 11.5f, B2.INK).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.section(ctx, "الرقية الشرعية", onDark = true))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        rCard.addView(B2.t(ctx, "موجودة في التطبيق", 13f, B2.INK, bold = true))
        rCard.addView(B2.t(ctx, "شاشة «الدعاء والرقية» بتقرا الرقية من القرآن ومن الصحيحين. الشاشة دي بتفتحها.", 11.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        rCard.addView(B2.button(ctx, "افتح الدعاء والرقية", primary = false) {
            val f = com.daftari.app.ui.doors.Routes.open("JournalScreen")
            if (f != null) try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "الطب النبوي", onDark = true))
        Content.countRow(ctx, col, Content.audit(ctx, "tibb"), "مداخل الطب النبوي")
        val entries = Content.visible(ctx, "tibb")
        if (entries.isEmpty()) Content.empty(ctx, col, "الطب النبوي", "tibb")
        else for (e in entries) {
            Content.card(ctx, col, e)
            col.addView(B2.t(ctx, "⚠ استشر طبيبك قبل أي استخدام — الشاشة ناقلة للنص بمصدره، مش وصفة.", 10.5f, B2.GOLD_INK))
        }

        col.addView(B2.section(ctx, "إيه اللي محتاج مصدر بالظبط"))
        val nCard = B2.card(ctx, 12, 12, 14)
        col.addView(nCard)
        listOf(
            "الحبة السوداء · العسل · الحجامة · ماء زمزم · التمر — كل واحد محتاج حديثه بدرجته.",
            "الجرعات والكميات: ما تنكتبش من غير نص.",
            "الرقية: موجودة في شاشة الدعاء والرقية بمصادرها."
        ).forEach { nCard.addView(B2.row(ctx, GlyphKind.INFO, it, "")) }
        nCard.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, B2.GOLD_INK, bold = true))

        col.addView(B2.note(ctx, "المدخل اللي بلا مصدر أو غير معتمد ما بيظهرش. والتنبيه الطبي بيتعرض مع كل مدخل، مش مرة واحدة في آخر الشاشة."))
        return sc.root
    }
}
