package com.daftari.sync.android

import com.daftari.sync.Op
import com.daftari.sync.TrashEntry

/**
 * The local op log, as the facade needs it. Implemented by [RoomOpStore] over `daftari_sync.db`.
 * Kept as an interface so the facade has no Room types in it and can be tested with a fake.
 */
interface OpStore {
    fun loadAll(): List<Op>
    fun has(opId: String): Boolean
    fun append(ops: List<Op>)
    fun pendingCount(): Int
    fun lastSyncAt(): Long
    fun setLastSync(atMs: Long, result: String)
    fun putTrash(entries: List<TrashEntry>, nowMs: Long)
    fun trash(): List<TrashEntry>
    fun purgeTrash(beforeMs: Long)

    /** Delete the ops the compactor marked as dead weight. */
    fun compact(plan: com.daftari.sync.Compactor.Plan)
}
