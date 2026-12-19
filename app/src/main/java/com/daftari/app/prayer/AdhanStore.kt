package com.daftari.app.prayer

import android.content.Context
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** أصوات أذان: ما يرفعه المستخدم بنفسه، وتسجيلان مضمّنان بترخيص مفتوح موثّق (معرّفهما يبدأ بـ b_). */
data class Sheikh(val id: String, val name: String, val path: String, val builtin: Boolean = false, val credit: String = "")

object AdhanStore {
    /** التسجيلات المضمّنة: تُنسخ من الأصول إلى تخزين التطبيق مرة واحدة ليشغّلها المشغّل كملفات عادية */
    fun builtins(ctx: Context): List<Sheikh> = try {
        val js = JSONObject(ctx.assets.open("adhan/sources.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val a = js.getJSONArray("items"); val dir = File(ctx.filesDir, "adhan_builtin"); dir.mkdirs()
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i); val out = File(dir, o.getString("id") + "." + o.getString("ext"))
            if (!out.exists() || out.length() == 0L) ctx.assets.open(o.getString("file")).use { inp -> out.outputStream().use { inp.copyTo(it) } }
            Sheikh("b_" + o.getString("id"), o.getString("name"), out.absolutePath, true,
                o.getString("author") + " | " + o.getString("license") + " | " + o.getString("source"))
        }
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); emptyList() }
    fun userSheikhs(ctx: Context): List<Sheikh> = try {
        val a = JSONArray(Prefs(ctx).sheikhsJson)
        (0 until a.length()).map { val o = a.getJSONObject(it); Sheikh(o.getString("id"), o.getString("name"), o.getString("path")) }
    } catch (e: Exception) { emptyList() }
    fun sheikhs(ctx: Context): List<Sheikh> = builtins(ctx) + userSheikhs(ctx)
    private fun save(ctx: Context, l: List<Sheikh>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().apply { put("id", it.id); put("name", it.name); put("path", it.path) }) }
        Prefs(ctx).sheikhsJson = a.toString()
    }
    fun add(ctx: Context, name: String, path: String): Sheikh {
        val s = Sheikh("s" + System.currentTimeMillis(), name, path); save(ctx, userSheikhs(ctx) + s); return s
    }
    fun remove(ctx: Context, id: String) {
        if (id.startsWith("b_")) return
        val l = userSheikhs(ctx); l.firstOrNull { it.id == id }?.let { try { File(it.path).delete() } catch (e: Throwable) {} }
        save(ctx, l.filter { it.id != id })
        val p = Prefs(ctx); for (pr in PrayerEngine.FIVE) if (p.adhanChoice(pr) == id) p.setAdhanChoice(pr, "default")
    }
    /** ملف الأذان المخصص لهذه الصلاة، أو null لاستعمال أذان التطبيق/الإعداد القديم */
    fun fileFor(ctx: Context, prayer: String): String? {
        val c = Prefs(ctx).adhanChoice(prayer)
        // «بلا صوت» قرار صريح للمستخدم — مفيش حزمة بتتجاوزه.
        if (c == "silent") return null
        if (c != "default") {
            val f = sheikhs(ctx).firstOrNull { it.id == c }
            if (f != null && File(f.path).exists()) return f.path
            // اختيار لكل صلاة مش موجود على الجهاز: بنكمّل لسلسلة الرجوع بدل ما نسكت.
            com.daftari.app.CrashGuard.log(IllegalStateException("adhan choice missing: " + c + " for " + prayer))
        }
        // ١٩ ديسمبر ٢٠٢٦: حزمة «أذان» المختارة للنوع، لو منزّلة. اختيار الصلاة بيغلبها.
        // ١٩ ديسمبر ٢٠٢٦: من غير حزمة مختارة كان الأذان بيسكت خالص على جهاز جديد —
        // الرجوع لأول صوت متاح (مضمّن أو ملف المستخدم) بدل السكوت.
        return SoundPacks.fileFor(ctx, "adhan")?.absolutePath
            ?: sheikhs(ctx).firstOrNull()?.path?.takeIf { File(it).exists() }
    }
}
