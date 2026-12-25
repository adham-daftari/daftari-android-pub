package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0206 — حصاد العام الإيماني.
 *
 * كل رقم هنا مقروء من تخزين التطبيق الحقيقي (`data/Prefs` وسجلات الباب) — مش عدّاد
 * موازي. اللي مش مسجَّل بيظهر «لا شيء»، واللي بيتسجل بيتحسب.
 */
class Itm0206 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = com.daftari.app.data.Prefs(c)
        val year = java.time.LocalDate.now().year

        val sabha = p.sabhaCount
        val fasts = try { p.fastingDays().size } catch (e: Throwable) { 0 }
        val qada = p.qadaFasts
        val khatma = p.khatmaDone
        val pages = S.store(c, "s180_log").list().sumOf { it.optInt("pages", 0) }
        val days = S.store(c, "s180_log").list().map { it.optString("date") }.filter { it.isNotBlank() }.distinct().size
        val charity = S.store(c, "s68_entries").list().filter { it.optString("kind") == "تبرع" }
            .sumOf { it.optDouble("amount", 0.0) }

        val s = S.section(c, col, "حصاد " + SA.d(c, year.toString()), "من سجلات التطبيق", "◉")
        S.kv(c, s, "تسبيح", SA.d(c, sabha.toString()) + " مرة", bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "أيام صيام مسجّلة", SA.d(c, fasts.toString()) + " يوم", bold = true)
        S.kv(c, s, "قضاء فوائت", SA.d(c, qada.toString()), bold = true)
        S.kv(c, s, "ختمات أتممتها", SA.d(c, khatma.toString()), bold = true)
        S.kv(c, s, "صفحات قرأتها", SA.d(c, pages.toString()) + " صفحة", bold = true)
        S.kv(c, s, "أيام فيها قراءة", SA.d(c, days.toString()) + " يوم")
        S.kv(c, s, "تبرعات مسجّلة", S.fmt(c, "%.2f", charity), bold = true, color = B4.ok(c))

        val n = S.section(c, col, "اللي مش متسجل", "مش بنخمّن", "▤")
        S.note(c, n, "الحصاد بيجمع اللي التطبيق عارفه فعلًا. أي عبادة مش مسجّلة في التطبيق مش هتظهر — مش بنكمّلها بتقدير.")
        S.note(c, n, "العدّادات دي بتتجمع على مستوى الجهاز. لو مسحت بيانات التطبيق، الحصاد بيبدأ من أول وجديد.")
        B4.footer(c, col, "الأرقام من تخزين التطبيق — مفيش عدّاد تاني بيتحسب لوحده")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حصاد العام", "ITM-0206 · من سجلاتك")
        col = c0; reload(); return sv
    }
}
