package com.daftari.app.blk2.family

import android.content.Context

/** مخزن وحدات FAMILY: مفاتيح بادئتها `blk2f_` في نفس ملف إعدادات التطبيق. */
class FStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)
    fun s(key: String, def: String = ""): String = sp.getString("blk2f_$key", def) ?: def
    fun set(key: String, v: String) = sp.edit().putString("blk2f_$key", v).apply()
    fun i(key: String, def: Int = 0): Int = sp.getInt("blk2f_$key", def)
    fun setI(key: String, v: Int) = sp.edit().putInt("blk2f_$key", v).apply()
    fun b(key: String, def: Boolean = false): Boolean = sp.getBoolean("blk2f_$key", def)
    fun setB(key: String, v: Boolean) = sp.edit().putBoolean("blk2f_$key", v).apply()

    fun list(key: String): MutableList<String> {
        val raw = s("list_$key", "")
        val out = ArrayList<String>()
        if (raw.isBlank()) return out
        try {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) out.add(arr.optString(i))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return out
    }

    fun saveList(key: String, items: List<String>) {
        val arr = org.json.JSONArray()
        for (i in items) arr.put(i)
        set("list_$key", arr.toString())
    }

    fun addToList(key: String, item: String) {
        val items = list(key)
        items.add(0, item)
        saveList(key, items)
    }
}
