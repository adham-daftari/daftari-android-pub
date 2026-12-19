package com.daftari.app

import android.view.View

/**
 * إقلاع فوري وترحيب (بند ٣٧٧ من ضياء).
 *
 * الشغل اللي مش لازم يسبق أول رسمة (جدولة الأذان، تجهيز الختمة، طلب إذن الإشعارات)
 * بيتأجّل لبعد أول إطار، فالشاشة تطلع فورًا والمستخدم ما يستناش حاجة.
 */
object Boot {

    /** يشغّل عمل بعد أول إطار. أي استثناء بيتسجل ومش بيوقف الإقلاع. */
    fun afterFirstFrame(anchor: View, work: () -> Unit) {
        anchor.post {
            try { work() } catch (e: Throwable) { CrashGuard.log(e) }
        }
    }
}
