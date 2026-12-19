package com.daftari.app.ui.home

import com.daftari.app.U
import java.util.Date
import java.util.Locale

/**
 * حالات الأذان التلاتة على الرئيسية.
 *
 * قبل كده الشاشة كانت بتفرّق بين صلاة وصلاة بس (`nextPrayer` بتنتقل)، ومفيش أي فرق
 * بين «قبل الأذان بدقايق» و«الأذان شغال» و«الإقامة جاية». الدالة هنا بتقرر الحالة من
 * الوقت والمواقيت، وقرارها بحت: مدخلات → مخرج، من غير أندرويد، فبيتست مباشرة.
 *
 * النوافذ:
 *  · **قبل** — آخر [BEFORE_MIN] دقايق قبل وقت الصلاة.
 *  · **في الأذان** — من وقت الصلاة لحد ما **الصوت يخلص فعلًا**: الحالة بتتبع
 *    `AdhanPlayService.isPlaying()`، مش نافذة دقايق مخمّنة. أذان ٢:٤٠ بيسيب الحالة
 *    ٢:٤٠ بالظبط، وأذان ٥ دقايق بيسيبها ٥ دقايق. ولو الخدمة مش شغالة والوقت وقت
 *    صلاة، الحالة بتقع على «بعد الأذان» (الإقامة) مش «في الأذان».
 *  · **بعد** — من وقت الصلاة لحد الإقامة، لما الأذان مش شغال. وبعد الإقامة ترجع عادية.
 */
object HomeAdhan {

    /** آخر كام دقيقة قبل الأذان تتحوّل الحالة لـ«قرب الأذان». */
    const val BEFORE_MIN = 5

    enum class Phase { NONE, BEFORE, ADHAN, AFTER }

    /**
     * @param iqamaLeftSec باقي كام ثانية للإقامة (في الأذان وبعده).
     * @param beforeLeftSec باقي كام ثانية لوقت الصلاة (في حالة «قبل»).
     */
    data class Moment(
        val phase: Phase,
        val prayer: String?,
        val at: Date?,
        val iqamaLeftSec: Int,
        val beforeLeftSec: Int
    ) {
        val active: Boolean get() = phase != Phase.NONE
    }

    val NONE = Moment(Phase.NONE, null, null, 0, 0)

    /**
     * @param times مواقيت الصلوات الخمس **بالفروق المحفوظة** (PrayerEngine.dateWithOffset)،
     *   مش المواقيت الخام — عشان الحالة تطابق الوقت اللي مكتوب على الكارت.
     * @param audioPlaying هل `AdhanPlayService` بيشغّل صوت دلوقتي (مصدر الحقيقة للحالة).
     * @param stoppedAt وقت الصلاة اللي المستخدم دوس عليها «أوقف الأذان».
     */
    fun moment(
        now: Long,
        times: Map<String, Date>,
        iqamaGapMin: Int,
        audioPlaying: Boolean = false,
        stoppedAt: Long? = null
    ): Moment {
        if (times.isEmpty()) return NONE
        val gap = iqamaGapMin.coerceIn(1, 60) * 60_000L
        for (e in times.entries.sortedBy { it.value.time }) {
            val at = e.value.time
            if (now >= at && now < at + gap) {
                val playing = audioPlaying && stoppedAt != at
                return Moment(
                    if (playing) Phase.ADHAN else Phase.AFTER,
                    e.key, e.value,
                    ((at + gap - now) / 1000L).toInt(), 0
                )
            }
        }
        val next = times.entries.filter { it.value.time > now }.minByOrNull { it.value.time } ?: return NONE
        val leftMs = next.value.time - now
        if (leftMs > BEFORE_MIN * 60_000L) return NONE
        return Moment(Phase.BEFORE, next.key, next.value, 0, (leftMs / 1000L).toInt())
    }

    /** «14:59» — دقايق وثواني، وكل رقم بيعدّي على الفورماتر (غربي افتراضي، هندي إعداد). */
    fun iqamaClock(sec: Int, arabicDigits: Boolean): String {
        val s = sec.coerceAtLeast(0)
        return U.digits(String.format(Locale.US, "%02d:%02d", s / 60, s % 60), arabicDigits)
    }

    /** «15» — باقي كام دقيقة كاملة (تقريب لفوق، عشان «فاضل ١» ما يظهرش و٠:٥٩ باقي). */
    fun iqamaMinutes(sec: Int, arabicDigits: Boolean): String =
        U.digits((((sec.coerceAtLeast(0)) + 59) / 60).toString(), arabicDigits)
}
