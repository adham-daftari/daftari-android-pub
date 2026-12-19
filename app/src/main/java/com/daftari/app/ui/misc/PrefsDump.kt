package com.daftari.app.ui.misc

import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.sync.SyncPolicy
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * تصدير واستيراد **كل** ملفات التفضيلات الموجودة على الجهاز — بالاكتشاف، مش بقايمة.
 *
 * قاعدتان:
 * ١) **مفتاح مصنّف `NEVER` في `SyncPolicy` ما بيتصدّرش.** الموقع وخطوط الطول ومسارات الملفات
 *    والتوكنات. النسخة دي ممكن تتشحن على واتساب، والوثيقة بتقول إن الموقع ما بيطلعش من الجهاز —
 *    فلازم يبقى كلامها صح.
 * ٢) **الأحدث يكسب، ملف بملف.** كل ملف تفضيلات في النسخة بيحمل وقت آخر تعديل ليه. لو وقت
 *    النسخة أحدث من ملف الجهاز، النسخة بتغلب (بتكتب فوق الموجود). ولو أقدم أو مش معروف،
 *    بتملأ الغايب بس وما بتمسحش قيمة موجودة. القرار **ملف بملف** مش مفتاح بمفتاح، عشان
 *    الملف اللي بيتكتب كله مرة واحدة يبقى كتلة واحدة متماسكة.
 *    على جهاز جديد كل حاجة غايبة فالاسترجاع كامل.
 */
object PrefsDump {

    const val BLOCK = "prefs_all"
    /** أوقات آخر تعديل لكل ملف تفضيلات — بتخلّي «الأحدث يكسب» ممكنة. مش جزء من المفاتيح. */
    const val META = "__meta"
    private const val EXCLUDED_FILE = "daftari_sync_auth"

    /** نتيجة التصدير: البلوك + عدد المفاتيح اللي اتمنعت. */
    data class Dump(val block: JSONObject, val keys: Int, val withheld: Int)

    /** نتيجة الاستيراد: اللي اتكتب واللي سابوه لأنه موجود. */
    data class Restore(val written: Int, val kept: Int)

    /**
     * الواجهة الصغيرة اللي بين المنطق والتخزين.
     * الهدف: `dump`/`restore` يبقوا قابلين للتنفيذ في تيست بلا `Context` — مش إعادة كتابة للمنطق.
     */
    interface PrefsPort {
        fun names(): List<String>
        fun all(name: String): Map<String, Any?>
        fun stamp(name: String): Long
        fun write(name: String, cells: Map<String, Any?>)
    }

    /** المحوّل الحقيقي: `SharedPreferences` + ملفات `shared_prefs`. */
    class AndroidPrefs(private val ctx: Context) : PrefsPort {
        override fun names(): List<String> = PrefsDump.names(ctx)
        override fun all(name: String): Map<String, Any?> =
            try { ctx.getSharedPreferences(name, Context.MODE_PRIVATE).all } catch (e: Throwable) { emptyMap() }
        override fun stamp(name: String): Long = try {
            File(ctx.applicationInfo.dataDir, "shared_prefs/" + name + ".xml").lastModified()
        } catch (e: Throwable) { 0L }
        override fun write(name: String, cells: Map<String, Any?>) {
            val sp = try { ctx.getSharedPreferences(name, Context.MODE_PRIVATE) } catch (e: Throwable) { return }
            val e = sp.edit()
            for ((k, v) in cells) when (v) {
                null -> e.remove(k)
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
                else -> e.putString(k, v.toString())
            }
            e.commit()
        }
    }

