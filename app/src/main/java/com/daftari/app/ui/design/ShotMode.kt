package com.daftari.app.ui.design

import android.app.Activity

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **وضع اللقطات: مفتاح واحد بيوقّف كل حاجة بتخلّي الشاشة مش ساكنة.**
 *
 * المشكلة اللي بيحلها: `uiautomator dump` بيستنى نافذة ساكنة. أي عدّاد بيشتغل كل ثانية،
 * أو poll كل ٣٠٠ مللي، أو مستشعر بيسلّم عيّنة مع كل حركة، بيخلّي النافذة متغيّرة للأبد —
 * والنتيجة إن الشاشة ما طلّعتش شجرة، وكل حارس بيقرا الشجرة كان أعمى عليها. `MoslayHome`
 * ضاع عليها ٦ جولات، و`PlayerFragment` و`P17FlipSilence` و`Tadabbur` (ديالوج المقدمة)
 * كانوا لسه.
 *
 * الهارنس بيبعت `--ez no_tick true` مع `am start`. التطبيق في التشغيل العادي ما بيبعتش
 * الحاجة دي أبدًا، فسلوك المستخدم ما بيتغيّرش ولا سطر: نفس الإطار الأول، بس مش بيتحدّث.
 */
object ShotMode {
    const val EXTRA = "no_tick"

    fun on(activity: Activity?): Boolean = try {
        activity?.intent?.getBooleanExtra(EXTRA, false) == true
    } catch (e: Throwable) {
        false
    }
}
