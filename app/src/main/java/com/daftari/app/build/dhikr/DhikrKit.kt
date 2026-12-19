package com.daftari.app.build.dhikr

import android.content.Context
import android.content.SharedPreferences
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject

/**
 * عدة باب الأذكار: مخزن مستقل + قراءة موحّدة لحزمة الأذكار المعتمدة.
 *
 * **قاعدة المحتوى:** أي ذكر بيعرضه الباب ده بييجي من `library2/adhkar.json` ومعاه مصدره
 * (`source` + رقم المدخل + السند لو موجود). **مافيش ذكر مكتوب في الكود** — الكود بيعرض
 * اللي في الحزمة بس، فلو الحزمة ناقصة بتظهر ناقصة، مش بتتخمّن.
 */
object DK {

    private fun sp(c: Context): SharedPreferences = c.getSharedPreferences("daftari_dhikr", Context.MODE_PRIVATE)

    fun s(c: Context, k: String, d: String = ""): String = sp(c).getString("d_" + k, d) ?: d
    fun set(c: Context, k: String, v: String) { sp(c).edit().putString("d_" + k, v).apply() }
    fun i(c: Context, k: String, d: Int = 0): Int = sp(c).getInt("d_" + k, d)
    fun setI(c: Context, k: String, v: Int) { sp(c).edit().putInt("d_" + k, v).apply() }
    fun b(c: Context, k: String, d: Boolean = false): Boolean = sp(c).getBoolean("d_" + k, d)
    fun setB(c: Context, k: String, v: Boolean) { sp(c).edit().putBoolean("d_" + k, v).apply() }

    fun rows(c: Context, k: String): MutableList<JSONObject> {
        val out = ArrayList<JSONObject>()
        try {
            val a = JSONArray(sp(c).getString("d_" + k, "[]"))
            for (n in 0 until a.length()) a.optJSONObject(n)?.let { out.add(it) }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
    }

    fun saveRows(c: Context, k: String, l: List<JSONObject>) {
        val a = JSONArray()
        l.forEach { a.put(it) }
        sp(c).edit().putString("d_" + k, a.toString()).apply()
    }

    fun addRow(c: Context, k: String, o: JSONObject): JSONObject {
        if (!o.has("id")) o.put("id", "d" + System.currentTimeMillis().toString(36) + (Math.random() * 1000).toInt())
        val l = rows(c, k)
        l.add(o)
        saveRows(c, k, l)
        return o
    }

    fun updateRow(c: Context, k: String, id: String, f: (JSONObject) -> Unit) {
        val l = rows(c, k)
        l.firstOrNull { it.optString("id") == id }?.let(f)
        saveRows(c, k, l)
    }

    fun dropRow(c: Context, k: String, id: String) { saveRows(c, k, rows(c, k).filter { it.optString("id") != id }) }

    fun ar(c: Context): Boolean = Prefs(c).arabicDigits
    fun n(c: Context, v: Int): String = U.digits(v.toString(), ar(c))
    fun ns(c: Context, s: String): String = U.digits(s, ar(c))

    // ---- تخطيط مشترك (نفس ألوان B2، بلا كيت جديد) ----
    fun hrow(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

    fun addW(parent: LinearLayout, v: View, weight: Float, gap: Int = 8) {
        parent.addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
            marginStart = B2.dp(parent.context, gap)
        })
    }

    fun hr(c: Context, card: LinearLayout, top: Int = 6, bottom: Int = 6) {
        card.addView(View(c).apply {
            setBackgroundColor(B2.CARD_EDGE)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, B2.dp(c, 1)).apply {
                topMargin = B2.dp(c, top)
                bottomMargin = B2.dp(c, bottom)
            }
        })
    }

    /** ذكر واحد كما هو في الحزمة، بمصدره. */
    data class Item(val id: String, val group: String, val text: String, val source: String, val count: String)

    /** شيل التشكيل — للمطابقة على أسماء الأبواب. */
    fun norm(s: String): String = s.replace(Regex("[\\u0617-\\u061A\\u064B-\\u0652\\u0670\\u0640]"), "")

    private var cache: List<Item>? = null

    fun all(c: Context): List<Item> {
        cache?.let { return it }
        val out = ArrayList<Item>()
        try {
            for (g in com.daftari.app.library.Adhkar2.groups(c)) {
                val gn = g.titleClean.ifBlank { g.name }
                for (e in g.entries) {
                    val txt = e.duaText.ifBlank { e.displayText }
                    if (txt.isBlank()) continue
                    out.add(Item(
                        id = e.id,
                        group = gn,
                        text = txt,
                        source = buildString {
                            append(e.source)
                            if (e.number != null) append(" · رقم ").append(e.number)
                        },
                        count = e.countNote
                    ))
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        cache = out
        return out
    }

    /** أذكار باب معيّن بالكلمة المفتاحية (بعد شيل التشكيل). */
    fun byKeyword(c: Context, vararg keys: String): List<Item> {
        val k = keys.map { norm(it) }
        return all(c).filter { it2 -> k.any { norm(it2.group).contains(it) } }
    }

    fun sourceLine(it: Item): String = if (it.source.isBlank()) "بلا مصدر" else "المصدر: " + it.source
}
