package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * ITM-0294 — 365 حلقة سيرة وسير أنبياء وصحابة، حلقة لكل يوم بترتيب ثابت.
 *
 * **اللي اتعمل:** محرّك الدوران اليومي: حلقة اليوم = ترتيب يوم السنة (1–365) في الجدول،
 * فكل يوم حلقة مختلفة وبنفس الترتيب لكل المستخدمين، وبيتحفظ «قريتها» لكل يوم، وبتشوف
 * الأيام اللي فاتت والجايّة، ومحتوى الحلقة بيتقرا من `library2/seerah-365.json` بمصدره.
 *
 * **اللي مش هنا:** الـ365 حلقة نفسها. ده محتوى تاريخي محتاج مصادر — ما كتبتش حلقة واحدة
 * من عندي. واللي متاح فعلًا في التطبيق هو مكتبة السيرة الموجودة، والشاشة بتوصلك بيها.
 */
class PraySeerah : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var dayOffset = 0

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "حلقة اليوم", "سيرة وسير أنبياء وصحابة — 365 حلقة")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "حلقة اليوم", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "سيرة وسير أنبياء وصحابة — 365 حلقة", 11f, B2.SUB, center = true))

        val all = Content.visible(ctx, "seerah-365")
        Content.countRow(ctx, col, Content.audit(ctx, "seerah-365"), "حلقات السيرة")

        val d = LocalDate.now().plusDays(dayOffset.toLong())
        val idx = d.dayOfYear
        // الفهرس في `PK.episodeIndex` — دالة نقية.
        val episode = PrayMath.episodeIndex(d.dayOfYear, all.size)?.let { all.getOrNull(it) }

        val nav = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        PK.addW(nav, B2.button(ctx, "السابق", primary = false) { dayOffset -= 1; build() }, 1f, 0)
        PK.addW(nav, B2.button(ctx, if (dayOffset == 0) "النهارده" else "للنهارده", primary = false) { dayOffset = 0; build() }, 1f, 6)
        PK.addW(nav, B2.button(ctx, "التالي", primary = false) { dayOffset += 1; build() }, 1f, 6)
        col.addView(nav)

        col.addView(B2.section(ctx, "حلقة " + com.daftari.app.U.gregorian(d, com.daftari.app.data.Prefs(ctx).arabicDigits),
            "الترتيب " + PK.n(ctx, idx) + " من 365"))

        if (episode == null) {
            Content.empty(ctx, col, "حلقة اليوم رقم " + PK.n(ctx, idx), "seerah-365")
            val alt = B2.card(ctx, 12, 12, 14)
            col.addView(alt)
            alt.addView(B2.t(ctx, "المتاح دلوقتي: مكتبة السيرة", 13f, B2.INK, bold = true))
            alt.addView(B2.t(ctx, "التطبيق فيه شاشة «مكتبة السيرة» فيها مادة موجودة بالفعل. الشاشة دي بتوصلك بيها لحد ما حلقات الـ365 تنزل بمصادرها.", 11f, B2.MUTED).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
            alt.addView(B2.button(ctx, "افتح مكتبة السيرة", primary = false) {
                val f = com.daftari.app.ui.doors.Routes.open("K20Seerah")
                if (f != null) try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            })
        } else {
            Content.card(ctx, col, episode)
            val done = PK.rows(ctx, "seerah").any { it.optString("d") == d.toString() }
            col.addView(B2.button(ctx, if (done) "✓ قريتها" else "علّم إنك قريتها", primary = !done) {
                val ex = PK.rows(ctx, "seerah").firstOrNull { it.optString("d") == d.toString() }
                if (ex == null) PK.addRow(ctx, "seerah", org.json.JSONObject().put("d", d.toString()).put("i", idx))
                else PK.dropRow(ctx, "seerah", ex.optString("id"))
                build()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 10)
                }
            })
        }

        col.addView(B2.section(ctx, "تقدّمك"))
        val pCard = B2.card(ctx, 12, 10, 14)
        col.addView(pCard)
        val read = PK.rows(ctx, "seerah").size
        pCard.addView(B2.statRow(ctx, "حلقات علّمتها", PK.n(ctx, read), big = true))
        pCard.addView(B2.progress(ctx, read / 365f, 6))
        for (r in PK.rows(ctx, "seerah").takeLast(5).reversed()) {
            pCard.addView(B2.row(ctx, GlyphKind.CHECK, r.optString("d"), "الترتيب " + r.optString("i")))
        }

        col.addView(B2.note(ctx, "الترتيب ثابت: الحلقة = ترتيب يوم السنة، فكل يوم حلقة مختلفة وبترتيب واحد لكل الناس. المحتوى بينزل في ملف السيرة اليومية بمصادره."))
    }
}
