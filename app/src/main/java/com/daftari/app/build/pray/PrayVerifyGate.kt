package com.daftari.app.build.pray

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0245 — المواد غير المعتمدة لا تظهر في النسخة المنشورة.
 *
 * **الفكرة:** «ما تظهرش» مش وعد في تقرير — دي دالة. [Publish.blocked] بترجّع قائمة المواد اللي
 * `verified = false` أو بلا مصدر، و[Publish.canPublish] بترجّع false لو فيه أي واحدة في
 * مسار العرض. الشاشة دي بتشغّل الفحص وتعرض النتيجة على البيانات الحقيقية.
 *
 * **اللي بتعمله فعلًا:**
 *  - بتقرا كل المواد من [Materials] (اللي مصدرها حزمة الأذكار على الجهاز) وبتفصل المعتمد من غيره.
 *  - بتحسب «نسبة الجاهزية» وبتقول كام مادة هتتحجب.
 *  - وبتدّي قائمة بالمواد المحجوبة (id + السبب) — عشان المراجع يصلحها، مش يخمّنها.
 *
 * **اللي مش في نطاقها:** منع شاشات حد تاني من عرض موادها الخاصة. الحارس هنا للمواد اللي
 * بتمر على [Materials]؛ الشاشات اللي بتقرا من مخازن تانية محتاجة تعديل في ملفاتها (مؤجَّل).
 */
object Publish {
    data class Verdict(val canPublish: Boolean, val blocked: List<Pair<String, String>>, val ready: Int, val total: Int)

    fun blocked(ctx: Context): List<Pair<String, String>> =
        Materials.all(ctx).filter { !it.verified || it.source.isBlank() }
            .map { it.id to (if (it.source.isBlank()) "بلا مصدر" else "verified = false") }

    fun canPublish(ctx: Context): Boolean = blocked(ctx).isEmpty()

    fun verdict(ctx: Context): Verdict {
        val all = Materials.all(ctx)
        val b = blocked(ctx)
        return Verdict(b.isEmpty(), b, all.size - b.size, all.size)
    }
}

class PrayVerifyGate : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "بوابة الاعتماد", "المادة غير المعتمدة ما تظهرش — بالكود")
        val col = sc.col

        val v = Publish.verdict(ctx)
        val card = B2.card(ctx, 12, 14, 14)
        col.addView(card)
        card.addView(B2.t(ctx, if (v.canPublish) "كل المواد معتمدة" else "فيه مواد محجوبة", 17f,
            if (v.canPublish) B2.INK else 0xFFC9A227.toInt(), bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, PK.n(ctx, v.ready) + " من " + PK.n(ctx, v.total) + " مادة جاهزة للعرض", 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.progress(ctx, if (v.total > 0) v.ready.toFloat() / v.total.toFloat() else 1f, 6))

        col.addView(B2.section(ctx, "القاعدة", onDark = true))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        listOf(
            "المادة اللي `verified = false` أو مصدرها فاضي **ما بتظهرش** في أي شاشة.",
            "الحارس دالة واحدة: `Materials.visible(ctx)` — بتفلتر قبل العرض.",
            "البوابة: `Publish.canPublish(ctx)` — لو رجعت false يبقى فيه مادة محجوبة في المسار.",
            "الفحص بيتشغّل على البيانات الحقيقية على الجهاز، مش على قائمة مكتوبة."
        ).forEach { rCard.addView(B2.t(ctx, "• " + it, 11.5f, B2.INK).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) }) }

        col.addView(B2.section(ctx, "المواد المحجوبة", PK.n(ctx, v.blocked.size, onDark = true)))
        val bCard = B2.card(ctx, 12, 10, 14)
        col.addView(bCard)
        if (v.blocked.isEmpty()) {
            bCard.addView(B2.t(ctx, "مفيش مادة محجوبة في البيانات المقروءة دلوقتي.", 11.5f, B2.MUTED))
        } else {
            for ((id, why) in v.blocked.take(20)) {
                bCard.addView(B2.row(ctx, GlyphKind.LOCK, id, why, chip = "محجوبة", chipDark = false))
                PK.hr(ctx, bCard, 2, 2)
            }
            if (v.blocked.size > 20) bCard.addView(B2.t(ctx, "معروض " + PK.n(ctx, 20) + " من " + PK.n(ctx, v.blocked.size), 10.5f, B2.MUTED))
        }

        col.addView(B2.section(ctx, "مين بيعرض مواد برّه الحارس", onDark = true))
        val oCard = B2.card(ctx, 12, 12, 14)
        col.addView(oCard)
        oCard.addView(B2.t(ctx, "محتاج تعديل في ملفات تانية", 13f, B2.GOLD_INK, bold = true))
        oCard.addView(B2.t(ctx, "شاشات المكتبة بتقرا من مخازنها مباشرة. فرض الحارس عليها لسه ما اتعملش — ومحتاج يتأكد الأول إن المخزن فيه حقل اعتماد.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.button(ctx, "أعد الفحص", primary = false) {
            try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.note(ctx, "البوابة بتقرا كل مادة عند الفحص، فلو اتضافت مواد جديدة تظهر هنا فورًا. اللي بيمنع النشر هو نتيجة الدالة، مش انطباع المراجع."))
        return sc.root
    }
}
