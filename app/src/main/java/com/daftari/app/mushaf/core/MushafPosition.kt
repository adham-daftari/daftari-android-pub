package com.daftari.app.mushaf.core

import android.content.Context
import com.daftari.app.data.Prefs

/**
 * ITM-0488 — الحفظ البصري لمواضع الصفحة.
 *
 * آخر صفحة فتحها المستخدم تُحفظ على الجهاز، فيرجع القارئ إلى موضعه بعد إغلاق الشاشة
 * أو التطبيق. القيمة تُقيَّد دائمًا داخل حدود المصحف، فلو تغيّر عدد الصفحات (حزمة أخرى)
 * لا نفتح على صفحة غير موجودة.
 */
object MushafPosition {

    private const val KEY = "mushaf_last_page"

    /** الصفحة المحفوظة، مقيَّدة بين ١ و[pageCount]. لو مفيش حفظ، ترجع ١. */
    fun restore(ctx: Context, pageCount: Int): Int {
        val saved = Prefs(ctx).getI(KEY, 1)
        val last = if (pageCount > 0) pageCount else 1
        return saved.coerceIn(1, last)
    }

    /** يحفظ موضع القراءة الحالي. */
    fun save(ctx: Context, page: Int) {
        if (page > 0) Prefs(ctx).putI(KEY, page)
    }
}
