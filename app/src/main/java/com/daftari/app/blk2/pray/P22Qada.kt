package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * PRAY-22 — دفتر الفوائت: عدّاد لكل صلاة، بزيادة ونقصان، والمجموع محسوب.
 *
 * مفيش حكم هنا: الدفتر بيعدّ اللي إنت سجّلته. أسماء الصلوات بس، والأرقام من مخزنك.
 */
class P22Qada : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "الصلوات الفائتة", "اللي فاتك، معدود بوضوح")
        val col = sc.col

        val prayers = listOf("fajr" to "الفجر", "dhuhr" to "الظهر", "asr" to "العصر", "maghrib" to "المغرب", "isha" to "العشاء")
        var total = 0
        for ((key, _) in prayers) total += store.i("qada_" + key, 0)

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.U.digits(total.toString()), 26f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "إجمالي الفوائت المسجّلة", 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "لكل صلاة", onDark = true))
        for ((key, label) in prayers) {
            val n = store.i("qada_" + key, 0)
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 8), B2.dp(ctx, 3), B2.dp(ctx, 8), B2.dp(ctx, 3))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 34)).apply {
                    topMargin = B2.dp(ctx, 4)
                }
            }
            val minus = B2.t(ctx, "−", 16f, B2.INK, bold = true, center = true).apply {
                contentDescription = "إنقاص فائتة $label"
                background = B2.round(ctx, B2.CARD_IN, 9)
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 24), B2.dp(ctx, 24))
                isClickable = true
                setOnClickListener {
                    store.setI("qada_" + key, (store.i("qada_" + key, 0) - 1).coerceAtLeast(0))
                    recreate()
                }
            }
            val plus = B2.t(ctx, "+", 16f, B2.TITLE, bold = true, center = true).apply {
                contentDescription = "إضافة فائتة $label"
                background = B2.round(ctx, B2.NAVY, 9)
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 24), B2.dp(ctx, 24))
                isClickable = true
                setOnClickListener {
                    store.setI("qada_" + key, store.i("qada_" + key, 0) + 1)
                    recreate()
                }
            }
            val texts = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(B2.t(ctx, label, 13f, B2.INK, bold = true))
            texts.addView(B2.t(ctx, if (n == 0) "مفيش" else com.daftari.app.U.digits(n.toString()), 10f, B2.MUTED))
            line.addView(minus)
            line.addView(plus, LinearLayout.LayoutParams(B2.dp(ctx, 24), B2.dp(ctx, 24)).apply { marginStart = B2.dp(ctx, 6) })
            line.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            line.addView(texts)
            col.addView(line)
        }

        col.addView(B2.note(ctx, "الدفتر بيسجّل اللي إنت بتحطه. مفيش حساب تلقائي للفوائت، ومفيش كفارة ولا حكم مرتبط بالعدد."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
