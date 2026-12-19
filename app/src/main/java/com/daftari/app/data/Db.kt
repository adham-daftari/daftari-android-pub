package com.daftari.app.data

import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

@Entity(tableName = "days")
data class DayEntry(
    @PrimaryKey val date: String,
    var intention: String = "",
    var phraseIndex: Int = -1,
    var q1: String = "", var q2: String = "", var q3: String = "",
    var q4: String = "", var q5: String = "", var q6: String = "",
    var stars: Int = 0,
    var extraHours: String = "",
    var progress: Int = 0,
    @ColumnInfo(defaultValue = "0") var updatedAt: Long = 0
)

@Entity(tableName = "fixed_tasks")
data class FixedTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val position: Int,
    val active: Boolean = true,
    /** وقت آخر تعديل (ms) — لازم للدمج على مستوى السجل عند الاستيراد. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    /**
     * مدة المهمة بالدقايق. **٠ معناها «مالهاش مدة»** (حدث نقطي)، مش «صفر دقيقة».
     * المهمة من غير مدة تفضل زي ما هي، فالسجلات القديمة بتتقري صح بعد الترقية.
     */
    @ColumnInfo(defaultValue = "0") val durationMin: Int = 0,
    /**
     * نوع المرساة اللي المهمة متعلّقة بيها: `""` بلا مرساة · `"time"` وقت محدد ·
     * `"prayer"` صلاة · `"place"` مكان. القيمة الفاضية هي الأصل: مهمة حرة مش مرتبطة بحاجة.
     */
    @ColumnInfo(defaultValue = "''") val anchorKind: String = "",
    /** مرجع المرساة اللي بيخص [anchorKind]: `"05:30"` لوقت، `"الفجر+30"` لصلاة، معرّف مكان. */
    @ColumnInfo(defaultValue = "''") val anchorRef: String = ""
)

@Entity(tableName = "fixed_task_state", primaryKeys = ["date", "taskId"])
data class FixedTaskState(val date: String, val taskId: Long, val done: Boolean, @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0)

@Entity(tableName = "prayer_state", primaryKeys = ["date", "prayer"])
data class PrayerState(
    val date: String,
    val prayer: String,
    val done: Boolean,
    val timeText: String,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    /**
     * ITM-0020 — حالة الصلاة **وقت ما المستخدم علّمها**: `"in"` في وقتها · `"late"` متأخرة ·
     * `"missed"` فائتة · `""` سجل قديم مش معروف.
     *
     * **مش بنحسبها بأثر رجعي:** صلاة قديمة اتعلّمت قبل الترقية ما نعرفش كانت في وقتها ولا لأ،
     * فبنقول «مش معروف» بدل ما نخترع تاريخ. الحساب بيبدأ من الترقية وطالع.
     */
    @ColumnInfo(defaultValue = "''") val state: String = ""
)

@Entity(tableName = "hour_tasks", primaryKeys = ["date", "hour"])
data class HourTask(val date: String, val hour: Int, val task: String = "", val done: Boolean = false, @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0)

data class HabitCount(val title: String, val cnt: Int)

@Dao
interface DaftariDao {
    @Query("SELECT * FROM days WHERE date = :date") suspend fun day(date: String): DayEntry?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveDay(d: DayEntry)
    @Query("SELECT * FROM days ORDER BY date DESC") suspend fun allDays(): List<DayEntry>
    @Query("SELECT COUNT(*) FROM days") suspend fun dayCount(): Int
    @Query("SELECT AVG(progress) FROM days") suspend fun avgProgress(): Double?

    @Query("SELECT * FROM fixed_tasks WHERE active = 1 ORDER BY position") suspend fun activeTasks(): List<FixedTask>
    @Query("SELECT COUNT(*) FROM fixed_tasks WHERE active = 1") suspend fun activeTaskCount(): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveTask(t: FixedTask): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveTasks(list: List<FixedTask>)
    @Update suspend fun updateTask(t: FixedTask)
    @Query("DELETE FROM fixed_task_state WHERE taskId = :id") suspend fun clearTaskStates(id: Long)

