package com.daftari.sync

/**
 * Keeping the per-device file from growing without a limit.
 *
 * A device's file is its op log, and every edit adds a line. Without compaction it only grows. The
 * policy here is deliberately conservative, because throwing away the wrong op brings back a deleted
 * record on some other device:
 *
 * **1. A deleted record is reduced to its tombstone, once the trash window has passed.**
 *    Before the window ends nothing is dropped, so the user can still restore from the trash.
 *    After it, everything the record ever held is dropped and one DEL op stays. The tombstone is
 *    never dropped: it is the only thing that keeps the record deleted on a device that still has an
 *    old copy.
 *
 * **2. A live record keeps the winning op of every field, plus any op that was concurrent with the
 *    winner.** Causal history (a value that was overwritten by a device that had already seen it)
 *    is dead weight: no merge can ever pick it again. Concurrent losers are kept because they are
 *    what the conflict list shows the user.
 *
 * **3. Set members keep their latest add and latest remove; counters keep every delta.**
 *    A counter delta is a contribution, not a state, so summing it later still needs it. Compacting
 *    counters into a reset would drop a concurrent contribution from another device.
 *
 * What is left after compaction: one line per live field, two per set member, every counter delta,
 * and one line per deleted record. That is bounded by what the user has, not by how long they use it.
 */
object Compactor {

    /** Same number the trash uses, so the text on screen and the purge can never disagree. */
    const val RETENTION_DAYS = 30

    fun retentionMs(days: Int = RETENTION_DAYS): Long = days.toLong() * 24L * 60L * 60L * 1000L

    data class Plan(val keep: List<Op>, val drop: List<Op>) {
        val dropped: Int get() = drop.size
        val kept: Int get() = keep.size
    }

    fun plan(ops: List<Op>, nowMs: Long, retentionDays: Int = RETENTION_DAYS): Plan {
        val keep = LinkedHashSet<String>()          // op ids
        val byId = LinkedHashMap<String, Op>()
        for (op in ops) byId[op.id] = op

        for ((_, recordOps) in ops.groupBy { it.record }) {
            val tomb = recordOps.filter { it.kind == OpKind.DEL }.maxByOrNull { it.hlc }
            val aliveAfterTomb = tomb != null && recordOps.any { it.kind != OpKind.DEL && it.seen >= tomb.hlc }
            val oldEnough = tomb != null && tomb.hlc.wall < nowMs - retentionMs(retentionDays)

            if (tomb != null && oldEnough && !aliveAfterTomb) {
                keep.add(tomb.id)                    // the tombstone survives, everything else goes
                continue
            }

            if (tomb != null) keep.add(tomb.id)

            // fields: the winner plus its concurrent losers
            for ((_, fieldOps) in recordOps.filter { it.kind == OpKind.SET }.groupBy { it.field }) {
                val winner = fieldOps.maxByOrNull { it.hlc } ?: continue
                keep.add(winner.id)
                for (other in fieldOps) {
                    if (other.id == winner.id) continue
                    if (MergeEngine.concurrent(winner.hlc, winner.seen, other.hlc, other.seen)) keep.add(other.id)
                }
            }
            // sets: the latest add and the latest remove per member
            for ((_, memberOps) in recordOps.filter { it.kind == OpKind.ADD || it.kind == OpKind.REM }.groupBy { it.field + "|" + it.value }) {
                memberOps.filter { it.kind == OpKind.ADD }.maxByOrNull { it.hlc }?.let { keep.add(it.id) }
                memberOps.filter { it.kind == OpKind.REM }.maxByOrNull { it.hlc }?.let { keep.add(it.id) }
            }
            // counters: every delta, plus the latest reset
            recordOps.filter { it.kind == OpKind.DELTA }.forEach { keep.add(it.id) }
            recordOps.filter { it.kind == OpKind.RESET }.maxByOrNull { it.hlc }?.let { keep.add(it.id) }
        }

        val keptOps = ops.filter { it.id in keep }
        val droppedOps = ops.filter { it.id !in keep }
        return Plan(keptOps, droppedOps)
    }
}