    fun names(ctx: Context): List<String> {
        val out = ArrayList<String>()
        try {
            val dir = File(ctx.applicationInfo.dataDir, "shared_prefs")
            dir.listFiles()?.forEach { f ->
                val n = f.name
                if (n.endsWith(".xml") && n.removeSuffix(".xml") != EXCLUDED_FILE) out.add(n.removeSuffix(".xml"))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out.sorted()
    }

    /** كل ملف في بلوك، وكل قيمة متخزنة بنوعها. مفاتيح `NEVER` بتتمنع. */
    fun dump(ctx: Context): Dump = dump(AndroidPrefs(ctx))

    /** نفس `dump` بس على واجهة `PrefsPort` — عشان يتنفّذ في تيست بلا `Context`. */
    fun dump(port: PrefsPort): Dump {
        val root = JSONObject()
        val meta = JSONObject()
        var keys = 0
        var withheld = 0
        for (name in port.names()) {
            val file = JSONObject()
            for ((k, v) in port.all(name)) {
                if (!mayBackUp(name, k)) { withheld++; continue }
                val cell = JSONObject()
                when (v) {
                    is Boolean -> { cell.put("t", "b"); cell.put("v", v) }
                    is Int -> { cell.put("t", "i"); cell.put("v", v) }
                    is Long -> { cell.put("t", "l"); cell.put("v", v) }
                    is Float -> { cell.put("t", "f"); cell.put("v", v.toDouble()) }
                    is String -> { cell.put("t", "s"); cell.put("v", v) }
                    is Set<*> -> {
                        cell.put("t", "ss")
                        val a = JSONArray()
                        for (x in v) if (x is String) a.put(x)
                        cell.put("v", a)
                    }
                    else -> { cell.put("t", "s"); cell.put("v", v.toString()) }
                }
                file.put(k, cell)
                keys++
            }
            root.put(name, file)
            meta.put(name, port.stamp(name))
        }
        root.put(META, meta)
        return Dump(root, keys, withheld)
    }

    /**
     * قرار «الأحدث يكسب» لملف واحد: النسخة بتغلب بس لو وقتها **معروف** وأحدث من وقت الملف
     * على الجهاز. وقت مجهول (٠) أو ملف مش موجود = مفيش حكم، فبتملأ الغايب بس.
     */
    fun newerWins(backupStamp: Long, localStamp: Long): Boolean =
        backupStamp > 0L && localStamp > 0L && backupStamp > localStamp

    /**
     * المفتاح مسموح يطلع من الجهاز؟ **لازم يكون مصنّف صراحة وغير `NEVER`.**
     * قبل كده كان `mayLeaveDevice` بس — يعني أي مفتاح مش في جدول `SyncPolicy` كان بيطلع
     * في الملف، لأن غير المصنّف بيقع على `LOCAL_ONLY`. ده كان بيخلّي الفشل تسريب مفتاح
     * جديد حد نسي يصنّفه. بقى الفشل حجب.
     */
    fun mayBackUp(file: String, key: String): Boolean = try {
        SyncPolicy.mayLeaveDevice(file, key) && SyncPolicy.isClassified(file, key)
    } catch (e: Throwable) { false }

    /**
     * بيملأ المفاتيح الغايبة بس. **ما بيمسحش وما بيغلبش قيمة موجودة.**
     */
    fun restore(ctx: Context, root: JSONObject?): Restore = restore(AndroidPrefs(ctx), root)

    /** نفس `restore` بس على واجهة `PrefsPort` — عشان يتنفّذ في تيست بلا `Context`. */
    fun restore(port: PrefsPort, root: JSONObject?): Restore {
        if (root == null) return Restore(0, 0)
        var written = 0
        var kept = 0
        val meta = root.optJSONObject(META)
        val names = root.keys()
        while (names.hasNext()) {
            val name = names.next()
            if (name == EXCLUDED_FILE || name == META) continue
            val file = root.optJSONObject(name) ?: continue
            val current = port.all(name)
            // الأحدث يكسب: ملف النسخة أحدث من ملف الجهاز؟ ساعتها بيكتب فوق الموجود.
            val backupStamp = meta?.optLong(name, 0L) ?: 0L
            val localStamp = port.stamp(name)
            val overwrite = newerWins(backupStamp, localStamp)
            val cells = LinkedHashMap<String, Any?>()
            val keys = file.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!mayBackUp(name, k)) continue
                if (!overwrite && current.containsKey(k)) { kept++; continue }
                val cell = file.optJSONObject(k) ?: continue
                cells[k] = when (cell.optString("t", "s")) {
                    "b" -> cell.optBoolean("v")
                    "i" -> cell.optInt("v")
                    "l" -> cell.optLong("v")
                    "f" -> cell.optDouble("v", 0.0).toFloat()
                    "ss" -> {
                        val a = cell.optJSONArray("v") ?: JSONArray()
                        val s = HashSet<String>()
                        for (i in 0 until a.length()) s.add(a.optString(i))
                        s
                    }
                    else -> cell.optString("v")
                }
                written++
            }
            if (cells.isNotEmpty()) port.write(name, cells)
        }
        return Restore(written, kept)
    }

    /** بلوك التفضيلات من نص نسخة احتياطية، أو null لو الملف مش JSON أو البلوك مش موجود. */
    fun blockOf(text: String): JSONObject? = try { JSONObject(text).optJSONObject(BLOCK) } catch (e: Throwable) { null }
}
