package com.daftari.app.review.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface ReviewDao {

    // ---------- البطاقات ----------
    @Query("SELECT * FROM srs_card WHERE archived_at IS NULL AND due_on IS NOT NULL AND due_on <= :day ORDER BY due_on ASC, page_no ASC")
    suspend fun dueCards(day: String): List<SrsCardEntity>

    /** الجديد = بلا تقييم بعد (due_on NULL) (§٥.٥). */
    @Query("SELECT * FROM srs_card WHERE archived_at IS NULL AND due_on IS NULL ORDER BY page_no ASC, frac_from ASC")
    suspend fun freshCards(): List<SrsCardEntity>

    @Query("SELECT * FROM srs_card WHERE id = :id")
    suspend fun card(id: Long): SrsCardEntity?

    @Query("SELECT * FROM srs_card WHERE archived_at IS NULL AND page_no = :page ORDER BY frac_from ASC")
    suspend fun activeCardsOnPage(page: Int): List<SrsCardEntity>

    @Query("SELECT * FROM srs_card WHERE archived_at IS NULL ORDER BY page_no ASC, frac_from ASC")
    suspend fun activeCards(): List<SrsCardEntity>

    @Insert
    suspend fun insertCard(card: SrsCardEntity): Long

    @Update
    suspend fun updateCard(card: SrsCardEntity)

    @Query("UPDATE srs_card SET archived_at = :at WHERE id = :id")
    suspend fun archiveCard(id: Long, at: Long)

    // ---------- سجل المراجعة ----------
    @Insert
    suspend fun insertLog(log: ReviewLogEntity): Long

    @Query("SELECT * FROM review_log WHERE card_id = :cardId ORDER BY reviewed_at ASC")
    suspend fun logsFor(cardId: Long): List<ReviewLogEntity>

    @Query("SELECT COUNT(*) FROM review_log WHERE card_id = :cardId")
    suspend fun logCount(cardId: Long): Int

    @Query("SELECT * FROM review_log WHERE local_day = :day ORDER BY reviewed_at ASC")
    suspend fun logsOnDay(day: String): List<ReviewLogEntity>

    @Query("DELETE FROM review_log WHERE card_id = :cardId")
    suspend fun deleteLogsFor(cardId: Long)

    // ---------- مواضع الأخطاء ----------
    @Insert
    suspend fun insertError(error: ErrorPositionEntity): Long

    @Query("SELECT * FROM error_position WHERE card_id = :cardId ORDER BY created_at DESC")
    suspend fun errorsFor(cardId: Long): List<ErrorPositionEntity>

    @Query("SELECT * FROM error_position WHERE surah = :surah AND ayah_no = :ayah ORDER BY created_at DESC")
    suspend fun errorsAt(surah: Int, ayah: Int): List<ErrorPositionEntity>

    @Query("SELECT * FROM error_position ORDER BY created_at DESC LIMIT :limit")
    suspend fun recentErrors(limit: Int): List<ErrorPositionEntity>

    // ---------- مؤشر الجلسة ----------
    @Query("SELECT * FROM session_cursor WHERE card_id = :cardId")
    suspend fun cursor(cardId: Long): SessionCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCursor(cursor: SessionCursorEntity)

    @Query("DELETE FROM session_cursor WHERE card_id = :cardId")
    suspend fun clearCursor(cardId: Long)

    // ---------- الختمة ----------
    @Query("SELECT * FROM khatma WHERE active = 1 ORDER BY started_on DESC LIMIT 1")
    suspend fun activeKhatma(): KhatmaEntity?

    @Query("SELECT * FROM khatma WHERE id = :id")
    suspend fun khatma(id: Long): KhatmaEntity?

    @Insert
    suspend fun insertKhatma(khatma: KhatmaEntity): Long

    @Update
    suspend fun updateKhatma(khatma: KhatmaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<KhatmaDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: KhatmaDayEntity)

    @Query("SELECT * FROM khatma_day WHERE khatma_id = :khatmaId ORDER BY day_no ASC")
    suspend fun daysOf(khatmaId: Long): List<KhatmaDayEntity>

    @Query("SELECT * FROM khatma_day WHERE khatma_id = :khatmaId AND day_no = :dayNo")
    suspend fun day(khatmaId: Long, dayNo: Int): KhatmaDayEntity?

    @Update
    suspend fun updateDay(day: KhatmaDayEntity)

    @Query("DELETE FROM khatma_day WHERE khatma_id = :khatmaId AND day_no > :dayNo")
    suspend fun deleteDaysAfter(khatmaId: Long, dayNo: Int)

    // ---------- المتشابهات ----------
    @Insert
    suspend fun insertMutashabih(row: MutashabihEntity): Long

    @Query("SELECT * FROM mutashabih WHERE surah = :surah AND ayah_from <= :ayah AND ayah_to >= :ayah")
    suspend fun mutashabihAt(surah: Int, ayah: Int): List<MutashabihEntity>

    // ---------- الإعدادات ----------
    @Query("SELECT v FROM setting WHERE k = :key")
    suspend fun setting(key: String): String?

    @Query("SELECT * FROM setting ORDER BY k ASC")
    suspend fun allSettings(): List<SettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSetting(row: SettingEntity)
}
