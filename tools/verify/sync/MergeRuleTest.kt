package com.daftari.sync

import kotlin.random.Random

// Group 1: the conflict rule - field-level merge, hybrid logical clock, delete beats the unseen edit,
// per-device counters that add up. Order-independent and idempotent.

internal fun hlcTests() {
    section("HLC")
    val h = Hlc(1_700_000_000_000L, 3, "phone")
    check("encode/parse round trip", Hlc.parse(h.encode()) == h, h.encode())
    check("wall clock decides first", Hlc(100, 9, "a") < Hlc(101, 0, "b"))
    check("counter decides next", Hlc(100, 1, "a") < Hlc(100, 2, "a"))
    check("device id breaks ties", Hlc(100, 0, "a") < Hlc(100, 0, "b"))
    val encoded = listOf(Hlc(99, 5, "a"), Hlc(100, 0, "a"), Hlc(100, 1, "a")).map { it.encode() }
    check("string order matches comparison order", encoded.sorted() == encoded)
    check("max ignores null", Hlc.max(null, h) == h)

    var t = 1000L
    val clock = HlcClock("phone") { t }
    val a = clock.next()
    t = 900L
    val b = clock.next()
    check("clock never goes backwards", b > a, a.encode() + " then " + b.encode())
    check("same wall clock advances the counter", b.wall == a.wall && b.counter == a.counter + 1)
    val remote = Hlc(5000, 7, "tablet")
    clock.observe(remote)
    check("observe raises the watermark", clock.seen() == remote)
    check("next after observe is greater", clock.next() > remote)
}

