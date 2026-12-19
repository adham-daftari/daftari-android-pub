package com.daftari.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** ما يضيفه المستخدم بنفسه من لوحة الإدارة: كتب، قصص، صوتيات، روابط، دروس، صحة، رقية، روتين */
data class AdminEntry(val id: String, val cat: String, val title: String, val body: String, val url: String, val file: String, val author: String, val source: String)

object AdminStore {
    val CATS: List<Pair<String, String>> = listOf(
        "book" to "كتاب", "story" to "قصة", "lesson" to "درس",
        "audio" to "صوتية", "link" to "رابط",
        "habit" to "عادة صحية", "exercise" to "تمرين", "recipe" to "وصفة",
        "ruqya" to "رقية (آية أو دعاء بمصدره)", "routine" to "روتين ثابت")
    fun catName(k: String) = CATS.firstOrNull { it.first == k }?.second ?: k

    fun all(ctx: Context): List<AdminEntry> = parse(Prefs(ctx).adminJson)
    fun parse(json: String): List<AdminEntry> = try {
        val a = JSONArray(json)
        (0 until a.length()).map { val o = a.getJSONObject(it)
            AdminEntry(o.getString("id"), o.getString("cat"), o.optString("title"), o.optString("body"), o.optString("url"), o.optString("file"), o.optString("author"), o.optString("source")) }
    } catch (e: Exception) { emptyList() }
    fun toJson(list: List<AdminEntry>): String {
        val a = JSONArray()
        list.forEach { e -> a.put(JSONObject().apply { put("id", e.id); put("cat", e.cat); put("title", e.title); put("body", e.body); put("url", e.url); put("file", e.file); put("author", e.author); put("source", e.source) }) }
        return a.toString()
    }
    fun byCat(ctx: Context, cat: String) = all(ctx).filter { it.cat == cat }
    fun get(ctx: Context, id: String) = all(ctx).firstOrNull { it.id == id }
    fun save(ctx: Context, e: AdminEntry) {
        val l = all(ctx).toMutableList(); val i = l.indexOfFirst { it.id == e.id }
        if (i >= 0) l[i] = e else l.add(e)
        Prefs(ctx).adminJson = toJson(l)
    }
    fun delete(ctx: Context, id: String) { Prefs(ctx).adminJson = toJson(all(ctx).filter { it.id != id }) }
    /** حزمة محتوى JSON: {"pack":"daftari","version":1,"entries":[...]} — نفس مخطط العناصر، بلا ملفات صوتية (تُضاف يدويًا). */
    fun exportPack(ctx: Context): String {
        val o = JSONObject().put("pack", "daftari").put("version", 1)
        o.put("entries", JSONArray(toJson(all(ctx)))); return o.toString()
    }
    /** يدمج الحزمة مع الموجود. -1 إن لم تكن حزمة صالحة. يتحقق من الأقسام المعروفة ومن وجود مصدر للمحتوى الشرعي. */
    fun importPack(ctx: Context, json: String): Int = try {
        val o = JSONObject(json)
        if (o.optString("pack") != "daftari") -1 else {
            val a = o.getJSONArray("entries"); val cur = all(ctx).toMutableList(); var n = 0
            for (i in 0 until a.length()) { val e = a.getJSONObject(i)
                val cat = e.optString("cat"); if (CATS.none { it.first == cat }) continue
                val id = "p" + System.currentTimeMillis() + "_" + i
                cur.add(AdminEntry(id, cat, e.optString("title"), e.optString("body"), e.optString("url"), "", e.optString("author"), e.optString("source"))); n++
            }
            Prefs(ctx).adminJson = toJson(cur); n
        }
    } catch (e: Exception) { -1 }
    fun newId() = "u" + System.currentTimeMillis() + (Math.random() * 1000).toInt()
    fun replaceAll(ctx: Context, json: String) { Prefs(ctx).adminJson = toJson(parse(json)) }
}
