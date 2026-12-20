package com.daftari.app.build.sys

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 69 — أهدافي. شاشة على تخزين حقيقي، مش موك-أب.
 *
 * **الفرق عن النسخة القديمة (`ui/blk3/S69_72.kt`):** هناك كانت ٥ أهداف مكتوبة في الكود
 * بأشرطة تقدّم ثابتة («٦٠٪» و«٤٢٪»)، مفيش حفظ ومفيش زرار. هنا الهدف بيتكتب ويتحفظ
 * في `S.store` (Prefs) ويترجع زي ما هو بعد ما تقفل الشاشة، والتقدّم بيزيد وينقص بضغطة
 * بتتكتب فعلًا.
 *
 * **المفاتيح:** كلها ببادئة `s69_` — المخزن `s69_goals`، وكل هدف: `id` · `title` ·
 * `target` · `done` · `unit` · `due`.
 */
class S69Goals : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun store(c: Context) = S.store(c, KEY)

    private fun n(c: Context, v: Int): String = SB.n(c, v.toLong())

    /** يقرا الهدف كرقم، وأي قيمة مش رقم بترجع الصفر بدل ما ترمي. */
    private fun intOf(o: JSONObject, k: String): Int = try { o.optInt(k, 0) } catch (e: Throwable) { 0 }

    private fun ratio(done: Int, target: Int): Float =
        if (target <= 0) 0f else (done.toFloat() / target.toFloat()).coerceIn(0f, 1f)

    private fun dueText(due: String): String {
        if (due.isBlank()) return ""
        return try {
            val d = LocalDate.parse(due)
            val left = ChronoUnit.DAYS.between(LocalDate.now(), d)
            when {
                left > 1 -> "باقي " + left + " يوم"
                left == 1L -> "باقي يوم"
                left == 0L -> "آخر يوم"
                else -> "فات موعده"
            }
        } catch (e: Throwable) { "" }
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val goals = try { store(c).list() } catch (e: Throwable) { CrashGuard.log(e); mutableListOf() }
        val doneCount = goals.count { intOf(it, "done") >= intOf(it, "target") && intOf(it, "target") > 0 }

        val head = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, head, "أهدافك", if (goals.isEmpty()) "مفيش أهداف بعد" else n(c, goals.size) + " هدف · " + n(c, doneCount) + " مكتمل", "◎")
        if (goals.isNotEmpty()) {
            val totalTarget = goals.sumOf { intOf(it, "target") }
            val totalDone = goals.sumOf { intOf(it, "done") }
            head.addView(B4.bar(c, ratio(totalDone, totalTarget), 6), LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 8) })
            S.kv(c, head, "إجمالي التقدّم", n(c, totalDone) + " من " + n(c, totalTarget))
        }
        SB.action(c, head, "هدف جديد", filled = true) { askNew() }

        if (goals.isEmpty()) {
            val e = B4.card(c, col)
            S.empty(c, e, "مفيش هدف محفوظ. أول هدف بتكتبه بيظهر هنا ويفضل بعد ما تقفل الشاشة.")
            SB.action(c, e, "اكتب أول هدف", filled = true) { askNew() }
        }

        val s = S.section(c, col, "الأهداف", "الزرار بيحفظ في الجهاز فورًا", "◈")
        for (g in goals) {
            val id = g.optString("id")
            val title = g.optString("title").ifBlank { "هدف بلا عنوان" }
            val target = intOf(g, "target")
            val done = intOf(g, "done")
            val unit = g.optString("unit").ifBlank { "مرة" }
            val card = B4.card(c, s, goldBorder = done >= target && target > 0)

            val row = B4.hrow(c)
            row.addView(B4.text(c, title, 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            if (done >= target && target > 0) row.addView(B4.pill(c, "مكتمل", true))
            card.addView(row)

            val sub = ArrayList<String>()
            sub.add(n(c, done) + " من " + n(c, target) + " " + unit)
            val due = dueText(g.optString("due"))
            if (due.isNotBlank()) sub.add(due)
            card.addView(B4.text(c, sub.joinToString(" · "), 11.5f, B4.muted(c, B4.Pal.NEW)))
            card.addView(B4.bar(c, ratio(done, target), 6), LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 6) })

            val actions = B4.hrow(c)
            actions.addView(B4.button(c, "＋ زوّد", true) {
                store(c).update(id) { o -> o.put("done", intOf(o, "done") + 1) }
                note = "اتسجّل تقدّم في «" + title + "»"
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            actions.addView(B4.button(c, "− رجّع", false) {
                store(c).update(id) { o -> o.put("done", (intOf(o, "done") - 1).coerceAtLeast(0)) }
                note = "اترجع تقدّم «" + title + "» خطوة"
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            card.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

            val actions2 = B4.hrow(c)
            actions2.addView(B4.button(c, "تصفير العدّاد", false) {
                store(c).update(id) { o -> o.put("done", 0) }
                note = "اتصفّر عدّاد «" + title + "»"
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            actions2.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف الهدف «" + title + "»؟ التقدّم المسجّل فيه هيضيع.") {
                    store(c).remove(id)
                    note = "اتحذف «" + title + "»"
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            card.addView(actions2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        }

        val t = S.section(c, col, "وين بيتحفظ", "بصراحة", "⚑")
        S.note(c, t, "الأهداف بتتحفظ على الجهاز في نفس مخزن الإعدادات. بتفضل بعد ما تقفل التطبيق، وبتتمسح لما تمسح بيانات التطبيق.")
        B4.footer(c, col, "S69 · أهداف بعدد وخطوة · تخزين محلي")
    }

    private fun askNew() {
        val c = requireContext()
        val due = LocalDate.now().plusMonths(1).toString()
        S.ask(c, "هدف جديد", listOf(
            "عنوان الهدف" to "",
            "الهدف (رقم)" to "30",
            "الوحدة (مرة · صفحة · جزء)" to "مرة",
            "ينتهي في (سنة-شهر-يوم)" to due
        ), numeric = setOf(1)) { v ->
            val title = v.getOrNull(0)?.trim().orEmpty()
            val target = v.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            if (title.isBlank()) {
                note = "الهدف ما اتضافش: العنوان فاضي."
            } else if (target <= 0) {
                note = "الهدف ما اتضافش: الرقم لازم يكون أكبر من صفر."
            } else {
                try {
                    store(c).add(JSONObject()
                        .put("title", title)
                        .put("target", target)
                        .put("done", 0)
                        .put("unit", (v.getOrNull(2)?.trim().orEmpty()).ifBlank { "مرة" })
                        .put("due", v.getOrNull(3)?.trim().orEmpty()))
                    note = "اتضاف «" + title + "» — هدف " + n(c, target) + "."
                } catch (e: Throwable) {
                    CrashGuard.log(e)
                    note = "الهدف ما اتحفظش: خطأ في التخزين."
                }
            }
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أهدافي", "هدف بعدد وخطوة، محفوظ على الجهاز")
        col = c0
        reload()
        return sv
    }

    companion object { private const val KEY = "s69_goals" }
}
