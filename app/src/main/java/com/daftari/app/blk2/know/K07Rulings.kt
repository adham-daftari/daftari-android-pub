package com.daftari.app.blk2.know

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.Ar
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * KNOW-07 — نظام عرض الأقوال الفقهية بالمذهب والدليل والخلاف.
 *
 * المحرك حقيقي: بيقرا مسائل من بيانات (مذهب + موقف + أدلة)، وبيحسب الخلاف من المواقف نفسها
 * (مش حقل يكتبه المحرر)، وبيفلتر بمذهب واحد أو كل المذاهب.
 *
 * **المحتوى مش موجود:** مفيش مسألة واحدة مكتوبة هنا. لحد ما جدول المذاهب الأربعة يوصل من
 * المراجع، الشاشة بتعرض «محتاج مصدر» + شرح الشكل اللي المحرك بيستقبله.
 */
class K07Rulings : Fragment() {

    private val schools = listOf("الحنفي", "المالكي", "الشافعي", "الحنبلي")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = KStore(ctx)
        val all = RulingParser.parse(store.s("rulings", ""))
        val filter = store.s("ruling_filter", "")
        val shown = if (filter.isBlank()) all else all.filter { it.positionOf(filter) != null }

        val sc = B2.screen(ctx, "الأقوال الفقهية", "مذهب · دليل · خلاف")
        val col = sc.col

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, Ar.n(all.size) + " مسألة محمّلة", 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        val differ = all.count { it.differs }
        card.addView(B2.t(ctx,
            if (all.isEmpty()) "مفيش مسائل — البيانات محتاجة المراجع"
            else differ.toString() + " فيها خلاف بين المذاهب · " + (all.size - differ) + " متفق عليها",
            11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "الفلاتر", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "كل المذاهب", if (filter.isBlank()) "المختار" else null, chevron = true,
            onClick = { store.set("ruling_filter", ""); recreate() }))
        for (school in schools) {
            val n = all.count { it.positionOf(school) != null }
            col.addView(B2.row(ctx, GlyphKind.TARGET, school, Ar.n(n) + " مسألة", chevron = true,
                onClick = { store.set("ruling_filter", school); recreate() }))
        }

        col.addView(B2.section(ctx, "المسائل", onDark = true))
        if (shown.isEmpty()) {
            col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            col.addView(B2.note(ctx, "المحرك جاهز لجدول المذاهب الأربعة: كل مسألة = سؤال + موقف لكل مذهب + أدلته (نوع الدليل ومرجعه ونصه). الخلاف بيتحسب من المواقف، فمش محتاج حقل زيادة."))
        }
        for (st in shown.take(6)) col.addView(statementCard(ctx, st))

        col.addView(B2.section(ctx, "شكل البيانات"))
        col.addView(B2.t(ctx,
            "statements[] → id · topic · question · positions[] · schools_covered · schools_absent[] · agreement_wording\n" +
            "positions[] → school · position · evidence[]\n" +
            "evidence[] → kind (آية/حديث/إجماع/قياس) · ref · text",
            10.5f, B2.MUTED).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            setLineSpacing(0f, 1.5f)
        })
        return sc.root
    }

    /** كارت مسألة: السؤال، شارة «خلاف/اتفاق» محسوبة، وموقف كل مذهب بأدلته. */
    private fun statementCard(ctx: android.content.Context, st: Statement): View {
        val card = B2.card(ctx, 12, 12, 14)
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(B2.chipView(ctx, if (st.differs) "خلاف · " + st.distinctPositions + " مواقف" else "متفق عليه", dark = st.differs))
        head.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        if (st.topic.isNotBlank()) head.addView(B2.t(ctx, st.topic, 10f, B2.MUTED))
        card.addView(head)
        // تغطية المذاهب: العدد كما أعلنه المدقق، والغايب بالاسم.
        val coverage = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = B2.dp(ctx, 6) }
        }
        coverage.addView(B2.chipView(ctx, st.coveredLabel, dark = st.absent.isNotEmpty()))
        if (st.absent.isNotEmpty()) coverage.addView(B2.t(ctx, "الغايب: " + st.absent.joinToString("، "), 10f, B2.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = B2.dp(ctx, 8) }
        })
        card.addView(coverage)
        // صياغة الاتفاق من المدقق — تُعرض كما هي، مفيش إعادة صياغة.
        if (st.agreementWording.isNotBlank()) card.addView(B2.t(ctx, st.agreementWording, 11f, B2.MUTED).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = B2.dp(ctx, 6) }
        })
        card.addView(B2.t(ctx, st.question, 12.5f, B2.INK, bold = true).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 6)
            }
        })
        for (p in st.positions) {
            card.addView(View(ctx).apply {
                setBackgroundColor(B2.DIV)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 1)).apply {
                    topMargin = B2.dp(ctx, 8); bottomMargin = B2.dp(ctx, 6)
                }
            })
            // ٢٤ ديسمبر ٢٠٢٦ — اسم المذهب ده نص على كارت كريمي: الذهبي الزينة مش لون قراءة.
            card.addView(B2.t(ctx, p.school, 11.5f, B2.GOLD_INK, bold = true))
            card.addView(B2.t(ctx, p.text, 11.5f, B2.INK).apply { setLineSpacing(0f, 1.45f) })
            for (e in p.evidence) {
                card.addView(B2.t(ctx, "دليل · " + e.kind + (if (e.ref.isNotBlank()) " — " + e.ref else ""), 10f, B2.MUTED).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 3)
                    }
                })
                if (e.text.isNotBlank()) card.addView(B2.t(ctx, e.text, 11f, B2.INK).apply { setLineSpacing(0f, 1.4f) })
            }
        }
        return card
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
