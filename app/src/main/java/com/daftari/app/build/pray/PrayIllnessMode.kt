package com.daftari.app.build.pray

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * ITM-0394 — وضع المرض والعذر.
 *
 * بيسجّل فترة عذر (مرض · سفر · نفاس · أي عذر) بتاريخ بداية وعدد أيام، والدفتر بيتخطاها:
 * **ما بتحسبش فائتة، وما بتكسرش سلسلة الأيام**. الفترات بتظهر في الشاشة وتتقدر تشيلها.
 *
 * **رخص المريض في الصلاة والصيام: غير مكتوبة هنا.** هذه مسائل شرعية محتاجة مصدرًا، والشاشة
 * بتقول «محتاج مصدر» بدل ما تفتي. اللي بتعمله الشاشة حسابي بحت: تسجيل فترة، وتخطّيها في العدّ.
 */
class PrayIllnessMode : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "وضع المرض والعذر", "فترة عذر بتوقف العدّ من غير ما تكسر السلسلة")
        col = sc.col
        build()
        return sc.root
    }

    /** عدد الأيام المتصلة اللي فيها صلاة مسجّلة أو عذر مسجّل — من السجل نفسه. */
    private fun streak(ctx: android.content.Context): Int {
        // الحساب في `PK.streakOrPaused` — أيام العذر بتدخل كدالة عشان تتفحص من غير Android.
        val logged = PK.rows(ctx, "log").map { it.optString("d") }.toSet()
        return PrayMath.streakOrPaused(logged, { d -> PK.paused(ctx, d) }, LocalDate.now())
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "وضع المرض والعذر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "فترة عذر بتوقف العدّ من غير ما تكسر السلسلة", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        val ranges = PK.rows(ctx, "pausedays").filter { it.optString("why") != "private" }
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "سلسلة الأيام", 12f, B2.MUTED))
        card.addView(B2.t(ctx, PK.n(ctx, streak(ctx)) + " يوم", 28f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "اليوم اللي فيه عذر مسجّل بيتحسب جزء من السلسلة، مش كسر فيها.", 11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        col.addView(B2.section(ctx, "فترات العذر", PK.n(ctx, ranges.size), onDark = true))
        if (ranges.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش فترة عذر مسجّلة", 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for (r in ranges) {
            val from = r.optString("from")
            val to = r.optString("to").ifBlank { from }
            val row = B2.row(ctx, GlyphKind.SHIELD, "عذر من " + from, "لحد " + to, chip = "موقوف", chipDark = false)
            row.setOnClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف الفترة " + from + " → " + to + "؟")
                    .setPositiveButton("احذف") { _, _ -> PK.dropRow(ctx, "pausedays", r.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
            }
            col.addView(row)
        }
        col.addView(B2.button(ctx, "سجّل فترة عذر") { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.section(ctx, "الرخص", onDark = true))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        rCard.addView(B2.t(ctx, "محتاج مصدر", 13f, B2.GOLD_INK, bold = true))
        rCard.addView(B2.t(ctx, "رخص المريض في الصلاة والصيام (القصر، الجمع، الإفطار، القضاء) مسائل شرعية بأدلتها. الشاشة ما بتكتبش حكمًا من عندها.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        rCard.addView(B2.t(ctx, "المحتوى لم يُوثَّق بعد", 11f, B2.GOLD_INK, bold = true).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.note(ctx, "هذه الفترات بتتخطى في تتبّع الصلوات وفي عدّ السلسلة. الحذف بيرجّع الأيام للعدّ العادي، والتسجيلات القديمة ما بتتمسحش."))
    }

    private fun ask() {
        val ctx = ctx0
        val today = LocalDate.now()
        val days = intArrayOf(1, 3, 5, 7, 10, 14, 21, 30)
        val labels = days.map { PK.n(ctx, it) + " يوم" }.toTypedArray()
        AlertDialog.Builder(ctx).setTitle("فترة عذر تبدأ من اليوم").setItems(labels) { _, which ->
            val n = days[which]
            val to = today.plusDays((n - 1).toLong())
            PK.addRow(ctx, "pausedays", org.json.JSONObject()
                .put("from", today.toString()).put("to", to.toString()).put("why", "excuse"))
            Toast.makeText(ctx, "اتسجّلت من " + today + " لـ " + to, Toast.LENGTH_SHORT).show()
            build()
        }.setNegativeButton("إلغاء", null).show()
    }
}
