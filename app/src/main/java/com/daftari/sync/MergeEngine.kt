package com.daftari.sync

/** One write to one field, kept with the stamp it was written at and what its author had seen. */
data class FieldWrite(val value: String, val hlc: Hlc, val seen: Hlc)

/** One membership change on a set field. */
data class MemberWrite(val add: Boolean, val hlc: Hlc, val seen: Hlc)

/** A field value that lost a concurrent race, kept so the user can be shown what was replaced. */
data class Conflict(
    val record: String,
    val field: String,
    val winner: String,
    val winnerHlc: Hlc,
    val loser: String,
    val loserHlc: Hlc
)

/** A deleted record's last values, kept so a delete that raced an edit never destroys the edit. */
data class TrashEntry(val record: String, val deletedAt: Hlc, val values: Map<String, String>)

/** What a screen reads: the resolved state of one record. */
data class RecordView(
    val id: String,
    val fields: Map<String, String>,
    val sets: Map<String, List<String>>,
    val counters: Map<String, Long>,
    /** Highest stamp that produced this record; adapters write it into the row's own updatedAt. */
    val stamp: Hlc = Hlc.ZERO
)

private class Rec {
    val fields = LinkedHashMap<String, MutableList<FieldWrite>>()
    val sets = LinkedHashMap<String, LinkedHashMap<String, MutableList<MemberWrite>>>()
    val deltas = LinkedHashMap<String, LinkedHashMap<String, Pair<Hlc, Long>>>()   // field -> hlc -> (hlc, by)
    val resets = LinkedHashMap<String, MutableList<FieldWrite>>()                 // field -> reset writes (value = base)
    val deletes = ArrayList<Hlc>()
}

/**
 * The conflict rule, as code.
 *
 * 1. A record is a bag of fields, not a blob. Two devices editing different fields of the same day
 *    both keep their edit.
 * 2. On one field, the write with the greater stamp wins. Every device computes the same winner
 *    because the stamp is the same on every device; no wall clock is trusted.
 * 3. A delete beats a write that was made without knowing about the delete. The deleted record's
 *    values go to trash, so the loser is recoverable, never gone.
 * 4. A write made by a device that had already seen the delete wins: that is the user deliberately
 *    re-creating the record, not a race.
 * 5. Set members merge one by one (add beats an earlier remove, remove beats an earlier add).
 * 6. Counters add up per device; a reset clears everything written before it and nothing after.
 *
 * The engine is order-independent and idempotent: feeding the same ops in any order, or twice,
 * produces the same views, the same conflicts and the same trash. Both properties are tested.
 */
class MergeEngine {

    private val recs = LinkedHashMap<String, Rec>()
    private val applied = HashSet<String>()

    fun apply(op: Op): Boolean {
        if (!applied.add(op.id)) return false          // idempotent: the same op twice changes nothing
        val r = recs.getOrPut(op.record) { Rec() }
        when (op.kind) {
            OpKind.SET -> r.fields.getOrPut(op.field) { ArrayList() }.add(FieldWrite(op.value, op.hlc, op.seen))
            OpKind.ADD, OpKind.REM -> r.sets.getOrPut(op.field) { LinkedHashMap() }
                .getOrPut(op.value) { ArrayList() }.add(MemberWrite(op.kind == OpKind.ADD, op.hlc, op.seen))
            OpKind.DELTA -> r.deltas.getOrPut(op.field) { LinkedHashMap() }[op.hlc.encode()] =
                op.hlc to (op.value.toLongOrNull() ?: 0L)
            OpKind.RESET -> r.resets.getOrPut(op.field) { ArrayList() }.add(FieldWrite(op.value, op.hlc, op.seen))
            OpKind.DEL -> r.deletes.add(op.hlc)
        }
        return true
    }

    fun applyAll(ops: Iterable<Op>) {
        for (op in ops) apply(op)
    }

    /** Highest stamp the engine has seen anywhere, for the next snapshot's watermark. */
    fun watermark(): Hlc {
        var w = Hlc.ZERO
        for (r in recs.values) {
            for (list in r.fields.values) for (f in list) { if (f.hlc > w) w = f.hlc; if (f.seen > w) w = f.seen }
            for (byMember in r.sets.values) for (list in byMember.values) for (m in list) { if (m.hlc > w) w = m.hlc; if (m.seen > w) w = m.seen }
            for (byHlc in r.deltas.values) for (p in byHlc.values) if (p.first > w) w = p.first
            for (list in r.resets.values) for (f in list) { if (f.hlc > w) w = f.hlc; if (f.seen > w) w = f.seen }
            for (d in r.deletes) if (d > w) w = d
        }
        return w
    }

    fun records(): Set<String> = recs.keys.toSet()

