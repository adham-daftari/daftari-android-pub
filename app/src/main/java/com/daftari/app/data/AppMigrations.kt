package com.daftari.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * هجرات المخطط — كل واحدة صريحة، ومفيش `fallbackToDestructiveMigration`.
 *
 * قاعدة المشروع: أي تغيير في المخطط بيجيبه هجرة بالنسخة، وبيثبت بتست إن بيانات المستخدم
 * القديمة عايشة بعد الترقية. `fallbackToDestructiveMigration` كان بيمسح الدفتر كله في صمت.
 */
object AppMigrations {

    /**
     * ٢ → ٣: إلحاق حاجة بلحظة أو مكان (ITM-0020 · ITM-0229 · ITM-0537 · ITM-1287).
     *
     * الأربع بنود كانوا واقفين على نفس النقص: `fixed_tasks` فيه يوم، ومفيهوش وقت ولا مدة
     * ولا مرساة. **هجرة واحدة بتفتح الأربعة** بدل أربع هجرات على أربع مراحل.
     *
     * القيم الافتراضية مقصودة ومش حشو:
     * - `durationMin = 0` — «مالهاش مدة»، مش «صفر دقيقة». مهمة قديمة تفضل زي ما هي.
     * - `anchorKind = ''` — «بلا مرساة». مهمة حرة مش مرتبطة بحاجة.
     * - `anchorRef = ''` — مفيش مرجع.
     * - `prayer_state.state = ''` — «مش معروف». **مش بنحسب حالة الصلاة بأثر رجعي**،
     *   فسجل قديم ما نعرفش عنه حاجة بيقول «مش معروف» بدل ما نخترع تاريخ.
     *
     * الأعمدة الجديدة كلها `NOT NULL` بقيمة افتراضية، فالجدول ما بيتعادش بناؤه ومفيش نسخ
     * بيانات ولا احتمال ضياع صف.
     */
    val TO_3_SQL: List<String> = listOf(
        "ALTER TABLE fixed_tasks ADD COLUMN durationMin INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE fixed_tasks ADD COLUMN anchorKind TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE fixed_tasks ADD COLUMN anchorRef TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE prayer_state ADD COLUMN state TEXT NOT NULL DEFAULT ''"
    )

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            for (sql in TO_3_SQL) db.execSQL(sql)
        }
    }
}
