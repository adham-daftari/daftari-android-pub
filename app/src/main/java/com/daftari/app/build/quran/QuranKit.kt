package com.daftari.app.build.quran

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

/** عدة وحدات QURAN: تخزين محلي + إدخال + حساب + عرض على لوحة الحزمة ٤. */
object Q {

    class Store(private val c: Context, private val key: String) {
        private fun sp() = c.getSharedPreferences("daftari_quran", Context.MODE_PRIVATE)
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
            o.put("id", "q" + System.currentTimeMillis() + (Math.random() * 1000).toInt())
            val l = list(); l.add(o); save(l); return o
        }
        fun update(id: String, f: (JSONObject) -> Unit) {
            val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l)
        }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun clear() { save(emptyList()) }
    }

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

    fun money(v: Double): String {
        val neg = v < 0; val a = Math.abs(v)
        var whole = Math.floor(a).toLong()
        var frac = Math.round((a - whole) * 100).toInt()
        // نفس عيب MoneyKit: تقريب بيوصل ١٠٠ لازم يزوّد الجنيه، مش يطبع «.100».
        if (frac >= 100) { frac -= 100; whole += 1 }
        val s = String.format(Locale.US, "%,d", whole) + if (frac > 0) String.format(Locale.US, ".%02d", frac) else ""
        // معزول LTR: من غير العزل الإشارة السالبة بتتقفّى آخر الرقم في واجهة عربية.
        return com.daftari.app.U.isolate(if (neg) "−$s" else s)
    }

    /** لاتيني دايمًا — للاستخدام الداخلي فقط. النداء من الشاشات يبقى [pct] اللي بتاخد Context. */
    private fun pctLatin(v: Double): String = String.format(Locale.US, "%.1f%%", v)

    fun money(c: Context, v: Double): String =
        com.daftari.app.U.digits(money(v), com.daftari.app.data.Prefs(c).arabicDigits)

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
        AlertDialog.Builder(c).setMessage(msg)
            .setPositiveButton("نعم") { _, _ -> try { onOk() } catch (e: Throwable) { } }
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

    fun kv(c: Context, card: LinearLayout, label: String, value: String, bold: Boolean = false, color: Int? = null) {
        B4.hr(c, card, 4, 4)
        B4.row(c, card, label, "", B4.text(c, value, if (bold) 15f else 13f, color ?: B4.ink(c, B4.Pal.NEW), bold = bold), p = B4.Pal.NEW)
    }

    fun note(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
    }

    fun emptyState(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 12f, B4.muted(c, B4.Pal.NEW)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 16), 0, B4.dp(c, 16))
        })
    }

    /** نسخة بأربع وسائط، بتفوّض لـ[SysBStates.empty] — نفس التوقيع ونفس المعنى. */
    fun emptyState(c: Context, card: LinearLayout, what: String, next: String) =
        com.daftari.app.build.sys.SysBStates.empty(c, card, what, next)

    fun chip(c: Context, s: String, on: Boolean, onClick: (() -> Unit)? = null): android.widget.TextView =
        B4.text(c, s, 12f, if (on) B4.ink(c, B4.Pal.NEW) else B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)), bold = true).apply {
            gravity = Gravity.CENTER
            background = if (on) B4.rounded(c, B4.cream(c, B4.Pal.NEW), 14) else B4.rounded(c, B4.navy(c, B4.Pal.NEW), 14, B4.goldFill(c))
            setPadding(B4.dp(c, 12), B4.dp(c, 7), B4.dp(c, 12), B4.dp(c, 7))
            isClickable = true
            if (onClick != null) setOnClickListener { onClick() }
        }
}
