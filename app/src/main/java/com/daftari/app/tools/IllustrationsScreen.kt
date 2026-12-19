package com.daftari.app.tools

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.IllustrationView
import com.daftari.app.ui.design.Illustrations
import com.daftari.app.ui.design.Ui

/**
 * شاشة «مكتبة الرسوم» (البند ٨ من ضياء).
 *
 * حوالي أربعين رسمًا هندسيًا تجريديًا لحالات الفراغ والترحيب والإنجازات، وكل رسم
 * له سجل أصل معروض تحته. اللي مالوش سجل ما بيظهرش هنا أصلًا.
 */
class IllustrationsScreen : ToolScreen() {
    companion object {
        /** مقاس اسم الرسم الواحد لكل الشبكة. */
        // **١٠sp هو أرضية نظام الطباعة نفسه.** 9.5 كان تحت الحد اللي النظام بيقفله،
        // فنظام بيخالف قاعدته في ملفه هو. الفرق البصري مش محسوس، والالتزام بالقاعدة هو المكسب.
        const val LABEL_SP = 10f
    }

    override val screenTitle = "مكتبة الرسوم"

    override fun render(ctx: Context, col: LinearLayout) {
        val shipped = Illustrations.shipped
        val ar = Prefs(ctx).arabicDigits
        col.addView(Ui.muted(ctx, "كل الرسوم مرسومة بالكود داخل التطبيق: لا توجد ملفات صور، ولا ذوات أرواح، ولا موسيقى. كل رسم أقل من " + U.digits("3", ar) + " كيلوبايت من بيانات المسار. سجل أصل كل رسم (المصدر والترخيص وإقرار خلوّه من ذوات الأرواح وحجم بياناته) في قسم «سجل الأصول» آخر الشاشة. والرسم الذي ليس له سجل لا يظهر هنا."))
        col.addView(Ui.muted(ctx, "عدد الرسوم في الحزمة: ${U.digits(shipped.size.toString(), ar)}"))

        val groups = shipped.groupBy { it.group }
        for ((group, items) in groups) {
            col.addView(Ui.heading(ctx, "$group (${U.digits(items.size.toString(), ar)})"))
            if (group == "أقواس") col.addView(Ui.muted(ctx, "الأقواس الأربعة تختلف في العرض والارتفاع فقط، فهي أقرب للتكبير من رسم مختلف."))
            var i = 0
            while (i < items.size) {
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
                for (k in 0 until 3) {
                    val item = items.getOrNull(i + k)
                    val cell = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(T.dp(ctx, 2), T.dp(ctx, 6), T.dp(ctx, 2), T.dp(ctx, 6))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    if (item != null) {
                        val size = T.dp(ctx, 84)
                        cell.addView(IllustrationView(ctx, item.id).apply { tint(ScopedPalette.EMERALD) }, LinearLayout.LayoutParams(size, size))
                        cell.addView(TextView(ctx).apply {
                            // **الأرقام في العنوان تمر على اختيار المستخدم.** ١٥ عنوان في
                            // `Illustrations.kt` بيتبنوا بأرقام لاتينية مقصوصة (`"نبات بـ" + "3"`)،
                            // وكانت بتظهر لاتينية حتى لو المستخدم مختار هندية — بينما «وردة ٦»
                            // في نفس القايمة كانت عربية. التوحيد هنا، وقت الرسم، مرة واحدة.
                            text = U.digits(item.title, ar)
                            // مقاس واحد لكل الأربعين اسم: المقاس اللي أطول اسم (١٨ حرفًا) بيدخل عنده
                            // في سطر واحد. الشبكة كلها بمقاس واحد أنضف من خانة كبيرة وجنبها صغيرة.
                            textSize = LABEL_SP
                            gravity = Gravity.CENTER
                            isSingleLine = true
                            maxLines = 1
                            ellipsize = null
                            setTextColor(ctx.resources.getColor(com.daftari.app.R.color.scoped_ink_on_surface, null))
                        })
                    }
                    row.addView(cell)
                }
                col.addView(row)
                i += 3
            }
        }

        col.addView(Ui.divider(ctx))
        col.addView(Ui.heading(ctx, "سجل الأصول"))
        col.addView(Ui.muted(ctx, "كل رسم وسجله: المصدر، والترخيص، وإقرار خلوّه من ذوات الأرواح، وحجم بياناته. والرسم الذي ليس له سجل لا يدخل الحزمة أصلًا."))
        for (r in shipped) {
            col.addView(TextView(ctx).apply {
                text = "• ${r.title} — ${r.source} — ${r.license} — بلا ذوات أرواح ✓ — ${U.size(Illustrations.bytes(r.id).toLong(), Prefs(ctx).arabicDigits)}"
                textSize = 10f
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.scoped_secondary_on_surface, null))
                setPadding(0, T.dp(ctx, 3), 0, 0)
            })
        }
    }
}
