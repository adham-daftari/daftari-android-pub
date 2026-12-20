// Test double: `ToolsBackup.AndroidTools` بينادي T — والمسار المتست هو restore(port,...) اللي ما بيلمسوش.
package com.daftari.app.tools

import android.content.Context
import android.content.SharedPreferences

object T {
    val STORE_KEYS = listOf("ledger", "journal_dua", "journal_note", "journal_goal", "family", "qada", "fastlog", "cards", "s69_goals")
    fun sp(ctx: Context): SharedPreferences = throw UnsupportedOperationException("TStub")
    class Store(private val ctx: Context, private val k: String) {
        fun raw(): String = "[]"
        fun setRaw(s: String) {}
    }
}
