package com.daftari.app.tools

import android.content.Context
import org.json.JSONObject

/**
 * استرجاع بلوك `tools` من ملف نسخة احتياطية.
 *
 * ⚠ بيملأ **الفاضي** بس. النسخة القديمة معدّية على كل المفاتيح بلا أي طابع زمني، فأي قيمة
 * موجودة كانت هتمسح شغل أحدث على الجهاز — وده بيخالف قاعدة الاستيراد المكتوبة في
 * `BackupImport` («بيضيف ويحدّث وما بيمسحش») وقاعدة `PrefsDump` («ما بيغلبش قيمة موجودة
 * إلا لو ملف النسخة أحدث»). على جهاز جديد كل حاجة فاضية فالاسترجاع كامل.
 *
 * `restore(port, root)` هي المنطق؛ `restore(ctx, root)` محوّل لـ`SharedPreferences` + `ToolBase`.
 * الفصل ده عشان المنطق يتنفّذ في تيست بلا `Context` (شوف `tools/verify/run.sh`).
 */
object ToolsBackup {
    private val SP_KEYS = listOf("qada_state", "family_state", "cards_state", "quiz_best")

    /** الواجهة الصغيرة اللي بين المنطق والتخزين. */
    interface ToolsPort {
        fun storeKeys(): List<String>
        fun raw(key: String): String
        fun setRaw(key: String, raw: String)
        fun prefAll(): Map<String, Any?>
        fun putInt(key: String, value: Int)
        fun putString(key: String, value: String)
        fun commit()
    }

    /** المحوّل الحقيقي. */
    class AndroidTools(private val ctx: Context) : ToolsPort {
        private val e = T.sp(ctx).edit()
        override fun storeKeys(): List<String> = T.STORE_KEYS
        override fun raw(key: String): String = T.Store(ctx, key).raw()
        override fun setRaw(key: String, raw: String) { T.Store(ctx, key).setRaw(raw) }
        override fun prefAll(): Map<String, Any?> = T.sp(ctx).all
        override fun putInt(key: String, value: Int) { e.putInt(key, value) }
        override fun putString(key: String, value: String) { e.putString(key, value) }
        override fun commit() { e.apply() }
    }

    /** بيرجّع عدد المفاتيح اللي اتملت (٠ لو مفيش بلوك أو كل حاجة موجودة). */
    fun restore(ctx: Context, root: JSONObject): Int = restore(AndroidTools(ctx), root)

    fun restore(port: ToolsPort, root: JSONObject): Int {
        val o = root.optJSONObject("tools") ?: return 0
        var filled = 0
        port.storeKeys().forEach { k ->
            val raw = o.optString(k, "")
            if (raw.isNotBlank() && port.raw(k) == "[]") { port.setRaw(k, raw); filled++ }
        }
        val all = port.prefAll()
        SP_KEYS.forEach { k ->
            if (!o.has(k) || all.containsKey(k)) return@forEach
            if (k == "quiz_best") port.putInt(k, o.getString(k).toIntOrNull() ?: 0) else port.putString(k, o.getString(k))
            filled++
        }
        port.commit()
        return filled
    }

    /** نفس الحاجة من نص ملف النسخة مباشرة. */
    fun restoreFromText(ctx: Context, text: String): Int = try {
        restore(ctx, JSONObject(text))
    } catch (e: Throwable) { 0 }
}
