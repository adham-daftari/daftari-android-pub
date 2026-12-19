package com.daftari.app.build.dhikr

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * ITM-0340 — وضع الاعتكاف والعشر الأواخر: برنامج مفصل لكل ليلة، وتتبع قيام وذكر وقراءة.
 *
 * **اللي بيشتغل فعلًا:** عشر ليالٍ (٢١–٣٠ من رمضان) محسوبة بالتقويم الهجري، ولكل ليلة أربع
 * خانات تتبّع (قيام · ذكر · قراءة · دعاء) بتعلّمها، مع نسبة إنجاز لكل ليلة وإجمالي للعشر،
 * ومؤشّر الليلة الحالية لو إحنا في العشر.
 *
 * **اللي مش هنا:** «برنامج مفصل» بمعنى نصوص وأدعية وفضائل كل ليلة — دي محتاجة مصدرًا.
 * الخانات الأربع أفعال عامة (قيام/ذكر/قراءة/دعاء) من غير أي عدد أو صيغة مخترعة.
 */
class DhikrItikaf : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    private val acts = listOf("قيام", "ذكر", "قراءة", "دعاء")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "العشر الأواخر", "تتبّع قيام وذكر وقراءة ودعاء لكل ليلة")
        col = sc.col
        build()
        return sc.root
    }

    private fun done(night: Int, act: String): Boolean =
        DK.rows(ctx0, "itikaf").any { it.optInt("n", -1) == night && it.optString("a") == act }

    private fun toggle(night: Int, act: String) {
        val rows = DK.rows(ctx0, "itikaf")
        val ex = rows.firstOrNull { it.optInt("n", -1) == night && it.optString("a") == act }
        if (ex == null) DK.addRow(ctx0, "itikaf", org.json.JSONObject().put("n", night).put("a", act).put("d", LocalDate.now().toString()))
        else DK.dropRow(ctx0, "itikaf", ex.optString("id"))
        build()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "العشر الأواخر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "تتبّع قيام وذكر وقراءة ودعاء لكل ليلة", 11f, B2.SUB, center = true))

        val (hy, hm, hd) = com.daftari.app.U.hijriFields(LocalDate.now())
        // منطق العشر في `DK.ashrNight` — دالة نقية.
        val night = DhikrMath.ashrNight(hm, hd)
        val inTen = night > 0
        val total = DK.rows(ctx, "itikaf").size
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "النهارده هجريًا", com.daftari.app.U.hijri(LocalDate.now(), prefs.arabicDigits), big = true))
        card.addView(B2.statRow(ctx, "إنجاز العشر", DK.n(ctx, total) + " من " + DK.n(ctx, 40)))
        card.addView(B2.progress(ctx, DhikrMath.ashrProgress(total), 6))
        if (inTen) card.addView(B2.t(ctx, "إنت في العشر — الليلة " + DK.n(ctx, night), 13f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        else card.addView(B2.t(ctx, "العشر تبدأ ليلة 21 من رمضان (بالتقويم، وقد تختلف بالرؤية بيوم).", 10.5f, B2.MUTED))

        col.addView(B2.section(ctx, "الليالي"))
        for (night in 21..30) {
            val n = acts.count { done(night, it) }
            val c = B2.card(ctx, 12, 10, 14)
            col.addView(c)
            val head = DK.hrow(ctx)
            head.addView(B2.t(ctx, "ليلة " + DK.n(ctx, night), 15f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, DK.n(ctx, n) + " / " + DK.n(ctx, acts.size), n == acts.size))
            c.addView(head)
            val row = DK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 6)
                }
            }
            for (a in acts) {
                val on = done(night, a)
                row.addView(B2.chipView(ctx, a, on).apply {
                    isClickable = true
                    setOnClickListener { toggle(night, a) }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B2.dp(ctx, 4) })
            }
            c.addView(row)
        }

        col.addView(B2.section(ctx, "اللي محتاج مصدر"))
        val mCard = B2.card(ctx, 12, 12, 14)
        col.addView(mCard)
        mCard.addView(B2.t(ctx, "محتاج مصدر", 13f, 0xFF9B2C2C.toInt(), bold = true))
        mCard.addView(B2.t(ctx, "فضائل الليالي وأدعية الاعتكاف وأحكامه (شروطه، ما يبطل به) مسائل شرعية محتاجة مصدرًا معتمدًا. الشاشة بتتتبّع أفعالك، مش بتكتب برنامجًا شرعيًا من عندها.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        mCard.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, 0xFF9B2C2C.toInt(), bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        col.addView(B2.note(ctx, "الليالي بالتقويم الهجري على جهازك (أم القرى + تصحيح الهلال). التتبّع محلي، ومفيش أي عدد أو صيغة مكتوبة في الكود."))
    }
}
