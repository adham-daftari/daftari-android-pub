package com.daftari.app.ui.design

import com.daftari.app.CrashGuard

/**
 * ITM-0890 — تراجع الحزمة تلقائيًا عند فشل الإقلاع.
 *
 * [UiPacks.fallback] كانت مكتوبة وتعليقها بيقول «يُستدعى من حارس الإقلاع عند أي فشل»، ومحدش
 * بيناديها. الفجوة كانت في السلك مش في الدالة: دالة كتابة مش موصولة بتبان زي بند متعمل.
 *
 * الشرط هنا على [safeMode] بس — وهو `CrashGuard.safeMode` اللي بيقرأ عدّاد الإقلاعات المتتالية
 * (CrashGuard.kt:69) من غير ما يغيّر حاجة. إقلاع عادي = مفيش نداء للـfallback ولا مرة.
 */
object PackBootGuard {

    /** عدد مرات التراجع اللي اتنفذت فعلًا. الاختبار بيقيسه؛ الشاشة مش بتستخدمه. */
    var rollbacks: Int = 0
        private set

    /**
     * بينادي [rollback] بس لما [safeMode] يكون صحيح.
     * @return true لو اتنفذ التراجع.
     */
    fun maybeRollback(safeMode: Boolean, rollback: () -> Unit): Boolean {
        if (!safeMode) return false
        return try {
            rollback()
            rollbacks++
            true
        } catch (e: Throwable) {
            CrashGuard.log(e)
            false
        }
    }

    /** للاختبار فقط. */
    fun reset() { rollbacks = 0 }
}
