package com.daftari.app.build.money

/**
 * حساب «المحتاج شهريًا» لبند موسمي — منطق نقي بلا أندرويد، متست في tools/verify.
 *
 * ١٧ ديسمبر ٢٠٢٦: الشاشة كانت بتحسب `amt / months` وخلاص، فالبند اللي اتخصّص له
 * مبلغ من المدخرات كان بيتحسب كأنه لسه محتاج المبلغ كامل. الرقم ده رقم مالي على
 * شاشة، فالغلط فيه غلط حقيقي مش شكلي.
 */
object MoneyMath {

    /**
     * المتبقي على البند بعد نصيبه من المدخرات، مقسوم على الشهور الباقية.
     *
     * - `savedForItem` أكبر من أو يساوي `amount` → **صفر** (اتغطّى).
     * - `months <= 0` (فات الاستحقاق أو الشهر الحالي) → **المتبقي كله**، مش قسمة على صفر.
     * - أي مدخل سالب أو تالف بيتعامل كصفر.
     */
    fun monthlyNeeded(amount: Double, months: Int, savedForItem: Double): Double {
        val a = if (amount.isNaN() || amount < 0.0) 0.0 else amount
        val s = if (savedForItem.isNaN() || savedForItem < 0.0) 0.0 else savedForItem
        val remaining = a - s
        if (remaining <= 0.0) return 0.0
        if (months <= 0) return remaining
        return remaining / months
    }

    /** نصيب البند من إجمالي المدخرات، بنسبة مبلغه من إجمالي البنود. */
    fun savedShare(saved: Double, amount: Double, total: Double): Double {
        val t = if (total.isNaN() || total <= 0.0) return 0.0 else total
        val sv = if (saved.isNaN() || saved <= 0.0) return 0.0 else saved
        val am = if (amount.isNaN() || amount <= 0.0) return 0.0 else amount
        val share = sv * (am / t)
        return if (share > sv) sv else share
    }
}
