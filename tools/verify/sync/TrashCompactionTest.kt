package com.daftari.sync

import kotlin.random.Random

// The local trash (never Google Drive trash) and compaction of the op log.

internal fun trashTests() {
    section("Trash and restore (no Google Drive trash is involved)")

    // a deleted record's values are recoverable, and restoring resurrects it on every device
    run {
        val phone = Device("phone", 1000)
        phone.writer.set("days:2026-12-13", "q1", "كلام هضيّعه بالغلط")
        val first = phone.ops()
        val engine0 = engine(first)
        check("before the delete the record is there", engine0.view("days:2026-12-13") != null)

        phone.nowMs = 2000
        phone.writer.del("days:2026-12-13")
        val delOps = phone.ops()
        val engine1 = engine(first, delOps)
        check("after the delete it is gone from the view", engine1.view("days:2026-12-13") == null)
        val trash = engine1.trashEntries()
        check("the values are in the trash", trash.size == 1 && trash[0].values["q1"] == "كلام هضيّعه بالغلط")

        // restore: a fresh write whose seen includes the delete
        phone.nowMs = 3000
        phone.clock.observe(engine1.watermark())
        val writer = SyncWriter(phone.clock)
        val n = Restore.opsFor(trash[0], writer)
        check("restore writes the values back", n == 1, "n=$n")
        val restored = engine(first, delOps, writer.drain())
        check("the record is alive again", restored.view("days:2026-12-13")?.fields?.get("q1") == "كلام هضيّعه بالغلط")
        check("and the trash entry no longer applies", restored.trashEntries().isEmpty())
    }

    // a set record: members come back one by one, not as one comma string
    run {
        val phone = Device("phone", 1000)
        phone.writer.add("prefs:bookmarks", "value", "2:255")
        phone.writer.add("prefs:bookmarks", "value", "18:10")
        val adds = phone.ops()
        phone.nowMs = 2000
        phone.writer.del("prefs:bookmarks")
        val del = phone.ops()
        val engine = engine(adds, del)
        val entry = engine.trashEntries().first()
        check("a deleted bookmark set is kept as its members", entry.values["value"] == "2:255,18:10", entry.values.toString())

        phone.nowMs = 3000
        phone.clock.observe(engine.watermark())
        val writer = SyncWriter(phone.clock)
        Restore.opsFor(entry, writer)
        val restored = engine(adds, del, writer.drain())
        check("both bookmarks are back", restored.view("prefs:bookmarks")?.sets?.get("value") == listOf("18:10", "2:255"),
            restored.view("prefs:bookmarks")?.toString() ?: "null")
    }

    // a counter record comes back as a reset, not as a delta (otherwise the number doubles)
    run {
        val phone = Device("phone", 1000)
        phone.writer.delta("sabha:2026-12-13:phone", "count", 33)
        val deltas = phone.ops()
        phone.nowMs = 2000
        phone.writer.del("sabha:2026-12-13:phone")
        val del = phone.ops()
        val engine = engine(deltas, del)
        val entry = engine.trashEntries().first()
        check("the counter value is kept", entry.values["count#"] == "33", entry.values.toString())

        phone.nowMs = 3000
        phone.clock.observe(engine.watermark())
        val writer = SyncWriter(phone.clock)
        Restore.opsFor(entry, writer)
        val restored = engine(deltas, del, writer.drain())
        check("the counter comes back as 33, not 66",
            restored.view("sabha:2026-12-13:phone")?.counters?.get("count") == 33L,
            restored.view("sabha:2026-12-13:phone")?.toString() ?: "null")
    }

    // every device that has the log computes the same trash, so restore is not tied to one phone
    run {
        val phone = Device("phone", 1000)
        phone.writer.set("days:2026-12-13", "q1", "قيمة")
        phone.nowMs = 2000
        phone.writer.del("days:2026-12-13")
        val ops = phone.ops()
        val a = engine(ops)
        val b = engine(ops.reversed())
        check("two devices agree on the trash", a.trashEntries() == b.trashEntries())
    }
}