    @Query("SELECT * FROM fixed_task_state WHERE date = :date") suspend fun taskStates(date: String): List<FixedTaskState>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveTaskState(s: FixedTaskState)

    @Query("SELECT * FROM prayer_state WHERE date = :date") suspend fun prayerStates(date: String): List<PrayerState>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun savePrayerState(s: PrayerState)

    @Query("SELECT * FROM hour_tasks WHERE date = :date") suspend fun hourTasks(date: String): List<HourTask>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveHourTask(t: HourTask)

    @Query("SELECT t.title AS title, COUNT(s.date) AS cnt FROM fixed_task_state s JOIN fixed_tasks t ON t.id = s.taskId WHERE s.done = 1 GROUP BY s.taskId ORDER BY cnt DESC")
    suspend fun habitCounts(): List<HabitCount>

    @Query("SELECT * FROM fixed_tasks") suspend fun allTasks(): List<FixedTask>
    @Query("SELECT * FROM fixed_task_state") suspend fun allTaskStates(): List<FixedTaskState>
    @Query("SELECT * FROM prayer_state") suspend fun allPrayerStates(): List<PrayerState>
    @Query("SELECT * FROM hour_tasks") suspend fun allHourTasks(): List<HourTask>
    // حذف سجل واحد — بيستخدمه مسار الاستيراد بالدمج (BackupImport) لما الدمج يحسم بحذف سجل.
    @Query("DELETE FROM days WHERE date = :date") suspend fun deleteDay(date: String)
    @Query("DELETE FROM fixed_tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM fixed_task_state WHERE date = :date AND taskId = :taskId") suspend fun deleteTaskState(date: String, taskId: Long)
    @Query("DELETE FROM prayer_state WHERE date = :date AND prayer = :prayer") suspend fun deletePrayerState(date: String, prayer: String)
    @Query("DELETE FROM hour_tasks WHERE date = :date AND hour = :hour") suspend fun deleteHourTask(date: String, hour: Int)

    @Query("DELETE FROM days") suspend fun wipeDays()
    @Query("DELETE FROM fixed_tasks") suspend fun wipeTasks()
    @Query("DELETE FROM fixed_task_state") suspend fun wipeTaskStates()
    @Query("DELETE FROM prayer_state") suspend fun wipePrayerStates()
    @Query("DELETE FROM hour_tasks") suspend fun wipeHourTasks()
}

@Database(entities = [DayEntry::class, FixedTask::class, FixedTaskState::class, PrayerState::class, HourTask::class], version = 3)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): DaftariDao
    companion object {
        /**
         * هجرة ١ → ٢: عمود `updatedAt` على أربع جداول.
         *
         * **مهم:** النسخة القديمة كانت بتستخدم `fallbackToDestructiveMigration()`،
         * يعني أي تغيير في المخطط كان بيمسح دفتر المستخدم كله في صمت. اتشال،
         * وبقى في هجرة صريحة. أي مخطط جديد بعد كده لازم هجرة معاه.
         *
         * القيمة الافتراضية ٠ = «مش معروف وقت تعديله»، فالدمج يعتبره الأقدم
         * ومش بيغلب أي تعديل حقيقي.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE fixed_tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE fixed_task_state ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE prayer_state ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE hour_tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var I: AppDb? = null
        fun get(ctx: Context): AppDb = I ?: synchronized(this) {
            I ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "daftari.db")
                .addMigrations(MIGRATION_1_2, AppMigrations.MIGRATION_2_3).build().also { I = it }
        }
    }
}

object Defaults {
    val fixedTasks = listOf("ورد القرآن","أذكار الصباح","أذكار المساء","الرياضة","القراءة","النوم المبكر","صلاة الضحى","الصدقة","شرب الماء","الدعاء")
    val prayers = listOf("الفجر","الظهر","العصر","المغرب","العشاء")
}
