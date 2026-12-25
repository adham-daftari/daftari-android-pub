package com.daftari.app.blk2.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * S151Stability — وضع الثبات.
 *
 * الوضع مش مفتاح وخلاص: الشاشة بتعرض **كل تغيير** بقيَمه من `Modes` (محسوبة فعلًا للرمادي
 * والتباين)، وبتقول إيه اللي محتاج صلاحية أو ربط.
 */
class S151Stability : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = SysStore(ctx)
        val mode = Modes.byId(B2.CARD, B2.INK, "stability")
        val sc = B2.screen(ctx, "وضع الثبات", mode?.summary)
        val col = sc.col

        if (mode == null) {
            col.addView(B2.note(ctx, "الوضع مش معرّف."))
            return sc.root
        }

        val on = store.b("mode_stability", false)
        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (on) "مفعّل" else "مقفول", 18f, B2.INK, bold = true, center = true).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(mode.changes.size.toLong(), "تغيير واحد", "تغييران", "تغييرات", "تغييرًا", com.daftari.app.U.arabicMode), 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.row(ctx, GlyphKind.TARGET, "تفعيل الوضع", toggle = on, onClick = {
            store.setB("mode_stability", !on)
            recreate()
        }))

        col.addView(B2.section(ctx, "اللي بيتغيّر", onDark = true))
        for (ch in mode.changes) {
            val line = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 4) }
            }
            line.addView(B2.t(ctx, ch.what, 12.5f, B2.INK, bold = true))
            line.addView(B2.t(ctx, ch.from + "  ←  " + ch.to, 10.5f, B2.MUTED))
            col.addView(line)
        }

        if (mode.needs != null) col.addView(B2.note(ctx, mode.needs!!))
        col.addView(B2.note(ctx, "الوضع بيتحفظ كاختيار. تطبيقه على الشاشات محتاج قراءة من الثيم — بره نطاق الوحدة."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
