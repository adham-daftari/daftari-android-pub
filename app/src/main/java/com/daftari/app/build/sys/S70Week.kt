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
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.FastLog
import com.daftari.app.data.Prefs
import com.daftari.app.data.SabhaLog
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * 70 — أسبوعي الإيماني. أرقام من سجلات المستخدم نفسه، مش من الكود.
 *
 * **الفرق عن النسخة القديمة (`ui/blk3/S69_72.kt`):** هناك كان تسعة نصوص ثابتة بلا رقم
 * واحد محسوب. هنا كل رقم بيتقرا من سجل حقيقي:
 * التسبيح من `SabhaLog` · الصيام من `FastLog` · الأذكار من علامات الإتمام اللي بيكتبها
 * `AdhkarSectionFragment` (`adh_done_<اليوم>_<رقم الباب>`) · صفحات الختمة من `KhatmaStore`.
 *
 * **واللي بيتحفظ:** هدف الأسبوع اللي المستخدم بيحدده (تسبيح في اليوم، وصيام في الأسبوع)
 * في `Prefs` بمفاتيح `s70_`، والشاشة بتقارن الفعلي بالهدف.
 */
class S70Week : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun num(c: Context, v: Int): String = U.digits(v.toString(), Prefs(c).arabicDigits)

    private fun dayName(d: LocalDate): String =
        d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ar"))

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val targetSabha = SA.i(c, KEY_SABHA, 100)
        val targetFast = SA.i(c, KEY_FAST, 2)

        val week = try { SabhaLog(c).week() } catch (e: Throwable) { CrashGuard.log(e); emptyList<Pair<String, Int>>() }
        val fastDays = try { FastLog.days(c) } catch (e: Throwable) { CrashGuard.log(e); emptySet<String>() }
        val sections = try { com.daftari.app.ui.adhkar.AdhkarStore.get(c) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
        val sp = com.daftari.app.tools.T.sp(c)
        val pages = try { com.daftari.app.library.KhatmaStore(c).donePages().size } catch (e: Throwable) { CrashGuard.log(e); 0 }

        val today = LocalDate.now()
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }

        fun sabhaOf(i: Int): Int = week.getOrNull(i)?.second ?: 0
        fun adhkarDone(d: LocalDate): Int {
            val iso = d.toString()
            var k = 0
            for (s in sections) if (sp.getBoolean("adh_done_" + iso + "_" + s.id, false)) k++
            return k
        }

        val sabhaTotal = (0..6).sumOf { sabhaOf(it) }
        val fastTotal = days.count { fastDays.contains(it.toString()) }
        val adhkarTotal = days.sumOf { adhkarDone(it) }
        val sabhaTargetWeek = targetSabha * 7
        val maxSabha = (0..6).maxOf { sabhaOf(it) }.coerceAtLeast(1)

        // ---- هدف الأسبوع ----
        val tCard = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, tCard, "هدف الأسبوع", "إنت اللي بتحدده", "◎")
        S.kv(c, tCard, "تسبيح في اليوم", num(c, targetSabha), bold = true)
        S.kv(c, tCard, "صيام في الأسبوع", num(c, targetFast) + " يوم")
        SB.action(c, tCard, "تعديل الهدف", filled = false) { askTargets() }

        // ---- ملخص الأسبوع ----
        val s1 = S.section(c, col, "ملخص السبعة أيام", "من سجلاتك", "◈")
        val sum = B4.card(c, s1)
        S.kv(c, sum, "التسبيح", num(c, sabhaTotal) + " من " + num(c, sabhaTargetWeek), bold = true)
        sum.addView(B4.bar(c, if (sabhaTargetWeek > 0) (sabhaTotal.toFloat() / sabhaTargetWeek) else 0f, 6),
            LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 4) })
        S.kv(c, sum, "أيام الصيام", num(c, fastTotal) + " من " + num(c, targetFast), bold = true)
        sum.addView(B4.bar(c, if (targetFast > 0) (fastTotal.toFloat() / targetFast) else 0f, 6),
            LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 4) })
        S.kv(c, sum, "أبواب الأذكار المكتملة", num(c, adhkarTotal) + " من " + num(c, sections.size * 7))
        S.kv(c, sum, "صفحات الختمة المسجّلة", num(c, pages))

        // ---- يوم بيوم ----
        val s2 = S.section(c, col, "يوم بيوم", "آخر سبعة أيام", "▤")
        for (i in 0..6) {
            val d = days[i]
            val card = B4.card(c, s2, goldBorder = i == 6)
            val row = B4.hrow(c)
            row.addView(B4.text(c, dayName(d) + (if (i == 6) " · النهاردة" else ""), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, num(c, d.dayOfMonth) + "/" + num(c, d.monthValue), 11.5f, B4.muted(c, B4.Pal.NEW)))
            card.addView(row)

            val s = sabhaOf(i)
            card.addView(B4.bar(c, s.toFloat() / maxSabha.toFloat(), 5),
                LinearLayout.LayoutParams(-1, B4.dp(c, 5)).apply { topMargin = B4.dp(c, 6) })

            val bits = ArrayList<String>()
            bits.add("تسبيح " + num(c, s))
            if (fastDays.contains(d.toString())) bits.add("صيام ✓")
            if (sections.isNotEmpty()) bits.add("أذكار " + num(c, adhkarDone(d)) + "/" + num(c, sections.size))
            card.addView(B4.text(c, bits.joinToString(" · "), 11.5f, B4.muted(c, B4.Pal.NEW)).apply {
                setPadding(0, B4.dp(c, 6), 0, 0)
            })
        }

        if (sabhaTotal == 0 && fastTotal == 0 && adhkarTotal == 0) {
            val e = B4.card(c, col)
            S.empty(c, e, "مفيش تسجيل في السبعة أيام اللي فاتوا. أول ما تسجّل تسبيح أو صيام أو تخلّص باب أذكار، الأرقام دي هتتحرك لوحدها.")
        }

        val t = S.section(c, col, "الأرقام منين", "مصدر كل رقم", "⚑")
        S.note(c, t, "التسبيح: سجل السبحة اليومي. الصيام: سجل الصيام. الأذكار: علامة «خلّصت الباب» اللي بتتحفظ مع كل باب. الختمة: الصفحات اللي علّمتها في الختمة.")
        S.note(c, t, "مفيش رقم في الشاشة مكتوب بالإيد؛ اللي مش مسجّل بيظهر صفر، مش رقم من عندنا.")
        B4.footer(c, col, "S70 · آخر 7 أيام · من سجلاتك")
    }

    private fun askTargets() {
        val c = requireContext()
        S.ask(c, "هدف الأسبوع", listOf(
            "تسبيح في اليوم" to SA.i(c, KEY_SABHA, 100).toString(),
            "صيام في الأسبوع (أيام)" to SA.i(c, KEY_FAST, 2).toString()
        ), numeric = setOf(0, 1)) { v ->
            val a = v.getOrNull(0)?.trim()?.toIntOrNull()
            val b = v.getOrNull(1)?.trim()?.toIntOrNull()
            if (a == null || a < 0 || b == null || b < 0) {
                note = "الهدف ما اتحفظش: الأرقام لازم تكون صفر أو أكبر."
            } else {
                SA.setI(c, KEY_SABHA, a)
                SA.setI(c, KEY_FAST, b)
                note = "اتحفظ هدف الأسبوع: " + num(c, a) + " تسبيح في اليوم، " + num(c, b) + " صيام."
            }
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أسبوعي الإيماني", "آخر سبعة أيام من سجلاتك")
        col = c0
        reload()
        return sv
    }

    companion object {
        private const val KEY_SABHA = "s70_target_sabha"
        private const val KEY_FAST = "s70_target_fast"
    }
}
