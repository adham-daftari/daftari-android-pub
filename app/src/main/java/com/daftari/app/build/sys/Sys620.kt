package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.ui.doors.Routes
import org.json.JSONObject

/**
 * ITM-0620 — مقارنة قبل وبعد لكل شاشة رئيسية.
 *
 * بتعمل «لقطة» لأرقام الشاشة اللي تختارها (عدد مدخلاتها · الوضع · الأرقام العربية · المحتوى
 * المعتمد مقابل المحجوب) قبل التغيير وبعده، وبتقارنهم سطر بسطر.
 * **مفيش صور ولا ادعاء إن الشكل اتغيّر** — الأرقام من الملفات نفسها على الجهاز.
 */
class Sys620 : Fragment() {
    private lateinit var col: LinearLayout
    private var screen = ""

    private val tracked = listOf(
        "shubuhat" to "ردود الشبهات",
        "akhlaq" to "أخلاق المسلم",
        "qna" to "أسئلة وأجوبة",
        "reference" to "المرجع السريع",
        "atheism" to "الرد على الإلحاد",
        "masarif" to "توزيع الزكاة"
    )

    private fun snapshot(asset: String): JSONObject {
        val c = requireContext()
        val a = com.daftari.app.build.pray.Content.audit(c, asset)
        val o = JSONObject()
        o.put("total", a.total)
        o.put("visible", a.visible)
        o.put("hidden", a.total - a.visible)
        o.put("simple", S.prefs(c).getBool("s581_simple", false))
        o.put("d", java.time.LocalDate.now().toString() + " " + java.time.LocalTime.now().withNano(0).toString())
        return o
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "مقارنة قبل وبعد", "أرقام الشاشة · مش صور", "◈")
        S.kv(c, s, "شاشات متتبَّعة", S2.n(tracked.size), bold = true)
        S.kv(c, s, "شاشات التطبيق", S2.n(Routes.labels.size), bold = true)
        S.note(c, s, "اللقطة بتاخد أرقام الملف المحمّل والوضع الحالي. لو الأرقام اتغيّرت، الفرق بيبان سطر بسطر.")

        col.addView(S2.chips(c, tracked.map { it.second }, tracked.indexOfFirst { it.first == screen }.coerceAtLeast(0)) { i ->
            screen = tracked[i].first
            reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val asset = if (screen.isBlank()) tracked[0].first else screen
        val key = "s620_" + asset
        val before = try { JSONObject(S.prefs(c).get(key + "_b", "{}")) } catch (e: Throwable) { JSONObject() }
        val after = try { JSONObject(S.prefs(c).get(key + "_a", "{}")) } catch (e: Throwable) { JSONObject() }

        val card = B4.card(c, col)
        B4.cardHead(c, card, "الشاشة: " + (tracked.firstOrNull { it.first == asset }?.second ?: asset), "قبل / بعد", "◆")
        B4.tableHead(c, card, listOf("الرقم", "قبل", "بعد"))
        val fields = listOf("total" to "إجمالي المدخلات", "visible" to "معتمد وظاهر", "hidden" to "محجوب")
        for ((k, label) in fields) {
            val b = if (before.has(k)) S2.n(before.optInt(k, 0)) else "—"
            val a2 = if (after.has(k)) S2.n(after.optInt(k, 0)) else "—"
            B4.tableRow(c, card, listOf(label, b, a2), bold = b != a2 && b != "—" && a2 != "—")
        }
        val bs = if (before.has("simple")) (if (before.optBoolean("simple")) "مبسّط" else "كامل") else "—"
        val as2 = if (after.has("simple")) (if (after.optBoolean("simple")) "مبسّط" else "كامل") else "—"
        B4.tableRow(c, card, listOf("وضع العرض", bs, as2))
        if (before.has("d")) S.note(c, card, "لقطة «قبل»: " + before.optString("d"))
        if (after.has("d")) S.note(c, card, "لقطة «بعد»: " + after.optString("d"))

        val row = B4.hrow(c)
        row.addView(B4.button(c, "خُد لقطة «قبل»") {
            S.prefs(requireContext()).put(key + "_b", snapshot(asset).toString())
            reload()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.button(c, "خُد لقطة «بعد»", filled = false) {
            S.prefs(requireContext()).put(key + "_a", snapshot(asset).toString())
            reload()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val diff = B4.card(c, col)
        B4.cardHead(c, diff, "الخلاصة", "هل فيه فرق", "◇")
        var changes = 0
        for ((k, _) in fields) if (before.has(k) && after.has(k) && before.optInt(k, 0) != after.optInt(k, 0)) changes++
        S.kv(c, diff, "أرقام اتغيّرت", S2.n(changes), bold = true,
            color = if (changes == 0) B4.muted(c, B4.Pal.NEW) else B4.gold(c))
        S.kv(c, diff, "المقارنة", if (before.length() == 0 || after.length() == 0) "ناقصة لقطة" else "مكتملة", bold = true)

        B4.footer(c, col, "أرقام من الملفات · مفيش صور ولا ادعاء")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مقارنة قبل وبعد", "ITM-0620 · أرقام لا صور")
        col = c0
        reload()
        return sv
    }
}
