package com.daftari.app.review

import com.daftari.app.review.db.ReviewDb
import com.daftari.app.review.db.SettingEntity
import com.daftari.app.review.fsrs.Fsrs6
import org.json.JSONArray
import java.time.LocalDate

/**
 * مفاتيح جدول setting وقيمها الافتراضية (§٤).
 * تُقرأ عند كل حساب ولا تُثبَّت في الكود — تغيير retention لا يُعيد جدولة البطاقات (§٥.٦).
 */
class SrsSettings(private val db: ReviewDb) {

    private val dao get() = db.dao()

    suspend fun params(): DoubleArray {
        val raw = dao.setting(KEY_PARAMS) ?: return Fsrs6.DEFAULT_W
        return try {
            val arr = JSONArray(raw)
            if (arr.length() != Fsrs6.DEFAULT_W.size) return Fsrs6.DEFAULT_W
            DoubleArray(arr.length()) { arr.getDouble(it) }
        } catch (e: Exception) {
            Fsrs6.DEFAULT_W
        }
    }

    suspend fun retention(): Double =
        dao.setting(KEY_RETENTION)?.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 1.0 } ?: 0.90

    suspend fun maxInterval(): Int =
        dao.setting(KEY_MAX_INTERVAL)?.toIntOrNull()?.takeIf { it in 1..36_500 } ?: Fsrs6.MAX_INTERVAL_DEFAULT

    suspend fun shortTerm(): Boolean = dao.setting(KEY_SHORT_TERM)?.let { it == "1" } ?: true

    suspend fun reviewCap(): Int = dao.setting(KEY_REVIEW_CAP)?.toIntOrNull()?.takeIf { it > 0 } ?: 7

    suspend fun freshPerDay(): Int = dao.setting(KEY_REVIEW_FRESH)?.toIntOrNull()?.takeIf { it > 0 } ?: 2

    /** أيام المراجعة المختارة كأرقام ISO (١ = الاثنين … ٧ = الأحد). الافتراضي: كل الأيام. */
    suspend fun reviewDays(): Set<Int> {
        val raw = dao.setting(KEY_REVIEW_DAYS) ?: return (1..7).toSet()
        return try {
            val arr = JSONArray(raw)
            val out = HashSet<Int>()
            for (i in 0 until arr.length()) {
                val v = arr.getInt(i)
                if (v in 1..7) out.add(v)
            }
            if (out.isEmpty()) (1..7).toSet() else out
        } catch (e: Exception) {
            (1..7).toSet()
        }
    }

    suspend fun hideMode(): String = dao.setting(KEY_HIDE_MODE) ?: "word"

    suspend fun hideMeta(): Boolean = dao.setting(KEY_HIDE_META)?.let { it == "1" } ?: true

    suspend fun put(key: String, value: String) = dao.putSetting(SettingEntity(key, value))

    /** nextReviewDay: يتخطى الأيام غير المختارة (§٥.٢). */
    suspend fun nextReviewDay(day: LocalDate): LocalDate {
        val days = reviewDays()
        var d = day
        for (i in 0..7) {
            if (days.contains(d.dayOfWeek.value)) return d
            d = d.plusDays(1)
        }
        return day
    }

    companion object {
        const val KEY_PARAMS = "srs.params"
        const val KEY_RETENTION = "srs.retention"
        const val KEY_MAX_INTERVAL = "srs.max_interval"
        const val KEY_SHORT_TERM = "srs.short_term"
        const val KEY_REVIEW_CAP = "review.cap"
        const val KEY_REVIEW_FRESH = "review.fresh"
        const val KEY_REVIEW_DAYS = "review.days"
        const val KEY_HIDE_MODE = "hifz.hide_mode"
        const val KEY_HIDE_META = "hifz.hide_meta"
    }
}