internal fun compactionTests() {
    section("Compaction: the file stops growing, and nothing needed is dropped")

    val day = 24L * 60 * 60 * 1000

    // 1. a live field edited 20 times keeps one op, and the value is identical
    run {
        val phone = Device("phone", 1000)
        repeat(20) { i ->
            phone.nowMs += 10
            phone.writer.set("days:2026-12-13", "q1", "نسخة $i")
        }
        val ops = phone.ops()
        val before = engine(ops)
        val plan = Compactor.plan(ops, nowMs = 10_000_000L)
        check("20 causal edits collapse to one op", plan.kept == 1 && plan.dropped == 19, "keep=${plan.kept} drop=${plan.dropped}")
        val after = engine(plan.keep)
        check("the value is unchanged after compaction", after.digest() == before.digest())
    }

    // 2. a concurrent loser is kept, so the conflict list does not change
    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.set("days:2026-12-13", "q1", "أ")
        tablet.writer.set("days:2026-12-13", "q1", "ب")
        phone.nowMs = 2000
        phone.writer.set("days:2026-12-13", "q2", "حقل تاني")
        val ops = phone.ops() + tablet.ops()
        val before = engine(ops)
        val plan = Compactor.plan(ops, nowMs = 10_000_000L)
        val after = engine(plan.keep)
        check("the conflict survives compaction", after.conflicts() == before.conflicts(), after.conflicts().toString())
        check("and the state does too", after.digest() == before.digest())
    }

    // 3. an old deleted record keeps its tombstone and nothing else
    run {
        val phone = Device("phone", 1000)
        phone.writer.set("days:2026-12-13", "q1", "قيمة")
        phone.nowMs = 2000
        phone.writer.del("days:2026-12-13")
        val ops = phone.ops()
        val longAfter = 2000L + 31 * day
        val plan = Compactor.plan(ops, nowMs = longAfter)
        check("an old deleted record keeps only its tombstone",
            plan.keep.size == 1 && plan.keep[0].kind == OpKind.DEL, plan.keep.toString())
        val after = engine(plan.keep)
        check("and it stays deleted", after.view("days:2026-12-13") == null)
        check("its trash entry is gone with it", after.trashEntries().isEmpty())
    }

    // 4. inside the retention window nothing is dropped, so restore still works
    run {
        val phone = Device("phone", 1000)
        phone.writer.set("days:2026-12-13", "q1", "قيمة")
        phone.nowMs = 2000
        phone.writer.del("days:2026-12-13")
        val ops = phone.ops()
        val plan = Compactor.plan(ops, nowMs = 2000L + 10 * day)
        check("inside 30 days the record is left whole", plan.dropped == 0, "dropped=${plan.dropped}")
        check("so the trash can still restore it", engine(ops).trashEntries().size == 1)
    }

    // 5. a resurrected record is not treated as deleted
    run {
        val phone = Device("phone", 1000)
        phone.writer.set("days:2026-12-13", "q1", "قيمة")
        phone.nowMs = 2000
        phone.writer.del("days:2026-12-13")
        phone.clock.observe(Hlc(2000, 0, "phone"))
        phone.nowMs = 3000
        phone.writer.set("days:2026-12-13", "q1", "رجّعته")
        val ops = phone.ops()
        val longAfter = 3000L + 90 * day
        val plan = Compactor.plan(ops, nowMs = longAfter)
        val after = engine(plan.keep)
        check("a record brought back is not compacted away",
            after.view("days:2026-12-13")?.fields?.get("q1") == "رجّعته", plan.keep.toString())
        check("and its tombstone is kept", plan.keep.any { it.kind == OpKind.DEL })
    }

    // 6. sets keep one add and one remove per member; membership is identical
    run {
        val phone = Device("phone", 1000)
        phone.writer.add("prefs:bookmarks", "value", "2:255")
        phone.nowMs = 2000
        phone.writer.add("prefs:bookmarks", "value", "18:10")
        phone.nowMs = 3000
        phone.writer.remove("prefs:bookmarks", "value", "2:255")
        val ops = phone.ops()
        val plan = Compactor.plan(ops, nowMs = 10_000_000L)
        val before = engine(ops).view("prefs:bookmarks")?.sets?.get("value")
        val after = engine(plan.keep).view("prefs:bookmarks")?.sets?.get("value")
        check("membership is unchanged after compaction", before == after && after == listOf("18:10"), after.toString())
        check("three set ops stay three (each is needed)", plan.kept == 3, "kept=${plan.kept}")
    }

    // 7. counters keep every delta, because a delta is a contribution
    run {
        val phone = Device("phone", 1000)
        phone.writer.delta("sabha:2026-12-13:phone", "count", 10)
        phone.nowMs = 2000
        phone.writer.delta("sabha:2026-12-13:phone", "count", 20)
        val tablet = Device("tablet", 1500)
        tablet.writer.delta("sabha:2026-12-13:tablet", "count", 5)
        val ops = phone.ops() + tablet.ops()
        val plan = Compactor.plan(ops, nowMs = 10_000_000L)
        val total = engine(plan.keep).materialize().values.sumOf { it.counters["count"] ?: 0L }
        check("counter contributions survive compaction (10+20+5)", total == 35L, total.toString())
    }

    // 8. idempotent, and it does shrink
    run {
        val phone = Device("phone", 1000)
        repeat(10) { phone.nowMs += 5; phone.writer.set("todo:u1", "title", "نسخة $it") }
        phone.nowMs += 5; phone.writer.del("todo:u2")
        val ops = phone.ops()
        val once = Compactor.plan(ops, nowMs = 10_000_000L)
        val twice = Compactor.plan(once.keep, nowMs = 10_000_000L)
        check("compacting twice changes nothing", twice.keep == once.keep && twice.dropped == 0)
        check("the log got smaller", once.kept < ops.size, "kept=${once.kept} of ${ops.size}")
    }

    // 9. the number on screen is the number the purge uses
    check("the trash line states the retention the code applies",
        SyncUi.trashLine().contains(Trash.RETENTION_DAYS.toString()) && Trash.RETENTION_DAYS == 30,
        SyncUi.trashLine())
    check("the purge window and the text come from one constant",
        Trash.retentionMs() == Compactor.retentionMs(Compactor.RETENTION_DAYS))
}

fun main() {
    trashTests()
    compactionTests()
    finish()
}
