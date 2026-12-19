package com.daftari.sync.android

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.daftari.sync.Hlc
import com.daftari.sync.Json
import com.daftari.sync.Op
import com.daftari.sync.OpKind
import com.daftari.sync.TrashEntry

/**
 * The sync layer's own database: `daftari_sync.db`.
 *
 * A separate database, deliberately. The app's database (`daftari.db`) is the user's diary and has
 * already been through one migration; adding three tables to it would mean another version bump on
 * the file that holds everything the user wrote. This one can be dropped and rebuilt from Drive
 * without touching a single entry the user made.
 *
 * Nothing here is Android-specific except Room itself, so the merge stays in `com.daftari.sync`
 * where it is tested on the JVM.
 */
@Entity(tableName = "sync_ops")
data class SyncOpRow(
    @PrimaryKey val opId: String,
    val kind: String,
    val record: String,
    val field: String,
    val value: String,
    val hlc: String,
    val seen: String,
    val device: String,
    val createdAt: Long
)

@Entity(tableName = "sync_trash")
data class SyncTrashRow(
    @PrimaryKey val record: String,
    val deletedHlc: String,
    val valuesJson: String,
    val deletedAt: Long
)

@Entity(tableName = "sync_state")
data class SyncStateRow(
    @PrimaryKey val id: Int = 1,
    val device: String,
    val watermark: String,
    val lastSyncAt: Long,
    val lastResult: String
)

@Dao
interface SyncDao {

    @Query("SELECT * FROM sync_ops ORDER BY hlc")
    fun allOps(): List<SyncOpRow>

    @Query("SELECT COUNT(*) FROM sync_ops WHERE opId = :opId")
    fun count(opId: String): Int

    @Query("SELECT * FROM sync_ops WHERE record = :record ORDER BY hlc")
    fun opsFor(record: String): List<SyncOpRow>

    @Query("SELECT MAX(hlc) FROM sync_ops")
    fun maxHlc(): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertOps(rows: List<SyncOpRow>)

    @Query("SELECT COUNT(*) FROM sync_ops")
    fun opCount(): Int

    @Query("SELECT COUNT(*) FROM sync_ops WHERE createdAt > (SELECT lastSyncAt FROM sync_state WHERE id = 1)")
    fun pendingCount(): Int

    @Query("SELECT lastSyncAt FROM sync_state WHERE id = 1")
    fun lastSyncAt(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putState(row: SyncStateRow)

    @Query("UPDATE sync_state SET lastSyncAt = :at, lastResult = :result WHERE id = 1")
    fun setLastSync(at: Long, result: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putTrash(rows: List<SyncTrashRow>)

    @Query("SELECT * FROM sync_trash ORDER BY deletedAt DESC")
    fun trash(): List<SyncTrashRow>

    @Query("DELETE FROM sync_trash WHERE deletedAt < :before")
    fun purgeTrash(before: Long)

    @Query("DELETE FROM sync_trash WHERE record = :record")
    fun dropTrash(record: String)

    @Query("DELETE FROM sync_ops WHERE opId IN (:ids)")
    fun deleteOps(ids: List<String>): Int
}

@Database(entities = [SyncOpRow::class, SyncTrashRow::class, SyncStateRow::class], version = 1, exportSchema = false)
abstract class SyncDb : RoomDatabase() {
    abstract fun dao(): SyncDao

    companion object {
        @Volatile private var instance: SyncDb? = null

        fun get(ctx: Context): SyncDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, SyncDb::class.java, "daftari_sync.db")
                .fallbackToDestructiveMigration()   // safe here: this file is a cache of the remote log
                .build()
                .also { instance = it }
        }
    }
}

/** [OpStore] over Room. All calls run on the caller's background thread. */
class RoomOpStore(context: Context, private val device: String) : OpStore {

    private val dao = SyncDb.get(context).dao()

    override fun loadAll(): List<Op> = dao.allOps().mapNotNull { row ->
        val hlc = Hlc.parse(row.hlc) ?: return@mapNotNull null
        val seen = Hlc.parse(row.seen) ?: Hlc.ZERO
        val kind = try { OpKind.valueOf(row.kind) } catch (e: Exception) { return@mapNotNull null }
        Op(kind, row.record, row.field, row.value, hlc, seen)
    }

    override fun has(opId: String): Boolean = dao.count(opId) > 0

    override fun append(ops: List<Op>) {
        if (ops.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertOps(ops.map {
            SyncOpRow(it.id, it.kind.name, it.record, it.field, it.value, it.hlc.encode(), it.seen.encode(), it.device, now)
        })
        val watermark = dao.maxHlc() ?: Hlc.ZERO.encode()
        dao.putState(SyncStateRow(1, device, watermark, dao.lastSyncAt() ?: 0L, ""))
    }

    override fun pendingCount(): Int = dao.pendingCount()

    override fun lastSyncAt(): Long = dao.lastSyncAt() ?: 0L

    override fun setLastSync(atMs: Long, result: String) {
        dao.putState(SyncStateRow(1, device, dao.maxHlc() ?: Hlc.ZERO.encode(), atMs, result))
    }

    override fun putTrash(entries: List<TrashEntry>, nowMs: Long) {
        if (entries.isEmpty()) return
        dao.putTrash(entries.map {
            SyncTrashRow(it.record, it.deletedAt.encode(), Json.write(it.values), nowMs)
        })
    }

    override fun trash(): List<TrashEntry> = dao.trash().mapNotNull { row ->
        val at = Hlc.parse(row.deletedHlc) ?: return@mapNotNull null
        @Suppress("UNCHECKED_CAST")
        val values = (Json.parse(row.valuesJson) as? Map<String, Any?>)
            ?.mapValues { (_, v) -> v?.toString() ?: "" } ?: emptyMap()
        TrashEntry(row.record, at, values)
    }

    override fun purgeTrash(beforeMs: Long) = dao.purgeTrash(beforeMs)

    /**
     * Drops the ops the compactor decided are dead weight. The plan comes from the tested core
     * ([com.daftari.sync.Compactor]), so this only does the deleting.
     */
    override fun compact(plan: com.daftari.sync.Compactor.Plan) {
        if (plan.drop.isEmpty()) return
        plan.drop.map { it.id }.chunked(500).forEach { dao.deleteOps(it) }
    }

    fun forgetTrash(record: String) = dao.dropTrash(record)
}
