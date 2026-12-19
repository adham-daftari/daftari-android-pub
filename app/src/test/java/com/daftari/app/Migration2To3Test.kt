package com.daftari.app

import android.database.sqlite.SQLiteDatabase
import com.daftari.app.data.AppMigrations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * هجرة ٢ → ٣: بيانات المستخدم القديمة عايشة، والأعمدة الجديدة بتدخل بقيمها الافتراضية.
 *
 * التست بيبني مخطط النسخة ٢ بإيده (نفس الأعمدة اللي Room ٢ ولّدها)، بيحط صفوف، بينفّذ
 * **نفس SQL** اللي الهجرة بتنفّذه، وبعدين بيقيس.
 *
 * **حدوده:** بيثبت إن الـSQL بيحافظ على البيانات وبيحط الافتراضيات الصح. **مش بيثبت إن
 * مخطط Room المتوقّع مطابق** — ده بيتأكد لما Room يفتح القاعدة بعد الهجرة على جهاز.
 */
@RunWith(RobolectricTestRunner::class)
class Migration2To3Test {

    private lateinit var db: SQLiteDatabase

    @Before fun setUp() {
        db = SQLiteDatabase.openOrCreateDatabase(":memory:", null)
        // مخطط النسخة ٢ كما ولّدها Room (الأعمدة اللي الهجرة بتلمسها والتي لازم تفضل زي ما هي).
        db.execSQL(
            "CREATE TABLE fixed_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "title TEXT NOT NULL, position INTEGER NOT NULL, active INTEGER NOT NULL, " +
                "updatedAt INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL(
            "CREATE TABLE prayer_state (date TEXT NOT NULL, prayer TEXT NOT NULL, " +
                "done INTEGER NOT NULL, timeText TEXT NOT NULL, " +
                "updatedAt INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(date, prayer))"
        )
    }

    @After fun tearDown() { db.close() }

    private fun migrate() { for (sql in AppMigrations.TO_3_SQL) db.execSQL(sql) }

    @Test fun oldTasksSurviveWithFreeTaskDefaults() {
        db.execSQL("INSERT INTO fixed_tasks (title, position, active, updatedAt) VALUES ('ورد القرآن', 1, 1, 9000)")
        db.execSQL("INSERT INTO fixed_tasks (title, position, active, updatedAt) VALUES ('الرياضة', 2, 0, 9100)")

        migrate()

        db.rawQuery("SELECT title, position, active, updatedAt, durationMin, anchorKind, anchorRef FROM fixed_tasks ORDER BY position", null).use { c ->
            assertEquals("عدد المهام بعد الترقية", 2, c.count)
            c.moveToFirst()
            assertEquals("العنوان ما اتغيّرش", "ورد القرآن", c.getString(0))
            assertEquals("الترتيب ما اتغيّرش", 1, c.getInt(1))
            assertEquals("التفعيل ما اتغيّرش", 1, c.getInt(2))
            assertEquals("وقت التعديل ما اتغيّرش", 9000L, c.getLong(3))
            // ٠ = مالهاش مدة. مهمة قديمة تفضل حدث نقطي، مش صفر دقيقة.
            assertEquals("المدة الافتراضية", 0, c.getInt(4))
            // '' = بلا مرساة. مهمة حرة مش مرتبطة بحاجة.
            assertEquals("نوع المرساة الافتراضي", "", c.getString(5))
            assertEquals("مرجع المرساة الافتراضي", "", c.getString(6))
            c.moveToNext()
            assertEquals("المهمة المعطّلة عايشة", 0, c.getInt(2))
        }
    }

    @Test fun oldPrayerStateSurvivesWithUnknownState() {
        db.execSQL("INSERT INTO prayer_state (date, prayer, done, timeText, updatedAt) VALUES ('2026-12-13', 'الفجر', 1, '٥:١٢', 9000)")

        migrate()

        db.rawQuery("SELECT date, prayer, done, timeText, updatedAt, state FROM prayer_state", null).use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("2026-12-13", c.getString(0))
            assertEquals("الفجر", c.getString(1))
            assertEquals("معلّمة كمُصلّاة زي ما كانت", 1, c.getInt(2))
            assertEquals("وقت الصلاة ما اتغيّرش", "٥:١٢", c.getString(3))
            assertEquals(9000L, c.getLong(4))
            // «مش معروف» — مش بنحسب حالة صلاة قديمة بأثر رجعي.
            assertEquals("الحالة الافتراضية لسجل قديم", "", c.getString(5))
        }
    }

    @Test fun newColumnsAcceptRealValuesAfterMigration() {
        migrate()

        db.execSQL(
            "INSERT INTO fixed_tasks (title, position, active, updatedAt, durationMin, anchorKind, anchorRef) " +
                "VALUES ('مراجعة', 1, 1, 10000, 30, 'prayer', 'الفجر+30')"
        )
        db.execSQL(
            "INSERT INTO prayer_state (date, prayer, done, timeText, updatedAt, state) " +
                "VALUES ('2026-12-14', 'العصر', 1, '٣:٤٠', 10000, 'late')"
        )

        db.rawQuery("SELECT durationMin, anchorKind, anchorRef FROM fixed_tasks", null).use { c ->
            c.moveToFirst()
            assertEquals(30, c.getInt(0))
            assertEquals("prayer", c.getString(1))
            assertEquals("الفجر+30", c.getString(2))
        }
        db.rawQuery("SELECT state FROM prayer_state", null).use { c ->
            c.moveToFirst()
            assertEquals("late", c.getString(0))
        }
    }

    /** الأعمدة الجديدة `NOT NULL`: مفيش حالة بتسيبها فاضية بـNULL بدل قيمة مفهومة. */
    @Test fun newColumnsRejectNull() {
        migrate()
        var threw = false
        try {
            db.execSQL("INSERT INTO fixed_tasks (title, position, active, updatedAt, anchorKind) VALUES ('x', 1, 1, 0, NULL)")
        } catch (e: Throwable) { threw = true }
        assertTrue("العمود لازم يرفض NULL", threw)
    }
}
