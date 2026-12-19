package com.daftari.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Todo(
    val id: String, var title: String, var dueDate: String, var dueMin: Int,
    var priority: Int, var done: Boolean, val createdAt: String
)

object TodoStore {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("daftari_todos", Context.MODE_PRIVATE)

    fun all(ctx: Context): MutableList<Todo> {
        val arr = JSONArray(sp(ctx).getString("todos", "[]"))
        val out = mutableListOf<Todo>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Todo(o.getString("id"), o.getString("title"), o.getString("dueDate"),
                o.optInt("dueMin", -1), o.optInt("priority", 1), o.optBoolean("done", false), o.optString("createdAt", "")))
        }
        return out
    }
    fun save(ctx: Context, todos: List<Todo>) {
        val arr = JSONArray()
        todos.forEach { t -> arr.put(JSONObject().apply {
            put("id", t.id); put("title", t.title); put("dueDate", t.dueDate); put("dueMin", t.dueMin)
            put("priority", t.priority); put("done", t.done); put("createdAt", t.createdAt)
        }) }
        sp(ctx).edit().putString("todos", arr.toString()).apply()
    }
    fun add(ctx: Context, t: Todo) { val l = all(ctx); l.add(t); save(ctx, l) }

    /** وقت الاستحقاق بالميلي ثانية (dueDate بصيغة yyyy-MM-dd و dueMin دقائق من منتصف الليل) */
    fun dueMillis(t: Todo): Long? = try {
        val d = java.time.LocalDate.parse(t.dueDate)
        d.atStartOfDay(java.time.ZoneId.systemDefault()).plusMinutes(t.dueMin.toLong()).toInstant().toEpochMilli()
    } catch (e: Exception) { null }

    /** فلترة العرض: day/week/month/all. المهام بلا تاريخ تظهر دائمًا. */
    fun filter(list: List<Todo>, mode: String, today: java.time.LocalDate): List<Todo> {
        val end = when (mode) { "day" -> today; "week" -> today.plusDays(6); "month" -> today.plusDays(29); else -> null }
        return list.filter { t ->
            if (end == null || t.dueDate.isEmpty()) true
            else try { !java.time.LocalDate.parse(t.dueDate).isAfter(end) } catch (e: Exception) { true }
        }.sortedWith(compareBy<Todo>({ it.done }, { it.dueDate.ifEmpty { "9999" } }, { if (it.dueMin < 0) 9999 else it.dueMin }, { -it.priority }))
    }
}
