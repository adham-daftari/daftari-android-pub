package com.daftari.sync

import kotlin.random.Random

// Group 2: what syncs, what stays local, what never syncs - generated from SyncPolicy, not written by hand.

internal fun policyTests() {
    section("What syncs")
    // NOTE: the tree removed SyncPolicy.APP_PREFS_KEYS on 15 Dec, so "every key in the app is
    // classified" can no longer be asked from outside the app. What stays checkable here: no key is
    // classified twice, every key the policy names has a level, and an unknown key stays on the device.
    val allKeys = SyncPolicy.dataTypes.flatMap { it.keys }
    check("no key is classified twice", allKeys.size == allKeys.toSet().size,
        allKeys.groupBy { it }.filter { it.value.size > 1 }.keys.toString())

    check("every syncing type says how conflicts are resolved",
        SyncPolicy.dataTypes.filter { it.level == SyncLevel.SYNC }.all { it.conflict.isNotEmpty() })

    check("an unknown key stays on the device", SyncPolicy.classifyKey("some_new_screen_flag") == SyncLevel.LOCAL_ONLY)
    check("dynamic per-prayer keys are classified", SyncPolicy.classifyKey("off_Fajr") == SyncLevel.LOCAL_ONLY)
    check("a user's custom sound path never leaves", SyncPolicy.classifyKey("snd_adhan_custom") == SyncLevel.NEVER)
    check("coordinates never leave", SyncPolicy.classifyKey("lat") == SyncLevel.NEVER && SyncPolicy.classifyKey("lon") == SyncLevel.NEVER)
    check("the chosen PDF path never leaves", SyncPolicy.classifyKey("pdfUri") == SyncLevel.NEVER)
    check("bookmarks do sync", SyncPolicy.classifyKey("bookmarks") == SyncLevel.SYNC)
    check("the diary syncs", SyncPolicy.levelForRecord("days:2026-12-13") == SyncLevel.SYNC)
    check("an unknown record type does not sync", SyncPolicy.levelForRecord("mystery:1") == SyncLevel.LOCAL_ONLY)

    val d = Device("phone", 1000)
    val wroteLat = d.writer.setPref("lat", "30.04")
    val wroteBookmark = d.writer.setPref("bookmarks", "2:255")
    check("the writer refuses to upload a coordinate", !wroteLat && wroteBookmark)
    check("the refused write left nothing behind", d.writer.pending().size == 1)

    val full = Device("phone", 2000)
    for (k in SyncPolicy.dataTypes.filter { it.level == SyncLevel.SYNC }.flatMap { it.keys }) full.writer.setPref(k, "v")
    for (k in SyncPolicy.DYNAMIC_KEY_SAMPLES) full.writer.setPref(k, "v")
    val payload = EnvelopeCodec.encode(Envelope(1, "phone", full.clock.seen(), full.writer.pending()))
    val leaked = SyncPolicy.dataTypes.filter { it.level == SyncLevel.NEVER }.flatMap { it.keys }.filter { payload.contains("\"" + it + "\"") }
    check("a full payload contains no never-sync key", leaked.isEmpty(), leaked.toString())
    check("but it does contain the reading position", payload.contains("lastReadSura"))

    // The app owns digit shaping (U.digits(s, prefs.arabicDigits)); a hand-written Arabic-Indic digit in a
    // policy string ignores the user's setting. This guard was missing when the defect was found on 14 Dec.
    val docText = SyncPolicy.toDocument()
    val badLines = docText.lines().filter { line -> line.any { it in '\u0660'..'\u0669' } }
    check("no hand-written Arabic-Indic digit in the published table (the app formatter owns digits)",
        badLines.isEmpty(), badLines.joinToString(" || ").take(400))

    val md = SyncPolicy.toMarkdown()
    val missing = SyncPolicy.dataTypes.filter { !md.contains(it.label) }
    check("the generated table covers every data type", missing.isEmpty(), missing.map { it.id }.toString())
    val counts = SyncPolicy.dataTypes.groupBy { it.level }.mapValues { it.value.size }
    check("all three levels are represented", counts.keys.size == 3, counts.toString())

    // The published table must match the code. Look for the doc first (module layout or tree),
    // then fall back to the golden copy that travels with this harness.
    val root = System.getProperty("verify.root") ?: "."
    val golden = System.getProperty("verify.golden") ?: "tools/verify/expected-sync-table.md"
    val doc = java.io.File(root, "docs/02-what-syncs.md").takeIf { it.exists() }
    val reference = doc ?: java.io.File(golden).takeIf { it.exists() }
    if (reference == null) {
        println("  SKIP  the table-vs-code comparison (no docs/02-what-syncs.md and no golden copy)")
    } else {
        check("the published table matches the code (${reference.path}; regenerate with run-sync.sh --regen-table)",
            reference.readText(Charsets.UTF_8).trimEnd() == SyncPolicy.toDocument().trimEnd())
    }
}

fun main() {
    policyTests()
    finish()
}