internal fun mergeScenarios() {
    section("Conflict rule: two devices, one record")

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.set("days:2026-12-13", "q1", "صليت الفجر في الجامع")
        tablet.writer.set("days:2026-12-13", "q2", "قريت صفحتين")
        val v = engine(phone.ops(), tablet.ops()).view("days:2026-12-13")
        check("R1 different fields both survive",
            v?.fields?.get("q1") == "صليت الفجر في الجامع" && v.fields["q2"] == "قريت صفحتين")
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 2000)
        phone.writer.set("days:2026-12-13", "q1", "نسخة الموبايل")
        tablet.writer.set("days:2026-12-13", "q1", "نسخة التابلت")
        val e = engine(phone.ops(), tablet.ops())
        val v = e.view("days:2026-12-13")
        check("R2 later write wins", v?.fields?.get("q1") == "نسخة التابلت", v?.fields?.get("q1") ?: "null")
        val c = e.conflicts()
        check("R2 loser is recorded", c.size == 1 && c[0].loser == "نسخة الموبايل" && c[0].winner == "نسخة التابلت", c.toString())
    }

    run {
        val phone = Device("phone", 2000)
        val tablet = Device("tablet", 2000)
        phone.writer.set("days:2026-12-13", "q1", "أ")
        tablet.writer.set("days:2026-12-13", "q1", "ب")
        val fromPhone = phone.ops()
        val fromTablet = tablet.ops()
        val e1 = engine(fromPhone, fromTablet)
        val e2 = engine(fromTablet, fromPhone)
        check("R2 same-millisecond tie resolves the same way everywhere", e1.digest() == e2.digest())
    }

    run {
        val phone = Device("phone", 3000)
        val tablet = Device("tablet", 3001)
        tablet.writer.set("days:2026-12-13", "q1", "كلام كتبته على التابلت")
        val editOps = tablet.ops()
        phone.writer.del("days:2026-12-13")
        val delOps = phone.ops()
        val e = engine(editOps, delOps)
        check("R3 delete beats a concurrent edit", e.view("days:2026-12-13") == null)
        val trash = e.trashEntries()
        check("R3 the edit is kept in trash, not destroyed",
            trash.size == 1 && trash[0].values["q1"] == "كلام كتبته على التابلت", trash.toString())
        val e2 = engine(delOps, editOps)
        check("R3 same answer when the delete arrives first", e2.digest() == e.digest() && e2.trashEntries() == trash)
    }

    run {
        val phone = Device("phone", 3000)
        val tablet = Device("tablet", 3001)
        phone.writer.del("days:2026-12-13")
        val delOps = phone.ops()
        tablet.absorb(delOps)
        tablet.writer.set("days:2026-12-13", "q1", "رجّعته بنفسي")
        val e = engine(delOps, tablet.ops())
        check("R4 a write after seeing the delete re-creates the record",
            e.view("days:2026-12-13")?.fields?.get("q1") == "رجّعته بنفسي")
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 5000)
        phone.writer.del("bookmarks:x")
        val delOps = phone.ops()
        tablet.writer.set("bookmarks:x", "value", "التابلت لسه ما شافش الحذف")
        val e = engine(delOps, tablet.ops())
        check("R3a a fast clock does not resurrect a deleted record", e.view("bookmarks:x") == null)
        check("R3a the value is in trash", e.trashEntries().any { it.record == "bookmarks:x" })
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.add("prefs:bookmarks", "value", "2:255")
        tablet.writer.add("prefs:bookmarks", "value", "18:10")
        val v = engine(phone.ops(), tablet.ops()).view("prefs:bookmarks")
        check("R5 two devices' bookmarks are both kept", v?.sets?.get("value") == listOf("18:10", "2:255"), v.toString())
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.add("prefs:bookmarks", "value", "2:255")
        val addOps = phone.ops()
        tablet.absorb(addOps)
        tablet.writer.remove("prefs:bookmarks", "value", "2:255")
        tablet.writer.add("prefs:bookmarks", "value", "36:1")
        val v = engine(addOps, tablet.ops()).view("prefs:bookmarks")
        check("R5 a later remove wins over an earlier add", v?.sets?.get("value")?.contains("2:255") == false)
        check("R5 the other item survives", v?.sets?.get("value")?.contains("36:1") == true)
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.delta("sabha:2026-12-13", "count", 33)
        tablet.writer.delta("sabha:2026-12-13", "count", 12)
        val v = engine(phone.ops(), tablet.ops()).view("sabha:2026-12-13")
        check("R6 counters from two devices add up (33 + 12 = 45)", v?.counters?.get("count") == 45L, v.toString())
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1000)
        phone.writer.delta("sabha:2026-12-13", "count", 33)
        val old = phone.ops()
        phone.nowMs = 2000
        phone.writer.reset("sabha:2026-12-13", "count", 0)
        val reset = phone.ops()
        tablet.nowMs = 3000
        tablet.writer.delta("sabha:2026-12-13", "count", 12)
        val after = tablet.ops()
        val v = engine(old, reset, after).view("sabha:2026-12-13")
        check("R6 a reset drops earlier counts and keeps later ones", v?.counters?.get("count") == 12L, v.toString())
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 2000)
        phone.writer.delta("sabha:2026-12-13", "count", 5)
        phone.writer.del("sabha:2026-12-13")
        val ops = phone.ops()
        check("R3 a deleted counter record disappears", engine(ops).view("sabha:2026-12-13") == null)
        tablet.absorb(ops)
        tablet.writer.delta("sabha:2026-12-13", "count", 2)
        val v = engine(ops, tablet.ops()).view("sabha:2026-12-13")
        check("R4 counting after a delete starts a fresh record", v?.counters?.get("count") == 2L, v.toString())
    }

    run {
        val phone = Device("phone", 1000)
        val tablet = Device("tablet", 1500)
        phone.writer.set("days:2026-12-13", "q1", "أ")
        tablet.writer.set("days:2026-12-13", "q1", "ب")
        tablet.writer.add("prefs:bookmarks", "value", "1:1")
        phone.writer.delta("sabha:2026-12-13", "count", 7)
        val ops = phone.ops() + tablet.ops()
        val once = engine(ops)
        val twice = MergeEngine()
        twice.applyAll(ops)
        twice.applyAll(ops)
        check("applying the same ops twice changes nothing", once.digest() == twice.digest())
        check("and the counter is not double counted", twice.view("sabha:2026-12-13")?.counters?.get("count") == 7L)
        check("and the conflict is logged once", twice.conflicts().size == once.conflicts().size)
    }
}

