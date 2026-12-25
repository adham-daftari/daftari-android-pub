package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * FAMILY-28 — حاسبة النسب.
 *
 * **اللي بتحسبه فعلًا:** مسار القرابة من «أنا» خطوة خطوة (أب/أم/ابن/بنت/أخ/أخت/زوج/زوجة)
 * وبتكوّن الوصف المركّب: «أب الأم»، «ابن الأخ»… الحساب حقيقي، والمسار من اختيارك إنت.
 *
 * **اللي مش بتقوله:** هل الشخص ده محرم ولا لأ، ولا نصيبه في الميراث، ولا حكم الصلة.
 * كل دول أحكام شرعية ومحتاجين مصدر — بيظهروا بلاسهولهدر «محتاج مصدر».
 */
class F28Kinship : Fragment() {

    private val steps = listOf("أب", "أم", "ابن", "بنت", "أخ", "أخت", "زوج", "زوجة")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val path = store.list("kin_path")
        val sc = B2.screen(ctx, "حاسبة النسب", "المسار منك للشخص")
        val col = sc.col

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (path.isEmpty()) "أنا" else "أنا ← " + path.joinToString(" ← "), 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, if (path.isEmpty()) "اختار خطوة من تحت" else com.daftari.app.ArCount.count(path.size.toLong(), "خطوة واحدة", "خطوتان", "خطوات", "خطوة", com.daftari.app.U.arabicMode) + " · " + labelOf(path),
            11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "أضف خطوة", onDark = true))
        for (st in steps) {
            col.addView(B2.row(ctx, GlyphKind.USER, st, chevron = true, onClick = {
                store.addToList("kin_path", st)
                recreate()
            }))
        }

        col.addView(B2.button(ctx, "امسح المسار", primary = false).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
            setOnClickListener {
                store.saveList("kin_path", emptyList())
                recreate()
            }
        })

        col.addView(B2.section(ctx, "الحكم"))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "الحاسبة بتبني وصف القرابة بس. التحريم والميراث وحقوق الصلة أحكام محتاجة مصادرها، ومش موجودة في الوحدة دي."))
        return sc.root
    }

    /** وصف مركّب من خطواتك — تركيبة نصية، مش فتوى. */
    private fun labelOf(path: List<String>): String = path.joinToString(" ال")

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
