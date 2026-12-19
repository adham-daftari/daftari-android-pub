package com.daftari.app.build.dhikr

/** حساب صافي — مفيش اعتماد على أندرويد. */
object DhikrMath {

    /** ليلة العشر الأواخر الحالية: 0 لو إحنا برّه العشر، وإلا رقم الليلة (21..30). */
    fun ashrNight(hijriMonth: Int, hijriDay: Int): Int =
        if (hijriMonth == 9 && hijriDay in 21..30) hijriDay else 0

    /** إنجاز العشر: 40 عمل = 10 ليالي × 4 أعمال. بيرجّع نسبة 0..1. */
    fun ashrProgress(done: Int): Float = (done / 40f).coerceIn(0f, 1f)
}