internal fun orderIndependence() {
    section("Order independence")

    val phone = Device("phone", 1000)
    val tablet = Device("tablet", 1200)
    phone.writer.set("days:2026-12-13", "q1", "موبايل")
    tablet.writer.set("days:2026-12-13", "q1", "تابلت")
    tablet.writer.set("days:2026-12-13", "q3", "حقل تاني")
    phone.writer.add("prefs:bookmarks", "value", "2:255")
    tablet.writer.remove("prefs:bookmarks", "value", "2:255")
    phone.writer.delta("sabha:2026-12-13", "count", 10)
    phone.writer.del("hour_tasks:2026-12-13:9")
    val all = phone.ops() + tablet.ops()

    val base = engine(all)
    val orders = listOf(all.reversed(), all.sortedBy { it.hlc.encode() }, all.sortedByDescending { it.hlc.encode() })
    var same = true
    for (order in orders) {
        val e = engine(order)
        if (e.digest() != base.digest() || e.conflicts() != base.conflicts() || e.trashEntries() != base.trashEntries()) same = false
    }
    check("five arrival orders give one state", same)

    val rnd = Random(20261213)
    val devices = listOf(Device("phone", 1000), Device("tablet", 1400), Device("laptop", 900))
    val records = listOf("days:2026-12-13", "days:2026-12-14", "todo:a", "prefs:bookmarks", "sabha:2026-12-13")
    val fields = listOf("q1", "q2", "value", "count")
    repeat(60) {
        val d = devices[rnd.nextInt(devices.size)]
        d.nowMs += rnd.nextInt(1, 50)
        val rec = records[rnd.nextInt(records.size)]
        val f = fields[rnd.nextInt(fields.size)]
        when (rnd.nextInt(6)) {
            0 -> d.writer.set(rec, f, "v" + rnd.nextInt(100))
            1 -> d.writer.del(rec)
            2 -> d.writer.add(rec, f, "m" + rnd.nextInt(5))
            3 -> d.writer.remove(rec, f, "m" + rnd.nextInt(5))
            4 -> d.writer.delta(rec, f, rnd.nextInt(1, 9).toLong())
            else -> d.writer.reset(rec, f, rnd.nextInt(0, 20).toLong())
        }
    }
    val random = devices.flatMap { it.ops() }
    val first = engine(random)
    var stable = true
    val r2 = Random(7)
    repeat(8) {
        val shuffled = random.shuffled(r2)
        val e = engine(shuffled)
        if (e.digest() != first.digest() || e.conflicts() != first.conflicts()) stable = false
    }
    check("60 random ops, 8 shuffles, one state", stable, "ops=" + random.size)
}

internal fun snapshotTests() {
    section("Snapshot file")
    val phone = Device("phone", 1000)
    phone.writer.set("days:2026-12-13", "q1", "نص فيه \"اقتباس\" وسطر\nجديد")
    phone.writer.delta("sabha:2026-12-13", "count", 3)
    val ops = phone.ops()
    val env = Envelope(EnvelopeCodec.VERSION, "phone", Hlc(1000, 0, "phone"), ops)
    val text = EnvelopeCodec.encode(env)
    val back = EnvelopeCodec.decode(text)
    check("round trip keeps every op", back.ops == ops, back.ops.toString())
    check("round trip keeps the watermark", back.watermark == env.watermark)
    check("file name is per device", EnvelopeCodec.fileName("phone") == "daftari-sync-phone.json")
    var rejected = false
    try { EnvelopeCodec.decode("{\"v\":99,\"device\":\"x\",\"ops\":[]}") } catch (e: IllegalArgumentException) { rejected = true }
    check("a newer envelope version is refused, not half-read", rejected)
    var badRejected = false
    try { EnvelopeCodec.decode("not json at all") } catch (e: Exception) { badRejected = true }
    check("a corrupt file is refused", badRejected)
    check("json escapes survive", Json.parse(Json.write(mapOf("k" to "a\"b\nc"))) == mapOf("k" to "a\"b\nc"))
}

fun main() {
    hlcTests()
    mergeScenarios()
    orderIndependence()
    snapshotTests()
    finish()
}
