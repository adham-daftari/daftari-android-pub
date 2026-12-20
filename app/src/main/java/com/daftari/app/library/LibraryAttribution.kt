package com.daftari.app.library

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * كارت إسناد المكتبة. مفصول عن الشاشة عشان يتصوّر ويتختبر لوحده، ويتستعمل في مكان واحد.
 *
 * السطر المطوي بيحمل اسم المصدر والرخصة — ده التزام قانوني، مش زينة، فمينفعش يتشال
 * في الحالة المطوية. التفاصيل (شروط كل كتاب، النص كما في المصدر، الكتاب المفتوح) بتفتح بالضغط.
 */
object LibraryAttribution {

    // ٢١ ديسمبر ٢٠٢٦ — سطر الرخصة كان غلط قانونًا: «الكتب من shamela.ws — CC BY-SA 4.0».
    // شروط الشاملة تحفظ الحقوق ولا تمنح إعادة استخدام، والـCC BY-SA بتاعة ويكي مصدر.
    // النص ده قرار صاحب التطبيق بالحرف — ما يتعدّلش من غير قرار جديد.
    const val WIKISOURCE = "الكتب من ويكي مصدر: https://ar.wikisource.org — رخصة CC BY-SA 4.0، والتغييرات مذكورة في بيانات كل كتاب."
    const val SHAMELA = "الكتب من الشاملة: https://shamela.ws — شروط الموقع تحفظ الحقوق لأصحابها ولا تمنح إعادة استخدام؛ الاستعمال شخصي."
    const val COLLAPSED = WIKISOURCE + "\n" + SHAMELA + "\nالتفاصيل"

    fun card(ctx: Context, booksCount: Int, openTitle: String, openAuthor: String, openSource: String): View {
        val head = com.daftari.app.ui.design.Ui.card(ctx)
        val title = if (booksCount > 0) "عن الكتب — $booksCount كتابًا" else "عن الكتب"
        head.addView(com.daftari.app.ui.design.Ui.heading(ctx, title))

        val details = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        details.addView(com.daftari.app.ui.design.Ui.muted(ctx, "شروط كل كتاب وأساسه القانوني والطبعة معروضة في صفحة الكتاب نفسه. النص معروض كما في المصدر بلا تعديل أو اختصار، وقد يحوي النقل الرقمي أخطاء طباعية فراجع النسخ المطبوعة المحققة. لا توجد في التطبيق فتاوى ولا نصوص من تأليفنا."))
        // الرخصة بتطلب اسم الرخصة + لينك ليها، والمصدر بيتنسب. ده التزام قانوني مش تجميل.
        details.addView(com.daftari.app.ui.design.Ui.muted(ctx, "نص الرخصة: https://creativecommons.org/licenses/by-sa/4.0/"))
        // ٢١ ديسمبر ٢٠٢٦ — الكتب بتيجي من مصدرين (ويكي مصدر والشاملة)، فالسطر ما يقولش واحد بس.
        details.addView(com.daftari.app.ui.design.Ui.muted(ctx, "المصادر: ويكي مصدر https://ar.wikisource.org · الشاملة https://shamela.ws — وكل كتاب على حدة له صفحته ومصدره في بياناته."))
        if (openTitle.isNotBlank()) {
            details.addView(com.daftari.app.ui.design.Ui.muted(ctx, "الكتاب المفتوح: «$openTitle» — $openAuthor · المصدر: $openSource · الرخصة: CC BY-SA 4.0 (ويكي مصدر)."))
        }

        val toggle: TextView = com.daftari.app.ui.design.Ui.muted(ctx, COLLAPSED)
        toggle.setOnClickListener {
            details.visibility = if (details.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        head.addView(toggle)
        head.addView(details)
        return head
    }
}
