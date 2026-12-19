package com.daftari.app.review.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * review.db — قاعدة الحفظ والمراجعة والختمة، مستقلة عن daftari.db.
 *
 * **بلا** fallbackToDestructiveMigration() عن قصد: أي ترقية مستقبلية بلا Migration مكتوبة
 * تفشل بصوت عالٍ، ولا تمحو أيام المستخدم. النسخة ١ اليوم، فأول ترقية تحتاج Migration(1, 2).
 */
@Database(
    entities = [
        SrsCardEntity::class,
        ReviewLogEntity::class,
        ErrorPositionEntity::class,
        SessionCursorEntity::class,
        KhatmaEntity::class,
        KhatmaDayEntity::class,
        MutashabihEntity::class,
        SettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ReviewDb : RoomDatabase() {

    abstract fun dao(): ReviewDao

    companion object {
        const val NAME = "review.db"

        @Volatile
        private var instance: ReviewDb? = null

        fun get(ctx: Context): ReviewDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, ReviewDb::class.java, NAME)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // فهرس فريد جزئي: لا بطاقتان نشطتان على نفس الشريحة (§٤).
                        // Room لا يعبر عن الفهارس الجزئية، فيُنشأ هنا ويفشل بهدوء لو كان موجودًا.
                        db.execSQL(
                            "CREATE UNIQUE INDEX IF NOT EXISTS ux_card_slice " +
                                "ON srs_card(page_no, frac_from, frac_to) WHERE archived_at IS NULL"
                        )
                        // ممنوع تداخل بطاقتين نشطتين على نفس الصفحة؛ يُمنع عند الإنشاء في ReviewRepo.
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }
                })
                .build()
                .also { instance = it }
        }
    }
}
