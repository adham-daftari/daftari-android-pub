package com.daftari.app.build.quran

import java.util.Locale
import kotlin.math.round

/**
 * ITM-0515 — حساب زكاة الفطر بلا أندرويد، عشان يتّختبر على الـJVM.
 *
 * الشاشة كانت بتضرب `saa × people` وخلاص: مدخل سالب أو صفر بيدي رقم سالب أو صفر
 * من غير ما تقول، والكسر العشري بيطلع بكسور الفلوس اللي مش موجودة (٢.٥ × ٣ = ٧.٥
 * تمام، لكن ٠.١ × ٣ = ٠.٣٠٠٠٠٠٠٠٠٠٠٠٠٠٠٠٤). الفلوس بتتقصّ لخانتين.
 */
object Qa515Math {

    /** زكاة الفطر = قيمة الصاع × عدد الأفراد. أي مدخل غير صالح = صفر، مش رقم سالب. */
    fun fitr(saa: Double, people: Int): Double {
        if (people <= 0 || saa.isNaN() || saa.isInfinite() || saa <= 0.0) return 0.0
        return round(saa * people * 100.0) / 100.0
    }

    /** مجموع صفوف (قيمة الصاع، عدد الأفراد) — كل صف بيتقصّ لوحده قبل الجمع. */
    fun fitrTotal(rows: List<Pair<Double, Int>>): Double {
        var sum = 0.0
        for (r in rows) sum += fitr(r.first, r.second)
        return round(sum * 100.0) / 100.0
    }

    /** عرض المبلغ بخانتين عشريتين دايمًا (٧.٥ → 7.50). */
    fun money(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "0.00"
        val r = round(v * 100.0) / 100.0
        return String.format(Locale.US, "%.2f", r)
    }
}
