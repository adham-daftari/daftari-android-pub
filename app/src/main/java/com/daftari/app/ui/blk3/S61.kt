package com.daftari.app.ui.blk3

import android.content.Context
import android.view.View

/**
 * 61 — مراجعة المزيد: «مراجعة بنود محتاجة قرار».
 * بندان: قائمة البنود المعروضة بحالتها، وإجراءات المراجعة المتاحة لكل بند.
 */
object S61 {

    private val ITEMS = listOf(
        Triple("فتوى جديدة", "قسم الفتاوى · منذ ساعتين", "معلق"),
        Triple("دعاء جديد", "قسم الأدعية · منذ 5 ساعات", "مقبول"),
        Triple("تعديل على حديث", "قسم الحديث · أمس", "مقبول"),
        Triple("تعديل على دعاء", "قسم الأدعية · أمس", "مرفوض"),
        Triple("دعاء جديد", "قسم الأدعية · منذ يومين", "مقبول"),
        Triple("تعديل على حديث", "قسم الحديث · منذ 3 أيام", "مرفوض")
    )

    private val ACTIONS = listOf(
        "اعتماد البند" to "يُشر بعد الاعتماد مباشرة",
        "إرجاع للكاتب" to "مع ملاحظة إلزامية",
        "رفض نهائي" to "يحتاج سبب موثق",
        "طلب تعديل بسيط" to "إملائي أو تنسيقي",
        "تحويل لمختص" to "لو البند خارج التخصص",
        "تعديل نص البند" to "تحرير قبل الاعتماد",
        "إضافة ملاحظة" to "ملاحظة داخلية على البند",
        "حفظ كمسودة" to "يرجع للقائمة بدون قرار"
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "مراجعة المزيد", "مراجعة بنود محتاجة قرار", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        // ١٥ ديسمبر ٢٠٢٦: العنوان كان بيقول «9 بنود · 3 اعتُمدت» — والقايمة فيها ٦ بنود.
        // الرقم بقى محسوب من القايمة نفسها، مش مكتوب بالإيد.
        val accepted = ITEMS.count { it.third == "مقبول" }
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "المراجعة الحالية",
            com.daftari.app.ArCount.count(ITEMS.size.toLong(), "بند واحد", "بندان", "بنود", "بندًا") + " · " +
                com.daftari.app.ArCount.count(accepted.toLong(), "معتمد واحد", "معتمدان", "معتمدة", "معتمدًا")))
        ITEMS.forEachIndexed { i, item ->
            if (i > 0) c1.addView(Deep.divider(ctx))
            val style = if (item.third == "مقبول") Deep.PillStyle.SOFT else Deep.PillStyle.NEUTRAL
            c1.addView(Deep.row(ctx, item.first, item.second, Deep.pill(ctx, item.third, style)))
        }
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "إجراءات المراجعة", "قرار واحد لكل بند"))
        ACTIONS.forEachIndexed { i, a ->
            if (i > 0) c2.addView(Deep.divider(ctx))
            // ١٥ ديسمبر ٢٠٢٦: الصفوف كانت بسهم «قابل للدوس» ومفيش `onClick` وراها — ولا واحد
            // من التمانية منفّذ. السهم اتشال، والملاحظة تحت بتقول الحقيقة.
            c2.addView(Deep.row(ctx, a.first, a.second))
        }
        p.add(c2)

        Deep.end(ctx, p, "الإجراءات دي معروضة كمرجع ومش متاحة للتنفيذ في النسخة دي — مفيش شاشة مراجعة بصلاحية، والنشر مش تلقائي.")
        return p.root
    }
}
