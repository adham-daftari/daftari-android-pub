package com.daftari.sync

import kotlin.system.exitProcess

/**
 * Shared harness for the sync verification groups: no Android, no Gradle, no device, no network.
 * Every group is its own file with its own main() and ends with finish(), so one group failing
 * never stops the others and each prints its own RESULT line.
 */

internal var passed = 0
internal val failures = ArrayList<String>()

internal fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) { passed++; println("  PASS  $name") }
    else { failures.add(name + if (detail.isEmpty()) "" else "  [$detail]"); println("  FAIL  $name  $detail") }
}

internal fun section(title: String) = println("\n== $title")

/** A device with its own controllable wall clock and its own op log. */
internal class Device(val name: String, var nowMs: Long) {
    val clock = HlcClock(name) { nowMs }
    val writer = SyncWriter(clock)
    fun ops(): List<Op> = writer.drain()
    fun absorb(ops: List<Op>) { for (o in ops) clock.observe(o.hlc) }
}

internal fun engine(vararg opSets: List<Op>): MergeEngine {
    val e = MergeEngine()
    for (set in opSets) e.applyAll(set)
    return e
}

internal fun MergeEngine.view(id: String): RecordView? = materialize()[id]

internal fun finish() {
    println("\n" + "=".repeat(60))
    println("RESULT pass=$passed fail=${failures.size}")
    if (failures.isNotEmpty()) {
        for (f in failures) println("  FAILED: $f")
        exitProcess(1)
    }
}