    fun materialize(): Map<String, RecordView> {
        val out = LinkedHashMap<String, RecordView>()
        for ((id, r) in recs) {
            val tomb = r.deletes.maxOrNull()
            if (tomb != null && !resurrected(r, tomb)) continue
            val fields = LinkedHashMap<String, String>()
            for ((name, writes) in r.fields) {
                val win = writes.filter { after(it.hlc, tomb) }.maxByOrNull { it.hlc } ?: continue
                fields[name] = win.value
            }
            val sets = LinkedHashMap<String, List<String>>()
            for ((name, byMember) in r.sets) {
                val live = ArrayList<String>()
                for ((member, writes) in byMember) {
                    val add = writes.filter { it.add && after(it.hlc, tomb) }.maxByOrNull { it.hlc }
                    val rem = writes.filter { !it.add && after(it.hlc, tomb) }.maxByOrNull { it.hlc }
                    if (add != null && (rem == null || add.hlc > rem.hlc)) live.add(member)
                }
                sets[name] = live.sorted()
            }
            val counters = LinkedHashMap<String, Long>()
            for ((name, byHlc) in r.deltas) counters[name] = counterValue(r, name, tomb)
            for ((name, _) in r.resets) counters.putIfAbsent(name, counterValue(r, name, tomb))
            var stamp = Hlc.ZERO
            for (list in r.fields.values) for (f in list) if (f.hlc > stamp) stamp = f.hlc
            for (byMember in r.sets.values) for (list in byMember.values) for (m in list) if (m.hlc > stamp) stamp = m.hlc
            for (byHlc in r.deltas.values) for (p in byHlc.values) if (p.first > stamp) stamp = p.first
            for (list in r.resets.values) for (f in list) if (f.hlc > stamp) stamp = f.hlc
            out[id] = RecordView(id, fields, sets, counters, stamp)
        }
        return out
    }

    private fun counterValue(r: Rec, field: String, tomb: Hlc?): Long {
        val reset = r.resets[field]?.filter { after(it.hlc, tomb) }?.maxByOrNull { it.hlc }
        var v = reset?.value?.toLongOrNull() ?: 0L
        for ((_, p) in r.deltas[field] ?: emptyMap()) {
            if (!after(p.first, tomb)) continue
            if (reset == null || p.first > reset.hlc) v += p.second
        }
        return v
    }

    /**
     * A delete clears the record's history: only writes made after the delete belong to the record
     * that a deliberate re-create starts. Without this a resurrected counter would inherit counts
     * from the record the user deleted.
     */
    private fun after(hlc: Hlc, tomb: Hlc?): Boolean = tomb == null || hlc > tomb

    private fun resurrected(r: Rec, tomb: Hlc): Boolean {
        for (list in r.fields.values) for (f in list) if (f.seen >= tomb) return true
        for (byMember in r.sets.values) for (list in byMember.values) for (m in list) if (m.seen >= tomb) return true
        for (byHlc in r.deltas.values) for (p in byHlc.values) if (p.first >= tomb) return true
        for (list in r.resets.values) for (f in list) if (f.seen >= tomb) return true
        return false
    }

    /**
     * Concurrent writes that lost. A write is concurrent with the winner when neither author had
     * seen the other's write; a write the winner's author had seen is simply an older value.
     */
    fun conflicts(): List<Conflict> {
        val out = ArrayList<Conflict>()
        for ((id, r) in recs) {
            val tomb = r.deletes.maxOrNull()
            val deleted = tomb != null && !resurrected(r, tomb)
            for ((name, writes) in r.fields) {
                val win = writes.maxByOrNull { it.hlc } ?: continue
                for (other in writes) {
                    if (other === win || other.hlc == win.hlc) continue
                    if (other.value == win.value) continue
                    if (!concurrent(win.hlc, win.seen, other.hlc, other.seen)) continue
                    if (deleted && other.hlc > win.hlc) continue
                    out.add(Conflict(id, name, win.value, win.hlc, other.value, other.hlc))
                }
            }
        }
        out.sortWith(compareBy({ it.record }, { it.field }, { it.loserHlc.encode() }))
        return out
    }

    /** Values of records that are deleted right now. The adapter copies these to its trash table. */
    fun trashEntries(): List<TrashEntry> {
        val out = ArrayList<TrashEntry>()
        for ((id, r) in recs) {
            val tomb = r.deletes.maxOrNull() ?: continue
            if (resurrected(r, tomb)) continue
            val values = LinkedHashMap<String, String>()
            for ((name, writes) in r.fields) {
                writes.maxByOrNull { it.hlc }?.let { values[name] = it.value }
            }
            for ((name, byMember) in r.sets) {
                val live = byMember.filter { (_, writes) ->
                    val add = writes.filter { it.add }.maxByOrNull { it.hlc }
                    val rem = writes.filter { !it.add }.maxByOrNull { it.hlc }
                    add != null && (rem == null || add.hlc > rem.hlc)
                }.keys
                if (live.isNotEmpty()) values[name] = live.joinToString(",")
            }
            for ((name, byHlc) in r.deltas) {
                if (byHlc.isNotEmpty()) values["$name#"] = counterValue(r, name, null).toString()
            }
            if (values.isNotEmpty()) out.add(TrashEntry(id, tomb, values))
        }
        return out
    }

    /** Stable digest of the resolved state, for tests and for "did anything change?" checks. */
    fun digest(): String {
        val sb = StringBuilder()
        for ((id, v) in materialize().toSortedMap()) {
            sb.append(id).append('{')
            for ((k, value) in v.fields.toSortedMap()) sb.append(k).append('=').append(value).append(';')
            for ((k, list) in v.sets.toSortedMap()) sb.append(k).append("=[").append(list.joinToString(",")).append("];")
            for ((k, n) in v.counters.toSortedMap()) sb.append(k).append('#').append(n).append(';')
            sb.append("}\n")
        }
        return sb.toString()
    }

    companion object {
        /** True when neither author had seen the other's write. */
        fun concurrent(aHlc: Hlc, aSeen: Hlc, bHlc: Hlc, bSeen: Hlc): Boolean =
            aSeen < bHlc && bSeen < aHlc
    }
}
