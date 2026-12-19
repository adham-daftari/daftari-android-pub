package com.daftari.app.review.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * جداول review.db — مطابقة لقسم «نموذج البيانات» في مواصفة الحفظ والمراجعة والختمة (§٤).
 *
 * كل الأسماء هنا بلاحقة Entity لأن الشجرة فيها Khatma وReviewItem وMistakeEntry بأسماء أخرى،
 * ولأن هذه الجداول في قاعدة مستقلة عن daftari.db.
 *
 * المفتاح الأجنبي معلن للتوثيق والنزاهة، لكن ReviewRepo لا يعتمد على الحذف المتسلسل وحده:
 * يحذف سجل المراجعة صراحةً قبل أرشفة البطاقة.
 */

/** srs_card — وحدة الجدولة: صفحة + كسرها. الصفحة الكاملة 0.0 → 1.0. */
@Entity(
    tableName = "srs_card",
    indices = [Index(value = ["due_on"]), Index(value = ["page_no", "frac_from"])]
)
data class SrsCardEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
    @ColumnInfo(name = "page_no") val pageNo: Int,
    @ColumnInfo(name = "frac_from") val fracFrom: Double,
    @ColumnInfo(name = "frac_to") val fracTo: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
    @ColumnInfo(name = "stability") val stability: Double = 0.0,
    @ColumnInfo(name = "difficulty") val difficulty: Double = 0.0,
    /** يُخزَّن للمقارنة والرجوع فقط، ولا يدخل أي معادلة (§٥.٢). */
    @ColumnInfo(name = "ease") val ease: Double = 2.5,
    @ColumnInfo(name = "interval_days") val intervalDays: Double = 0.0,
    @ColumnInfo(name = "lapses") val lapses: Int = 0,
    @ColumnInfo(name = "reps") val reps: Int = 0,
    @ColumnInfo(name = "phase") val phase: String = Phase.NEW,
    @ColumnInfo(name = "due_on") val dueOn: String? = null,
    @ColumnInfo(name = "last_review_day") val lastReviewDay: String? = null,
    @ColumnInfo(name = "last_review_at") val lastReviewAt: Long? = null
) {
    object Phase {
        const val NEW = "new"
        const val LEARNING = "learning"
        const val REVIEW = "review"
        const val RELEARNING = "relearning"
    }
}

