package com.daftari.app.ui.design

import android.view.Gravity
import android.view.View
import android.widget.TextView

/**
 * اتجاه كل بلوك بلغته: النص اللي غالبه لاتيني بيتقرا LTR ومحاذى شمال حتى جوّه صفحة عربية.
 * جملة إنجليزية محاذية يمين بتخلي العين تقفز لآخر السطر قبل أوله.
 *
 * القاعدة على مستوى البلوك — أي رخصة إنجليزية تانية بتاخدها لوحدها، من غير ما حد يفتكرها.
 */
object Bidi {

    /** بلوك لاتيني = حروفه اللاتينية ٣ أضعاف العربية على الأقل. */
    fun isLatinBlock(text: CharSequence): Boolean {
        var latin = 0
        var arabic = 0
        for (c in text) {
            when {
                c in 'A'..'Z' || c in 'a'..'z' -> latin++
                c in '\u0600'..'\u06FF' -> arabic++
            }
        }
        return latin > 0 && latin >= arabic * 3
    }

    /** يطبّق الاتجاه على TextView بعد ما النص يتحط. */
    fun apply(tv: TextView): TextView {
        val t = tv.text ?: return tv
        if (isLatinBlock(t)) {
            tv.layoutDirection = View.LAYOUT_DIRECTION_LTR
            tv.textDirection = View.TEXT_DIRECTION_LTR
            tv.gravity = Gravity.LEFT or Gravity.TOP  // «text-align: left» حرفيًا، مش START اللي بيتقلب مع اتجاه الصفحة
        }
        return tv
    }
}
