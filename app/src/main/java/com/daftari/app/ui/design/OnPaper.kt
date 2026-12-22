package com.daftari.app.ui.design

import android.content.Context
import android.content.res.Configuration

/**
 * ٢٢ ديسمبر ٢٠٢٦ — **لون النص بيتحدد بالخلفية اللي هو قاعد عليها، مش بـuiMode.**
 *
 * المراجع قاس على `6948d78` تلات عيوب، واتنين منهم سببهم واحد:
 * - رأس صفحة المصحف في الليلي: `accent_text` بقى #6FB894 على ورق **ثابت** #F0E8D4
 *   → **١٫٩٢:١**. الورق مش بيتقلب مع uiMode، فاللون اللي بيتقلب عليه غلط.
 * - خانات أيام السبحة: `muted` النهاري #4A5570 على كحلي #0A1224 → **٢٫٥١:١**.
 *   العكس: خلفية غامقة في الوضعين، والتوكن النهاري متصمّم على الورق.
 *
 * تلات إصلاحات فردية هترجع تاني في مكان رابع. دي نقطة التحويل: الدالة بتقرا القيمة
 * من عيلة الألوان المطابقة للخلفية، وتتجاهل الوضع الحالي.
 *
 * الاستخدام: `OnPaper.color(ctx, R.color.accent_text)` على أي حاجة فوق ورق كريمي،
 * و`OnPaper.onDark(ctx, R.color.muted)` على أي حاجة فوق كحلي أو غامق.
 */
object OnPaper {

    /** لون من عيلة **النهار** — لأي نص قاعد على الورق الكريمي، في النهاري والليلي. */
    fun color(ctx: Context, id: Int): Int = force(ctx, id, Configuration.UI_MODE_NIGHT_NO)

    /** لون من عيلة **الليل** — لأي نص قاعد على كحلي أو خلفية غامقة في الوضعين. */
    fun onDark(ctx: Context, id: Int): Int = force(ctx, id, Configuration.UI_MODE_NIGHT_YES)

    private fun force(ctx: Context, id: Int, mode: Int): Int {
        return try {
            val c = Configuration(ctx.resources.configuration)
            c.uiMode = (c.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
            ctx.createConfigurationContext(c).resources.getColor(id, null)
        } catch (e: Throwable) {
            // أي فشل بيرجع للسلوك القديم بدل ما الشاشة تقع.
            ctx.resources.getColor(id, null)
        }
    }
}
