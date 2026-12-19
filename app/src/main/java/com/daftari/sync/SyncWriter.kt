package com.daftari.sync

/**
 * The only way a change becomes an op.
 *
 * Every write goes through [SyncPolicy] first, so a key classified LOCAL_ONLY or NEVER cannot be
 * uploaded by accident, by a new screen, or by a future contributor who did not read the table.
 * A refused write returns false and leaves no trace; it is not an exception, because a local-only
 * setting changing is a normal thing that happens all day.
 */
class SyncWriter(private val clock: HlcClock) {

    private val out = ArrayList<Op>()

    fun set(record: String, field: String, value: String): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.SET, record, field, value, hlc, seen) }

    fun del(record: String): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.DEL, record, "", "", hlc, seen) }

    fun add(record: String, field: String, member: String): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.ADD, record, field, member, hlc, seen) }

    fun remove(record: String, field: String, member: String): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.REM, record, field, member, hlc, seen) }

    fun delta(record: String, field: String, by: Long): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.DELTA, record, field, by.toString(), hlc, seen) }

    fun reset(record: String, field: String, base: Long): Boolean =
        emit(record) { seen, hlc -> Op(OpKind.RESET, record, field, base.toString(), hlc, seen) }

    /** SharedPreferences convenience: record id is `prefs:<key>`. */
    fun setPref(key: String, value: String): Boolean = set("prefs:$key", "value", value)

    private inline fun emit(record: String, build: (Hlc, Hlc) -> Op): Boolean {
        if (!SyncPolicy.mayLeaveRecord(record)) return false
        val seen = clock.seen()
        val hlc = clock.next()
        out.add(build(seen, hlc))
        return true
    }

    /** Ops produced since the last call, and forget them. */
    fun drain(): List<Op> {
        val copy = out.toList()
        out.clear()
        return copy
    }

    fun pending(): List<Op> = out.toList()
}
