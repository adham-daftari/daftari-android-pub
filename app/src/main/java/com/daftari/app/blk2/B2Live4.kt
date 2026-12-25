package com.daftari.app.blk2

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import org.json.JSONObject
import java.time.LocalDate

/** ٤١ — الإشارات والآيات (مخزن + تبويبات بتفلتر + مشاركة) */
class S41Live : Fragment() {
    private var tab = 0
    private val tabs = listOf("الكل", "آيات", "أحاديث", "فوائد", "ملاحظات")

    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "الإشارات والآيات")
        val col = sc.col
        val st = L.store(ctx, "s41_signs")
        val all = st.list().sortedByDescending { it.optString("date") }
        val filtered = if (tab == 0) all else all.filter { it.optString("kind") == tabs[tab] }

        col.addView(B2.tabbar(ctx, tabs, tab))
        col.addView(B2.section(ctx, "إشاراتك", Ar.ratio(filtered.size, all.size, onDark = true)))

        val addSign: () -> Unit = {
            L.ask(ctx, "إشارة جديدة", listOf("النوع (آيات/أحاديث/فوائد/ملاحظات)" to "آيات", "الموضع (سورة:آية)" to "", "النص" to "")) { v ->
                if (v[2].isNotBlank()) {
                    val kind = tabs.drop(1).firstOrNull { it == v[0].trim() } ?: "ملاحظات"
                    st.add(JSONObject().put("kind", kind).put("ref", v[1]).put("text", v[2])
                        .put("date", Ar.date(LocalDate.now())))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }
        }
        if (filtered.isEmpty()) {
            col.addView(B2.emptyState(ctx, GlyphKind.BOOKMARK, "مفيش إشارات هنا",
                if (all.isEmpty()) "احفظ أول إشارة (آية/حديث/فائدة)" else "مفيش إشارة في التبويب ده", "إضافة +", onAction = addSign))
        }
        filtered.forEach { o ->
            val card = B2.card(ctx, 12, 12, 14)
            card.addView(B2.t(ctx, o.optString("kind") + " · " + o.optString("ref"), 10.5f, B2.MUTED))
            card.addView(B2.quran(ctx, o.optString("text"), 15f))
            val acts = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2)
            }
            acts.addView(B2.button(ctx, "مشاركة", primary = false) {
                try {
                    val i2 = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, o.optString("text") + "\n— " + o.optString("ref"))
                    ctx.startActivity(Intent.createChooser(i2, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Throwable) { L.say(ctx, "تعذّر", "مفيش تطبيق مشاركة.") }
            }, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B2.button(ctx, "حذف", primary = false) {
                L.confirm(ctx, "تحذف الإشارة؟") {
                    st.remove(o.optString("id"))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }, android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B2.dp(ctx, 8) })
            card.addView(acts)
            col.addView(card)
        }
        if (filtered.isNotEmpty()) col.addView(B2.button(ctx, "إضافة إشارة +", onClick = addSign))
        col.addView(B2.note(ctx, "إشاراتك محفوظة على الجهاز · التبويبات بتفلتر من المخزن"))
        return sc.root
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val root = render(this)
        return root
    }
}