/** review_log — سجل كل تقييم، لا يُعدّل ولا يُحذف إلا مع بطاقته. */
@Entity(
    tableName = "review_log",
    indices = [Index(value = ["card_id", "local_day"]), Index(value = ["card_id"])],
    foreignKeys = [ForeignKey(
        entity = SrsCardEntity::class,
        parentColumns = ["id"],
        childColumns = ["card_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "card_id") val cardId: Long,
    @ColumnInfo(name = "reviewed_at") val reviewedAt: Long,
    @ColumnInfo(name = "local_day") val localDay: String,
    /** 1 Again · 2 Hard · 3 Good · 4 Easy */
    val rating: Int,
    @ColumnInfo(name = "elapsed_days") val elapsedDays: Double,
    @ColumnInfo(name = "scheduled_days") val scheduledDays: Double,
    @ColumnInfo(name = "s_before") val sBefore: Double,
    @ColumnInfo(name = "d_before") val dBefore: Double,
    @ColumnInfo(name = "s_after") val sAfter: Double,
    @ColumnInfo(name = "d_after") val dAfter: Double,
    @ColumnInfo(name = "revealed_words") val revealedWords: Int = 0,
    @ColumnInfo(name = "session_id") val sessionId: String? = null
)

/** error_position — موضع الخطأ بالكلمة، مستقل عن وحدة الجدولة. */
@Entity(
    tableName = "error_position",
    indices = [Index(value = ["word_global"]), Index(value = ["card_id"])],
    foreignKeys = [ForeignKey(
        entity = SrsCardEntity::class,
        parentColumns = ["id"],
        childColumns = ["card_id"],
        onDelete = ForeignKey.SET_NULL
    )]
)
data class ErrorPositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "card_id") val cardId: Long? = null,
    @ColumnInfo(name = "page_no") val pageNo: Int,
    val surah: Int,
    @ColumnInfo(name = "ayah_no") val ayahNo: Int,
    /** فهرس الكلمة في المصحف كله، ١-based. صفر = خطأ قديم على مستوى الآية بلا كلمة (ترحيل فقط). */
    @ColumnInfo(name = "word_global") val wordGlobal: Int,
    @ColumnInfo(name = "word_in_ayah") val wordInAyah: Int,
    @ColumnInfo(name = "ayah_words") val ayahWords: Int,
    /** tap · reveal_all · legacy */
    val source: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/** session_cursor — أين وقف القارئ في البطاقة. */
@Entity(
    tableName = "session_cursor",
    foreignKeys = [ForeignKey(
        entity = SrsCardEntity::class,
        parentColumns = ["id"],
        childColumns = ["card_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class SessionCursorEntity(
    @PrimaryKey @ColumnInfo(name = "card_id") val cardId: Long,
    @ColumnInfo(name = "page_no") val pageNo: Int,
    val frac: Double,
    @ColumnInfo(name = "ayah_no") val ayahNo: Int? = null,
    @ColumnInfo(name = "word_index") val wordIndex: Int = 0,
    @ColumnInfo(name = "hide_mode") val hideMode: String = HideMode.WORD
) {
    object HideMode {
        const val WORD = "word"
        const val ALL = "all"
    }
}

/** khatma — ختمة واحدة. */
@Entity(tableName = "khatma")
data class KhatmaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "started_on") val startedOn: String,
    val days: Int,
    @ColumnInfo(name = "pages_total") val pagesTotal: Int,
    @ColumnInfo(name = "base_per_day") val basePerDay: Int,
    @ColumnInfo(name = "extra_days") val extraDays: Int,
    @ColumnInfo(name = "closed_at") val closedAt: Long? = null,
    val active: Int = 1
)

/** khatma_day — يوم واحد من الختمة. */
@Entity(
    tableName = "khatma_day",
    primaryKeys = ["khatma_id", "day_no"],
    indices = [Index(value = ["plan_date"]), Index(value = ["khatma_id"])],
    foreignKeys = [ForeignKey(
        entity = KhatmaEntity::class,
        parentColumns = ["id"],
        childColumns = ["khatma_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class KhatmaDayEntity(
    @ColumnInfo(name = "khatma_id") val khatmaId: Long,
    @ColumnInfo(name = "day_no") val dayNo: Int,
    @ColumnInfo(name = "plan_date") val planDate: String,
    @ColumnInfo(name = "page_from") val pageFrom: Int,
    @ColumnInfo(name = "page_to") val pageTo: Int,
    val read: Int = 0,
    @ColumnInfo(name = "read_at") val readAt: Long? = null
)

/** mutashabih — بيانات موثّقة فقط، بلا تخمين. */
@Entity(tableName = "mutashabih")
data class MutashabihEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val surah: Int,
    @ColumnInfo(name = "ayah_from") val ayahFrom: Int,
    @ColumnInfo(name = "ayah_to") val ayahTo: Int,
    @ColumnInfo(name = "peer_surah") val peerSurah: Int,
    @ColumnInfo(name = "peer_ayah_from") val peerAyahFrom: Int,
    @ColumnInfo(name = "peer_ayah_to") val peerAyahTo: Int,
    val note: String? = null,
    val source: String,
    @ColumnInfo(name = "verified_at") val verifiedAt: String? = null
)

/** setting — مفتاح/قيمة، مفاتيحها في §٤. */
@Entity(tableName = "setting")
data class SettingEntity(
    @PrimaryKey @ColumnInfo(name = "k") val k: String,
    @ColumnInfo(name = "v") val v: String
)
