package com.daftari.app.build.dhikr

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.tools.QiblaMath

/**
 * DHIKR-05 — مركز السفر: أذكار وأحكام قصر وجمع وتجهيز وقبلة ومواقيت.
 *
 * **اللي بيشتغل فعلًا:**
 *  - **القبلة** من إحداثيات المكان المختار (`QiblaMath.bearing` + المسافة للكعبة).
 *  - **المواقيت** من محرك الأذان نفسه.
 *  - **أذكار السفر** من حزمة الأذكار المعتمدة بمصدرها (باب السفر/المركب/الدابة) — مش مكتوبة هنا.
 *  - **قائمة التجهيز** يديرها المستخدم (تضيف/تشيل/تعلّم).
 *
 * **أحكام القصر والجمع: `محتاج مصدر`.** مسائل شرعية بشرطها ومسافتها — الشاشة ما بتحكمش فيها،
 * وبتحيلك على إعدادات الأذان لو عايز تغيّر طريقة الحساب في السفر.
 */
class DhikrTravel : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مركز السفر", "قبلة · مواقيت · أذكار · تجهيز")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "مركز السفر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "قبلة · مواقيت · أذكار · تجهيز", 11f, B2.SUB, center = true))

        val q = B2.card(ctx, 12, 12, 14)
        col.addView(q)
        q.addView(B2.t(ctx, "القبلة", 14f, B2.INK, bold = true))
        val bearing = QiblaMath.bearing(prefs.lat, prefs.lon)
        val dist = QiblaMath.distanceKm(prefs.lat, prefs.lon)
        q.addView(B2.t(ctx, DK.n(ctx, Math.round(bearing).toInt()) + "° من الشمال الحقيقي", 24f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        q.addView(B2.t(ctx, "المسافة للكعبة " + DK.n(ctx, Math.round(dist).toInt()) + " كم · " + com.daftari.app.prayer.PrayerEngine.cityLabel(prefs), 11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        q.addView(B2.t(ctx, "لو إنت مسافر، ظبّط المدينة من إعدادات المواقيت الأول — القبلة والمواقيت بتتحسب من نفس الإحداثيات.", 10.5f, B2.MUTED))

        col.addView(B2.section(ctx, "مواقيت اليوم", onDark = true))
        val tCard = B2.card(ctx, 12, 10, 14)
        col.addView(tCard)
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, java.time.LocalDate.now())
        for (p in com.daftari.app.prayer.PrayerEngine.PRAYERS) {
            val d = t[p] ?: continue
            tCard.addView(B2.statRow(ctx, p, com.daftari.app.prayer.PrayerEngine.fmt(prefs, p, d)))
        }

        col.addView(B2.section(ctx, "أذكار السفر", onDark = true))
        val adh = DK.byKeyword(ctx, "السفر", "سفر", "المركب", "الدابة", "الركوب")
        val aCard = B2.card(ctx, 12, 10, 14)
        col.addView(aCard)
        if (adh.isEmpty()) {
            aCard.addView(B2.t(ctx, "مفيش باب سفر مقروء في حزمة الأذكار على الجهاز", 11.5f, B2.MUTED))
        } else {
            for (it in adh.take(6)) {
                aCard.addView(B2.t(ctx, it.text, 15f, B2.INK).apply { typeface = B2.meem(ctx); setLineSpacing(0f, 1.6f) })
                aCard.addView(B2.t(ctx, DK.sourceLine(it), 10f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, B2.dp(ctx, 8)) })
            }
            if (adh.size > 6) aCard.addView(B2.t(ctx, "معروض " + DK.n(ctx, 6) + " من " + DK.n(ctx, adh.size), 10.5f, B2.MUTED))
        }

        col.addView(B2.section(ctx, "قائمة التجهيز"))
        val items = DK.rows(ctx, "pack")
        val pCard = B2.card(ctx, 12, 8, 14)
        col.addView(pCard)
        if (items.isEmpty()) {
            pCard.addView(B2.t(ctx, "القائمة فاضية — ضيف اللي بتنساه عادةً (شاحن، دواء، نسخة من الأوراق).", 11.5f, B2.MUTED))
        }
        for (r in items) {
            val done = r.optBoolean("done", false)
            val row = B2.row(ctx, GlyphKind.CHECK, r.optString("t"), if (done) "اتجهّز" else "", chip = if (done) "✓" else "", chipDark = done)
            row.setOnClickListener {
                DK.updateRow(ctx, "pack", r.optString("id")) { it.put("done", !done) }
                build()
            }
            row.setOnLongClickListener { DK.dropRow(ctx, "pack", r.optString("id")); build(); true }
            pCard.addView(row)
        }
        pCard.addView(B2.button(ctx, "ضيف للتجهيز", primary = false) { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "أحكام القصر والجمع"))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        rCard.addView(B2.t(ctx, "محتاج مصدر", 13f, B2.GOLD_INK, bold = true))
        rCard.addView(B2.t(ctx, "شروط القصر والجمع (مسافة السفر، مدة الإقامة، الجمع تقديمًا وتأخيرًا) مسائل شرعية بشرطها. الشاشة ما بتفتيش فيها، وما بتكتبش حكمًا من عندها.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        rCard.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, B2.GOLD_INK, bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        col.addView(B2.note(ctx, "القبلة والمواقيت محسوبة على الجهاز من إحداثيات المدينة المختارة. الأذكار من الحزمة المعتمدة بمصدرها."))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = "حاجة في التجهيز"; textSize = 15f }
        box.addView(f)
        com.daftari.app.ui.design.Dlg.build(ctx).setTitle("تجهيز").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val v = f.text.toString().trim()
                if (v.isBlank()) { Toast.makeText(ctx, "اكتب حاجة", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DK.addRow(ctx, "pack", org.json.JSONObject().put("t", v).put("done", false))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
