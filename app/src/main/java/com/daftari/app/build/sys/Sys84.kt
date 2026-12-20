package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * SYS-84 — نظام التخصيص ونظام الإصدارات.
 *
 * اللي كان: `Prefs` و`ThemePacks` بيخصّصوا، ومفيش **إصدارات** للتخصيص: تغيّر
 * حاجة، تعوز ترجع للي كان قبلها، مفيش طريق.
 * اللي هنا: لقطة تخصيص مسماة ومرقّمة، ببصمة وتاريخ، بتترجع بضغطة. اللقطة بتغطي
 * مفاتيح التخصيص بس (أرقام · حركة · ألوان · كثافة · واجهة · دفء) — مش بيانات
 * المستخدم ولا المحتوى.
 */
object SysBProfile {

    const val STORE = "s84"
    const val MAX = 10

    /** مفاتيح التخصيص: «ملف الإعدادات|المفتاح». */
    private val KEYS = listOf(
        "daftari|arabicDigits",
        "daftari|reduce_motion",
        "daftari|color_base",
        "daftari|color_accent",
        "daftari|color_paper",
        "daftari|home_hero",
        "daftari|touch_fx",
        "daftari|mesh_tilt",
        "daftari|power_saving",
        "daftari|focus_warmth",
        "daftari_tools|font_pct",
        "daftari_sys|s28_mode",
        "daftari_sys|s31_degree",
        "daftari_sys|s103_level",
        "daftari_sys|s33_on",
        "daftari_sys|s33_from",
        "daftari_sys|s33_to"
    )

    fun keys(): List<String> = KEYS

    /** القيم الحالية للتخصيص فقط. */
    fun current(c: Context): JSONObject {
        val o = JSONObject()
        for (spec in KEYS) {
            val p = spec.split("|")
            if (p.size != 2) continue
            val v = try { c.getSharedPreferences(p[0], Context.MODE_PRIVATE).all[p[1]] } catch (e: Throwable) { null }
            o.put(spec, if (v == null) "" else v.toString())
        }
        return o
    }

    /** بيكتب القيم راجعة بنفس نوعها الحالي. */
    fun applyData(c: Context, data: JSONObject): Int {
        var n = 0
        val it = data.keys()
        while (it.hasNext()) {
            val spec = it.next()
            val p = spec.split("|")
            if (p.size != 2) continue
            val sp = c.getSharedPreferences(p[0], Context.MODE_PRIVATE)
            val cur = sp.all[p[1]]
            val v = data.optString(spec, "")
            val ed = sp.edit()
            when (cur) {
                is Boolean -> ed.putBoolean(p[1], v == "true")
                is Int -> ed.putInt(p[1], v.toIntOrNull() ?: 0)
                is Long -> ed.putLong(p[1], v.toLongOrNull() ?: 0L)
                is Float -> ed.putFloat(p[1], v.toFloatOrNull() ?: 0f)
                else -> ed.putString(p[1], v)
            }
            ed.apply()
            n++
        }
        return n
    }

    fun list(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun nextVersion(c: Context): Int {
        var max = 0
        for (o in list(c)) if (o.optInt("v", 0) > max) max = o.optInt("v", 0)
        return max + 1
    }

    fun save(c: Context, name: String): JSONObject {
        val data = current(c)
        val o = JSONObject()
        o.put("v", nextVersion(c))
        o.put("name", if (name.isBlank()) "إصدار بدون اسم" else name)
        o.put("at", System.currentTimeMillis())
        o.put("hash", SB.sha256Text(data.toString()))
        o.put("data", data)
        S.store(c, STORE).add(o)
        trim(c)
        return o
    }

    private fun trim(c: Context) {
        val all = list(c)
        if (all.size <= MAX) return
        val keep = all.sortedByDescending { it.optInt("v", 0) }.take(MAX)
        S.store(c, STORE).save(keep)
    }

    fun restore(c: Context, id: String): Int {
        val o = list(c).firstOrNull { it.optString("id", "") == id } ?: return 0
        val data = o.optJSONObject("data") ?: return 0
        return applyData(c, data)
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }
}

class Sys84 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cur = SysBProfile.current(c)
        val all = SysBProfile.list(c)

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val s = S.section(c, col, "التخصيص الحالي", "المفاتيح اللي بتدخل في الإصدار", "◉")
        SB.kv(c, s, "عدد المفاتيح", SB.n(c, SysBProfile.keys().size.toLong()))
        SB.kv(c, s, "بصمة التخصيص الآن", SB.sha256Text(cur.toString()).take(16) + "…", B4.gold(c))
        SB.kv(c, s, "الأرقام", if (cur.optString("daftari|arabicDigits", "false") == "true") "هندية" else "غربية")
        SB.kv(c, s, "الحركة", cur.optString("daftari_sys|s31_degree", "2") + " · " + (if (cur.optString("daftari|reduce_motion", "false") == "true") "تقليل مفعّل" else "عادي"))
        SB.kv(c, s, "الكثافة", cur.optString("daftari_sys|s28_mode", "1") + " (0 مريح · 2 مضغوط)")
        SB.kv(c, s, "حجم الخط", cur.optString("daftari_tools|font_pct", "100") + "٪")
        SB.action(c, s, "احفظ الحالة كإصدار", true) {
            S.ask(c, "اسم الإصدار", listOf("الاسم" to "")) { v ->
                val o = SysBProfile.save(c, if (v.isEmpty()) "" else v[0])
                note = "اتحفظ إصدار رقم " + SB.n(c, o.optInt("v", 0).toLong())
                reload()
            }
        }

        val list = S.section(c, col, "الإصدارات", "بترجع لأي إصدار بضغطة", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش إصدار محفوظ. احفظ الحالة الحالية الأول.")
        all.sortedByDescending { it.optInt("v", 0) }.forEach { o ->
            B4.hr(c, list, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, "إصدار " + SB.n(c, o.optInt("v", 0).toLong()) + " — " + o.optString("name", ""), 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, SB.stamp(o.optLong("at", 0L)), true))
            list.addView(head)
            SB.kv(c, list, "البصمة", o.optString("hash", "").take(16) + "…")
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            acts.addView(B4.button(c, "رجوع للإصدار ده", false) {
                S.confirm(c, "ترجع التخصيص لإصدار " + o.optInt("v", 0) + "؟") {
                    val n = SysBProfile.restore(c, o.optString("id", ""))
                    note = "اترجعت " + SB.n(c, n.toLong()) + " قيمة"
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B4.button(c, "حذف", false) {
                SysBProfile.remove(c, o.optString("id", "")); note = "اتحذف إصدار"; reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            list.addView(acts)
        }

        val lim = S.section(c, col, "النطاق", "بصراحة", "⚑")
        S.note(c, lim, "الإصدار بيحفظ مفاتيح التخصيص بس (" + SB.n(c, SysBProfile.keys().size.toLong()) + " مفتاح: أرقام، حركة، ألوان، كثافة، خط، دفء، هدوء). بيانات المستخدم والمحتوى مش هنا — دول ليهم النسخ الاحتياطي والتصدير.")
        S.note(c, lim, "أقصى عدد إصدارات محفوظة " + SB.n(c, SysBProfile.MAX.toLong()) + "؛ الأقدم بيتشال لوحده.")
        B4.footer(c, col, "تخصيص مرقّم بإصدارات وبصمات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التخصيص والإصدارات", "احفظ حالتك وارجع لأي إصدار")
        col = c0; reload(); return sv
    }
}
