package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0288 — أبواب الفقه الكاملة (15 بابًا).
 *
 * **اللي اتعمل:** فهرس الأبواب الخمسة عشر اللي البند نفسه بيسمّيها، بحث في العناوين
 * (بزرار «دوّر» عشان الكتابة ما تضيعش مع إعادة الرسم)، وكل باب بيقرا مداخله من
 * `library2/fiqh-bab.json` بمصدره عبر [Content]، وحارس الاعتماد.
 *
 * **اللي مش هنا:** نصوص الأبواب. خمسة عشر بابًا من الطهارة للميراث مش حاجة تتكتب من الذاكرة —
 * محتاجة مصادرها. الشاشة بتبني الفهرس والمكان، والمحتوى ينزل JSON.
 */
class PrayFiqhBab : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var query = ""
    private var input = ""

    private val bab = listOf(
        "الطهارة", "الصلاة", "الجنائز", "الزكاة", "الصيام", "الاعتكاف", "الحج والعمرة",
        "المعاملات", "النكاح والطلاق", "الأطعمة والذبائح", "الأيمان والنذور", "القضاء والشهادات",
        "الحدود", "الجهاد وأحكامه", "الميراث والوصايا"
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "أبواب الفقه", "15 بابًا، والمصدر مع كل مسألة")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "أبواب الفقه", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "15 بابًا، والمصدر مع كل مسألة", 11f, B2.SUB, center = true))

        val all = Content.visible(ctx, "fiqh-bab")
        Content.countRow(ctx, col, Content.audit(ctx, "fiqh-bab"), "أبواب الفقه")

        val search = EditText(ctx).apply {
            hint = "دوّر في العناوين"
            textSize = 14f
            setText(input)
            gravity = android.view.Gravity.RIGHT
            background = B2.round(ctx, B2.CARD_IN, 10)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sRow = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        sRow.addView(search)
        PK.addW(sRow, B2.button(ctx, "دوّر", primary = false) {
            input = search.text.toString()
            query = input.trim()
            build()
        }, 0.4f, 8)
        col.addView(sRow)

        col.addView(B2.section(ctx, "الأبواب", PK.n(ctx, bab.size), onDark = true))
        for (b in bab) {
            val n = all.count { it.tags.contains(b) }
            col.addView(B2.row(ctx, GlyphKind.BOOK_OPEN, b,
                if (n == 0) "محتاج مصدر" else PK.n(ctx, n) + " مسألة معتمدة",
                chip = if (n == 0) "ناقص" else "معتمد", chipDark = n > 0))
        }

        if (query.isNotBlank()) {
            val shown = all.filter { com.daftari.app.library.SearchText.matches(it.title, query) || it.tags.any { t -> com.daftari.app.library.SearchText.matches(t, query) } }
            col.addView(B2.section(ctx, "نتائج البحث عن «" + query + "»", PK.n(ctx, shown.size)))
            if (shown.isEmpty()) col.addView(B2.note(ctx, "مفيش مسألة معتمدة بالكلمة دي. اللي بلا مصدر ما بيظهرش في البحث."))
            for (e in shown.take(20)) Content.card(ctx, col, e)
        }

        if (all.isEmpty()) Content.empty(ctx, col, "أبواب الفقه", "fiqh-bab")
        col.addView(B2.note(ctx, "البحث بيشتغل على المعتمد بس. الأبواب الخمسة عشر بترتيب البند، والمحتوى بينزل في ملف أبواب الفقه."))
    }
}
