package com.daftari.app.build.sys

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** عدة وحدات SYS: تفضيلات محلية + إدخال + حساب + عرض على لوحة الحزمة ٤. */
object S {

    class Prefs(private val c: Context) {
        private fun sp() = c.getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)
        fun get(key: String, def: String): String = sp().getString(key, def) ?: def
        fun put(key: String, v: String) { sp().edit().putString(key, v).apply() }
        fun getInt(key: String, def: Int): Int = try { get(key, def.toString()).toInt() } catch (e: Throwable) { def }
        fun putInt(key: String, v: Int) = put(key, v.toString())
        fun getBool(key: String, def: Boolean): Boolean = get(key, def.toString()).toBoolean()
        fun putBool(key: String, v: Boolean) = put(key, v.toString())
        /** بيقرا من **نفس** تخزين التطبيق (`data/Prefs` → "daftari")، مش من "daftari_sys".
         *  القراءة من التخزين التاني كانت هترجّع false دايمًا — قيمة صحيحة في مكان غلط. */
        val reduceMotion: Boolean
            get() = com.daftari.app.data.Prefs(c).reduceMotion
    }

    class Store(private val c: Context, private val key: String) {
        private fun sp() = c.getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)
        fun list(): MutableList<JSONObject> {
            val out = ArrayList<JSONObject>()
            try {
                val a = JSONArray(sp().getString(key, "[]"))
                for (i in 0 until a.length()) out.add(a.getJSONObject(i))
            } catch (e: Throwable) { }
            return out
        }
        fun save(l: List<JSONObject>) {
            val a = JSONArray(); l.forEach { a.put(it) }
            sp().edit().putString(key, a.toString()).apply()
        }
        fun add(o: JSONObject): JSONObject {
            o.put("id", "s" + System.currentTimeMillis() + (Math.random() * 1000).toInt())
            val l = list(); l.add(o); save(l); return o
        }
        fun update(id: String, f: (JSONObject) -> Unit) { val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l) }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun clear() { save(emptyList()) }
    }

    fun prefs(c: Context) = Prefs(c)
    fun store(c: Context, key: String) = Store(c, key)

    fun num(s: String): Double {
        val sb = StringBuilder()
        for (ch in s) when {
            ch in '٠'..'٩' -> sb.append(ch - '٠')
            ch in '۰'..'۹' -> sb.append(ch - '۰')
            ch in '0'..'9' -> sb.append(ch)
            ch == '.' || ch == ',' -> sb.append('.')
            ch == '-' -> sb.append('-')
        }
        val t = sb.toString().trim().trim('.')
        if (t.isEmpty() || t == "-") return 0.0
        return t.toDoubleOrNull() ?: 0.0
    }

    /** لاتيني دايمًا — للاستخدام الداخلي فقط. النداء من الشاشات يبقى [pct] اللي بتاخد Context. */
    private fun pctLatin(v: Double): String = String.format(Locale.US, "%.0f%%", v)

    fun pct(c: Context, v: Double): String =
        com.daftari.app.U.digits(pctLatin(v), com.daftari.app.data.Prefs(c).arabicDigits)

    fun fmt(c: Context, pattern: String, v: Double): String =
        com.daftari.app.U.digits(String.format(Locale.US, pattern, v), com.daftari.app.data.Prefs(c).arabicDigits)
    fun today(): LocalDate = LocalDate.now()

    fun ask(c: Context, title: String, fields: List<Pair<String, String>>, numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 18), B4.dp(c, 8), B4.dp(c, 18), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val inputs = fields.mapIndexed { i, f ->
            val e = EditText(c).apply {
                hint = f.first; setText(f.second); textSize = 15f
                if (i in numeric) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            }
            box.addView(e, LinearLayout.LayoutParams(-1, -2)); e
        }
        AlertDialog.Builder(c).setTitle(title).setView(box)
            .setPositiveButton("حفظ") { _, _ -> try { onOk(inputs.map { it.text.toString().trim() }) } catch (e: Throwable) { } }
            .setNegativeButton("إلغاء", null).show()
    }

    fun confirm(c: Context, msg: String, onOk: () -> Unit) {
        AlertDialog.Builder(c).setMessage(msg).setPositiveButton("نعم") { _, _ -> try { onOk() } catch (e: Throwable) { } }
            .setNegativeButton("لا", null).show()
    }

    fun info(c: Context, title: String, msg: String) {
        AlertDialog.Builder(c).setTitle(title).setMessage(msg).setPositiveButton("تمام", null).show()
    }

    fun section(c: Context, col: LinearLayout, title: String, sub: String = "", glyph: String = ""): LinearLayout {
        val card = B4.card(c, col, p = B4.Pal.NEW)
        if (title.isNotBlank()) B4.cardHead(c, card, title, sub, glyph, B4.Pal.NEW)
        return card
    }

    /**
     * صف «مفتاح: قيمة».
     *
     * **حارس الصفر:** القيمة اللي هي صفر بالظبط بتتعرض «لا شيء» بدل «0».
     * «0 سطر محفوظ» و«0 من 0» أرقام مش مفهومة للمستخدم، وبتخلي الشاشة تبان بايظة
     * وهي شغالة. الصفر الحقيقي اللي جوه عبارة («0 من 5») ما بيتلمسش — بنستبدل القيمة
     * اللي كلها صفر بس.
     */
    fun kv(c: Context, card: LinearLayout, label: String, value: String, bold: Boolean = false, color: Int? = null) {
        B4.hr(c, card, 4, 4)
        B4.row(c, card, label, "", B4.text(c, zeroSafe(value), if (bold) 15f else 13f, color ?: B4.ink(c, B4.Pal.NEW), bold = bold), p = B4.Pal.NEW)
    }

    /** القيمة صفر خالص؟ بترجّع «لا شيء»، وإلا القيمة زي ما هي. */
    fun zeroSafe(value: String): String {
        val t = value.trim()
        return if (t == "0" || t == "0" || t == "0.0" || t == "0.0") "لا شيء" else value
    }

    fun note(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
    }

    fun empty(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 12f, B4.muted(c, B4.Pal.NEW)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 16), 0, B4.dp(c, 16))
        })
    }

    /** نسخة بأربع وسائط: «إيه اللي المفروض يبقى هنا؟» + «الخطوة الجاية».
     *  بتفوّض لـ[SysBStates.empty] اللي ليها نفس التوقيع بالحرف — مش سلوك جديد. */
    fun empty(c: Context, card: LinearLayout, what: String, next: String) =
        SysBStates.empty(c, card, what, next)

    fun seg(c: Context, items: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val row = B4.hrow(c)
        items.forEachIndexed { i, s ->
            val on = i == selected
            row.addView(B4.text(c, s, 11.5f, if (on) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.muted(c, B4.Pal.NEW), bold = on).apply {
                gravity = Gravity.CENTER
                background = if (on) B4.rounded(c, B4.blue(c, B4.Pal.NEW), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 6), B4.dp(c, 10), B4.dp(c, 6))
                isClickable = true
                setOnClickListener { onPick(i) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        return row
    }
}
