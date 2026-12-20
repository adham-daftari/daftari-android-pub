package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * SYS-64 — كل تحديث يحمل رقمًا وتاريخًا ووصفًا وإصلاحات وتوافقًا وحجمًا ومصدرًا وحالة تحقق.
 *
 * اللي كان: `CHANGELOG.json` فيه `v` و`items` بس، وشاشة «ما الجديد» بتعرض الاتنين.
 * الشاشة دي بتقرا نفس الملف وبتعرض **الثمانية لكل إصدار**، وبتقول صريح أي حقل ناقص
 * في البيانات — مش بتخترع تاريخ ولا حجم ولا مصدر.
 *
 * عشان الملف يبقى كامل، كل مدخل يبقى بالشكل:
 *   { "v": "3.65.0", "date": "2026-12-17", "summary": "…", "items": ["…"],
 *     "fixes": ["…"], "compat": "أندرويد 8+", "size": "12.4 م.ب",
 *     "source": "بناء محلي — tree_sha256 06a6c430…", "verified": "غير متحقق على جهاز" }
 */
object SysBChangelog {

    private val ASSETS = listOf("CHANGELOG.json", "docs/CHANGELOG.json", "changelog.json")

    class Field(val label: String, val keys: List<String>)

    /** الحقول الثمانية المطلوبة — بالترتيب. */
    val fields: List<Field> = listOf(
        Field("رقم الإصدار", listOf("v", "version", "ver")),
        Field("التاريخ", listOf("date", "dateISO", "at")),
        Field("الوصف", listOf("summary", "description", "desc", "title")),
        Field("الإصلاحات", listOf("fixes", "fixed", "repairs")),
        Field("التوافق", listOf("compat", "minSdk", "compatibility")),
        Field("الحجم", listOf("size", "bytes", "apkSize")),
        Field("المصدر", listOf("source", "from", "url")),
        Field("حالة التحقق", listOf("verified", "status", "check"))
    )

    fun read(c: Context): JSONArray? {
        for (name in ASSETS) {
            val t = SB.asset(c, name) ?: continue
            try {
                val o = JSONObject(t)
                val a = o.optJSONArray("entries") ?: o.optJSONArray("versions") ?: o.optJSONArray("items")
                if (a != null) return a
            } catch (e: Throwable) {
                try { return JSONArray(t) } catch (e2: Throwable) { }
            }
        }
        return null
    }

    /** قيمة الحقل بأي من أسمائه؛ والمصفوفة بتتحوّل سطور مفصولة. */
    fun value(o: JSONObject, f: Field): String {
        for (k in f.keys) {
            if (!o.has(k)) continue
            val raw = o.opt(k)
            val v = when (raw) {
                null -> ""
                is JSONArray -> {
                    val parts = ArrayList<String>()
                    for (i in 0 until raw.length()) parts.add(raw.optString(i, ""))
                    parts.joinToString(" · ")
                }
                else -> raw.toString()
            }
            if (v.isNotBlank() && v != "null") return v
        }
        return ""
    }

    fun filled(o: JSONObject): Int {
        var n = 0
        for (f in fields) if (value(o, f).isNotBlank()) n++
        return n
    }
}

class Sys64 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val a = SysBChangelog.read(c)

        if (a == null) {
            SB.banner(c, col, "ملف السجل (سجل التغييرات) مش في الأصول — مفيش إصدارات تتقري.", B4.muted(c, B4.Pal.NEW))
        } else {
            var full = 0
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                if (SysBChangelog.filled(o) == SysBChangelog.fields.size) full++
            }
            SB.banner(
                c, col,
                "إصدارات كاملة الحقول: " + SB.n(c, full.toLong()) + " من " + SB.n(c, a.length().toLong()),
                if (full == a.length()) B4.ok(c) else B4.bad(c)
            )
        }

        if (a != null) {
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val n = SysBChangelog.filled(o)
                val v = SysBChangelog.value(o, SysBChangelog.fields[0])
                val card = S.section(c, col, "الإصدار " + (if (v.isBlank()) "؟" else v), SB.n(c, n.toLong()) + " من " + SB.n(c, 8L) + " حقل", "▤")
                B4.hr(c, card, 2, 2)
                card.addView(B4.pill(c, if (n == 8) "كامل" else "ناقص " + SB.n(c, (8 - n).toLong()) + " حقل", n == 8))
                SysBChangelog.fields.forEach { f ->
                    val got = SysBChangelog.value(o, f)
                    SB.kv(c, card, f.label, if (got.isBlank()) "ناقص" else got, if (got.isBlank()) B4.bad(c) else B4.ink(c, B4.Pal.NEW))
                }
            }
        }

        val schema = S.section(c, col, "الشكل المطلوب لكل مدخل", "ثمانية حقول — دي اللي الشاشة بتفحصها", "⌘")
        B4.tableHead(c, schema, listOf("الحقل", "المفتاح في JSON"))
        SysBChangelog.fields.forEach { f ->
            B4.tableRow(c, schema, listOf(f.label, f.keys[0]))
        }
        S.note(c, schema, "السجل الحالي فيه رقم الإصدار والبنود بس. الباقي (تاريخ · وصف · إصلاحات · توافق · حجم · مصدر · تحقق) لازم يتكتب من اللي بيعمل البناء — الشاشة مش بتولّده.")
        B4.footer(c, col, "كل إصدار: 8 حقول، والناقص بيبان")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "سجل التحديثات", "رقم · تاريخ · وصف · إصلاحات · توافق · حجم · مصدر · تحقق")
        col = c0; reload(); return sv
    }
}
