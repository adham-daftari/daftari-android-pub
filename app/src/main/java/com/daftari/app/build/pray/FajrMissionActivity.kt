package com.daftari.app.build.pray

import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import java.time.LocalDate

/**
 * ITM-0129 — شاشة مهمة الفجر **فوق شاشة القفل**.
 *
 * اتبنت كـActivity مستقلة (زي سابقة `quran/AyahCard.kt:AyahCardActivity`) مش بتعديل
 * `MainActivity`: عشان أي عطل في «فوق القفل» يبان في المنبّه بس، مش في كل شاشات التطبيق.
 *
 * **مقفولة على حالة الفجر:** لو اتفتحت من غير `EXTRA_FROM_ALARM` وفي غير نافذة الفجر
 * (من الفجر لحد ساعتين بعده) بتقفل نفسها فورًا. كده ما ينفعش تتحوّل لطريقة للتحايل على القفل.
 *
 * الشاشة نفسها هي [PrayFajrMission]، بتتحط في `android.R.id.content` من غير layout جديد.
 * **التسجيل في المانيفست باتش** في `مؤجَّل` (ما لمستش المانيفست).
 */
class FajrMissionActivity : AppCompatActivity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        val fromAlarm = intent?.getBooleanExtra(EXTRA_FROM_ALARM, false) == true
        if (!fromAlarm && !inFajrWindow()) {
            finish()
            return
        }
        if (s == null) {
            try {
                supportFragmentManager.beginTransaction()
                    .replace(android.R.id.content, PrayFajrMission())
                    .commitAllowingStateLoss()
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); finish() }
        }
    }

    /** نافذة الفجر: من وقت الفجر لحد ساعتين بعد الشروق. محسوبة من محرك المواقيت. */
    private fun inFajrWindow(): Boolean = try {
        val w = PK.window(this, "الفجر", LocalDate.now())
        val now = System.currentTimeMillis()
        w != null && now >= w.first && now <= w.second + 2 * 60 * 60 * 1000L
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); false }

    companion object {
        const val EXTRA_FROM_ALARM = "from_alarm"
    }
}
