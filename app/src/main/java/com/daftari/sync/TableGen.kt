package com.daftari.sync

/**
 * Prints the sync table that goes into docs/02-what-syncs.md.
 * The document is generated from SyncPolicy, so the two cannot disagree:
 *   ./run-table.sh
 */
fun main() {
    print(SyncPolicy.toDocument())
}
