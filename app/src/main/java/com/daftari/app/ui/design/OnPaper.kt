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
 * تلات إصلاحات فردية هترجع تاني في مكان رابع. هذه نقطة التحويل: الدالة بتقرا القيمة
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

    /** أفتح ورق في التطبيق — أسوأ حالة للنص الغامق. القياس عليها مش على اللي أفتح منها. */
    private const val PAPER_WORST = 0xFFE6E3D2.toInt()

    /** الكحلي اللي بيقع عليه نص في الوضعين (خانات السبحة). */
    private const val NAVY = 0xFF0A1224.toInt()

    /** أقل تباين مقبول لنص عادي (WCAG AA). */
    private const val MIN_RATIO = 4.5

    /**
     * ٢٢ ديسمبر ٢٠٢٦ — **الدالة بترفض المدخل الغلط، مش بس بتاخده على الثقة.**
     *
     * الحارس (`verifyAccentText`) بيعفي `OnPaper.color(...)` من الفحص، فلازم الدالة
     * نفسها ترفض توكن الزينة: `OnPaper.color(ctx, R.color.accent)` = #C9A227 =
     * **٢٫٢٦:١** — كانت هتعدّي الحارس وهي بالظبط اللي الحارس بيمنعه.
     *
     * الفحص **محسوب غير مكتوب**: بنقرا اللون الفعلي بعد تثبيت الوضع، وبنحسب التباين
     * على أسوأ خلفية، وبنفشل لو تحت ٤٫٥:١. يعني توكن جديد كمان بيتحكم بنفس المعيار.
     * الرسالة فيها اسم التوكن والنسبة — مش «مرفوض».
     */
    private fun force(ctx: Context, id: Int, mode: Int): Int {
        val color = try {
            val c = Configuration(ctx.resources.configuration)
            c.uiMode = (c.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
            ctx.createConfigurationContext(c).resources.getColor(id, null)
        } catch (e: Throwable) {
            ctx.resources.getColor(id, null)
        }
        val name = try { ctx.resources.getResourceEntryName(id) } catch (e: Throwable) { "?" }
        val bg = if (mode == Configuration.UI_MODE_NIGHT_NO) PAPER_WORST else NAVY
        val r = contrast(color, bg)
        // debug: بيفشل بصوت عالي. release: بيسجّل وبيكمّل (شاشة تقع أسوأ من لون ضعيف).
        val msg = "OnPaper: «" + name + "» تباينه " + String.format(java.util.Locale.US, "%.2f", r) +
            ":1 على " + (if (mode == Configuration.UI_MODE_NIGHT_NO) "الورق" else "الكحلي") +
            " — تحت " + MIN_RATIO + ":1. ده توكن زينة مش لون نص."
        if (r < MIN_RATIO) {
            if ((ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                throw IllegalArgumentException(msg)
            }
            com.daftari.app.CrashGuard.log(IllegalStateException(msg))
        }
        return color
    }

    private fun lum(c: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch(android.graphics.Color.red(c)) +
            0.7152 * ch(android.graphics.Color.green(c)) +
            0.0722 * ch(android.graphics.Color.blue(c))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = lum(a); val lb = lum(b)
        val hi = Math.max(la, lb); val lo = Math.min(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }
}
