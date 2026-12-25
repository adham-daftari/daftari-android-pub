package com.daftari.app.build.dhikr

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.quran.QuranDb
import java.time.LocalDate

/**
 * DHIKR-09 — مصحف القيام للتهجد.
 *
 * **اللي بيشتغل فعلًا:** خطة ليلية لقيام الليل: تختار الأجزاء اللي هتقراها الليلة (١–٣٠)،
 * والشاشة بتفتح **قارئ المصحف الموجود** على أول صفحة من الجزء، وبتحفظ إنجاز كل ليلة
 * وسلسلة الليالي. القارئ نفسه هو قارئ التطبيق (نفس الصفحات والخط)، فمفيش نسخة تانية
 * من المصحف ولا نص مكرر.
 *
 * **اللي ما بتعملهوش:** ما بتقترحش أجزاء ولا تحدد وردًا شرعيًا — الخطة إنت اللي بتحددها.
 * والأدعية الخاصة بالقيام محتاجة مصدر، فمافيش نص مكتوب هنا.
 */
class DhikrNightMushaf : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مصحف القيام", "خطة ليلية تفتح قارئ المصحف")
        col = sc.col
        build()
        return sc.root
    }

    /**
     * أول صفحة في الجزء من جدول المصحف نفسه (`MushafFragment.pageOfJuz`) — مش معادلة.
     * ٢٣ ديسمبر ٢٠٢٦: كانت `(juz-1)*20+1`، فـ٢٧ جزء من ٣٠ بيفتحوا صفحة غلط (الجزء ٢ = ٢٢).
     */
    private fun pageOfJuz(juz: Int): Int = com.daftari.app.quran.MushafFragment.pageOfJuz(juz)

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "مصحف القيام", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "خطة ليلية تفتح قارئ المصحف", 11f, B2.SUB, center = true))

        val today = LocalDate.now()
        val plan = DK.rows(ctx, "night")
        val todayPlan = plan.firstOrNull { it.optString("d") == today.toString() }
        val juzList = ArrayList<Int>()
        todayPlan?.optString("juz")?.split(",")?.forEach { j ->
            val v = com.daftari.app.U.parseInt(j)
            if (v != null && v in 1..30) juzList.add(v)
        }

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "خطة الليلة", 14f, B2.INK, bold = true))
        if (juzList.isEmpty()) {
            card.addView(B2.t(ctx, "مفيش خطة للليلة. اختار الأجزاء اللي هتقراها.", 11.5f, B2.MUTED))
        } else {
            card.addView(B2.t(ctx, "الأجزاء: " + juzList.joinToString("، ") { DK.n(ctx, it) }, 15f, B2.INK, bold = true).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
        }

        col.addView(B2.section(ctx, "اختار الأجزاء", onDark = true))
        val grid = B2.card(ctx, 12, 10, 14)
        col.addView(grid)
        var row: LinearLayout? = null
        for (j in 1..30) {
            if ((j - 1) % 6 == 0) {
                row = DK.hrow(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 4)
                    }
                }
                grid.addView(row)
            }
            val on = j in juzList
            row!!.addView(B2.chipView(ctx, DK.n(ctx, j), on).apply {
                isClickable = true
                setOnClickListener {
                    val list = ArrayList(juzList)
                    if (on) list.remove(j) else list.add(j)
                    saveToday(today, list)
                    build()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B2.dp(ctx, 4) })
        }

        if (juzList.isNotEmpty()) {
            col.addView(B2.button(ctx, "افتح المصحف على الجزء " + DK.n(ctx, juzList.first())) {
                try {
                    // ٢٣ ديسمبر ٢٠٢٦ — **السطر اللي بيتقاس.** الشاشة كانت بتحسب أول صفحة
                    // الجزء بمعادلة `(juz-1)*20+1` والجدول الصح في `MushafFragment`؛
                    // ٢٧ جزء من ٣٠ كانوا بيفتحوا صفحة غلط. الباتش نقل الجدول، والسطر ده
                    // بيطبع الصفحة اللي الشاشة فتحتها فعلًا عشان التحقق يبقى من اللوج
                    // مش من الحساب.
                    android.util.Log.e("DAFTARI_MUSHAF", "page=" + pageOfJuz(juzList.first()) + " juz=" + juzList.first())
                    val f = com.daftari.app.quran.MushafFragment.new(pageOfJuz(juzList.first()))
                    com.daftari.app.tools.T.push(this, f)
                } catch (e: Throwable) { Toast.makeText(ctx, "تعذّر فتح المصحف", Toast.LENGTH_SHORT).show() }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 10)
                }
            })
            col.addView(B2.button(ctx, "علّم قيام الليلة", primary = false) {
                if (todayPlan != null) DK.updateRow(ctx, "night", todayPlan.optString("id")) { it.put("done", true) }
                else DK.addRow(ctx, "night", org.json.JSONObject().put("d", today.toString()).put("juz", juzList.joinToString(",")).put("done", true))
                build()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 6)
                }
            })
        }

        col.addView(B2.section(ctx, "آخر الليالي", onDark = true))
        val hCard = B2.card(ctx, 12, 10, 14)
        col.addView(hCard)
        val doneNights = plan.count { it.optBoolean("done", false) }
        hCard.addView(B2.statRow(ctx, "ليالي علّمتها", DK.n(ctx, doneNights), big = true))
        for (r in plan.takeLast(7).reversed()) {
            hCard.addView(B2.row(ctx, GlyphKind.MOON, r.optString("d"),
                "الأجزاء " + r.optString("juz"),
                chip = if (r.optBoolean("done", false)) "✓" else "", chipDark = r.optBoolean("done", false)))
        }

        col.addView(B2.section(ctx, "فهرس السور (للمراجعة)", onDark = true))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.t(ctx, "أسماء السور من قاعدة المصحف نفسها — اضغط سورة تفتحها.", 11f, B2.MUTED))
        var sRow: LinearLayout? = null
        for (n in 1..QuranDb.SURA_NAMES.size) {
            if ((n - 1) % 3 == 0) {
                sRow = DK.hrow(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 3)
                    }
                }
                sCard.addView(sRow)
            }
            val idx = n
            sRow!!.addView(B2.chipView(ctx, QuranDb.SURA_NAMES[n - 1], false).apply {
                isClickable = true
                setOnClickListener {
                    try {
                        com.daftari.app.tools.T.push(this@DhikrNightMushaf, com.daftari.app.quran.SuraReaderFragment.new(idx, 1))
                    } catch (e: Throwable) { Toast.makeText(ctx, "تعذّر الفتح", Toast.LENGTH_SHORT).show() }
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B2.dp(ctx, 3) })
        }

        col.addView(B2.note(ctx, "القارئ هو قارئ المصحف الموجود في التطبيق — نفس الصفحات ونفس الخط. الخطة إنت اللي بتحددها، والشاشة بتحفظها بالتاريخ."))
    }

    private fun saveToday(d: LocalDate, juz: List<Int>) {
        val ex = DK.rows(ctx0, "night").firstOrNull { it.optString("d") == d.toString() }
        val j = juz.distinct().sorted().joinToString(",")
        if (ex == null) DK.addRow(ctx0, "night", org.json.JSONObject().put("d", d.toString()).put("juz", j).put("done", false))
        else DK.updateRow(ctx0, "night", ex.optString("id")) { it.put("juz", j) }
    }
}
