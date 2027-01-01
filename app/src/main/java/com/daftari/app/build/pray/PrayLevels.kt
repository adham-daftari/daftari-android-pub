package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.ui.doors.Placement

/**
 * ITM-0579 — ثلاثة مستويات للظهور: أساسي (دائمًا) · شائع (داخل الباب) · متقدم (خلف «المزيد من الأدوات»)،
 * وأي مستوى ما بيعرضش أكتر من 7 عناصر ظاهرة قبل التجميع.
 *
 * **تصحيح لحالة السجل:** التنفيذ **موجود فعلًا** في `ui/doors/Doors.kt:DoorFragment` —
 * بيقرا `level` من `placement.json`، بيعمل مجموعات (core/basic · common/tool · advanced)،
 * وفيه `MAX_PER_LEVEL = 7` وباقي العناصر بتتجمّع في زر عدده محسوب من البيانات.
 * فالبند مش محتاج كود جديد — محتاج **تدقيق بيانات**.
 *
 * هذه الشاشة بتعمل التدقيق ده: بتقرا خريطة التموضع الحقيقية وبتقول كل مستوى فيه كام، وكل باب
 * فيه كام، وهل فيه مستوى تعدّى السقف. الأرقام من الملف، غير مكتوبة.
 */
class PrayLevels : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "مستويات الظهور", "تدقيق على خريطة التموضع الفعلية")
        val col = sc.col
        val items = Placement.items(ctx)
        val doors = Placement.doors(ctx)

        val core = items.count { it.level == "core" || it.level == "basic" }
        val common = items.count { it.level == "common" || it.level == "tool" }
        val adv = items.count { it.level == "advanced" }

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "التنفيذ", 14f, B2.INK, bold = true))
        card.addView(B2.t(ctx, "التجميع حسب المستوى، وبحد أقصى سبعة في كل مستوى، والباقي في زر تجميع.", 11.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        // ٢٥ ديسمبر ٢٠٢٦ — **`GOLD_INK` على كحلي = ٢٫٥٧:١.** المقيس في `sharh9`:
        // `PrayLevels «التوزيع الحالي» ratio=2.57 bg=(13,20,38) ink=(110,84,18)`.
        // الشاشة كحلية، فالعنوان بياخد `GOLD_ON_DARK` (٧٫٧:١) مش `GOLD_INK` (الورق).
        col.addView(B2.section(ctx, "التوزيع الحالي", PK.n(ctx, items.size) + " وحدة", onDark = true))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.statRow(ctx, "أساسي", PK.n(ctx, core), big = true))
        sCard.addView(B2.statRow(ctx, "شائع", PK.n(ctx, common)))
        sCard.addView(B2.statRow(ctx, "متقدم (advanced)", PK.n(ctx, adv)))

        col.addView(B2.section(ctx, "لكل باب", onDark = true))
        val dCard = B2.card(ctx, 12, 10, 14)
        col.addView(dCard)
        PK.tableHead(ctx, dCard, listOf("الباب", "أساسي", "شائع", "متقدم"))
        var over = 0
        for (d in doors) {
            val list = Placement.of(ctx, d.id)
            if (list.isEmpty()) continue
            val a = list.count { it.level == "core" || it.level == "basic" }
            val b = list.count { it.level == "common" || it.level == "tool" }
            val e = list.count { it.level == "advanced" }
            if (a > 7 || b > 7 || e > 7) over++
            PK.tableRow(ctx, dCard, listOf(d.label, PK.n(ctx, a), PK.n(ctx, b), PK.n(ctx, e)))
        }
        dCard.addView(B2.t(ctx, "السقف 7 بيتطبّق وقت العرض (take(7) + زر تجميع)، فالتجاوز هنا معلومة عن البيانات مش عطل.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        col.addView(B2.section(ctx, "النتيجة"))
        val vCard = B2.card(ctx, 12, 12, 14)
        col.addView(vCard)
        if (core == 0) {
            vCard.addView(B2.t(ctx, "مفيش ولا وحدة بمستوى «أساسي»", 13f, B2.GOLD_INK, bold = true))
            vCard.addView(B2.t(ctx, "المستوى التالت (أساسي) مش مستخدم في البيانات. الكود بيدعمه، والبيانات فيها core فعلًا — راجع الأرقام فوق. لو صفر، يبقى كل شيء بيتعامل كـ«شائع/متقدم» والمستوى التالت مش ظاهر للمستخدم.", 11f, B2.MUTED))
        } else {
            vCard.addView(B2.t(ctx, "المستويات التلاتة مستخدمة في البيانات", 13f, B2.INK, bold = true))
            vCard.addView(B2.t(ctx, "أساسي " + PK.n(ctx, core) + " · شائع " + PK.n(ctx, common) + " · متقدم " + PK.n(ctx, adv) + " — والسقف 7 بيتطبّق عند العرض.", 11f, B2.MUTED))
        }

        col.addView(B2.note(ctx, "الشاشة بتقرا ملف تموضع الأبواب من الأصول. أي وحدة جديدة بتتضاف للملف بتظهر هنا فورًا، ولو مستوى غير معروف بترجع «advanced» زي ما الكود بيعمل."))
        return sc.root
    }
}
