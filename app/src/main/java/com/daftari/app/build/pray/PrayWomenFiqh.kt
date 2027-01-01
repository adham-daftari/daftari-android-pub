package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0311 — فقه المرأة، وفقه الأقليات المسلمة في بلاد الغرب.
 *
 * **اللي اتعمل:** قسمان بأبوابهما المسمّاة في البند، وكل باب بيقرا مداخله من
 * `library2/women-minorities.json` بمصدره (بما فيها **قرارات المجامع** كحقل مصدر)،
 * وحارس اعتماد، وإشارة صريحة إن المحتوى لسه ما وصلش.
 *
 * **اللي مش هنا:** أي مسألة. فقه المرأة (الحيض والنفاس والرضاع والحجاب والنكاح) وفقه الأقليات
 * (العمل والمدرسة والمطعم والصلاة في الأماكن العامة) مسائل حساسة بتفاصيلها، ومحتاجة مصادرها
 * وقرارات المجامع بنصها. الشاشة بتبني المكان، ما بتفتيش.
 */
class PrayWomenFiqh : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var open = ""

    private val women = listOf("الطهارة والحيض", "النفاس", "الصلاة والصيام", "الحجاب واللباس", "النكاح", "الرضاع", "العدة")
    private val minority = listOf("الصلاة في العمل", "الصلاة في المدرسة", "المطعم والطعام", "الأماكن العامة", "الجُمَع والمساجد", "العبادات في السفر")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "فقه المرأة والأقليات", "أبواب موثّقة، ومصدرها معاها")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "فقه المرأة والأقليات", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "أبواب موثّقة، ومصدرها معاها", 11f, B2.SUB, center = true))

        Content.countRow(ctx, col, Content.audit(ctx, "women-minorities"), "فقه المرأة والأقليات")

        fun group(title: String, items: List<String>) {
            col.addView(B2.section(ctx, title, onDark = true))
            for (b in items) {
                val entries = Content.ofTag(ctx, "women-minorities", b)
                val isOpen = open == b
                val row = B2.row(ctx, GlyphKind.BOOK, b,
                    if (entries.isEmpty()) "محتاج مصدر" else PK.n(ctx, entries.size) + " مسألة معتمدة",
                    chip = if (entries.isEmpty()) "ناقص" else "معتمد", chipDark = entries.isNotEmpty())
                row.setOnClickListener { open = if (isOpen) "" else b; build() }
                col.addView(row)
                if (isOpen) {
                    if (entries.isEmpty()) Content.empty(ctx, col, "باب «" + b + "»", "women-minorities")
                    else for (e in entries) Content.card(ctx, col, e)
                }
            }
        }

        group("فقه المرأة", women)
        group("فقه الأقليات المسلمة", minority)

        col.addView(B2.section(ctx, "قرارات المجامع", onDark = true))
        val cCard = B2.card(ctx, 12, 12, 14)
        col.addView(cCard)
        cCard.addView(B2.t(ctx, "محتاج مصدر", 13f, B2.GOLD_ON_DARK, bold = true))
        cCard.addView(B2.t(ctx, "قرارات المجامع الفقهية بتنزل كمدخلات مصدرها «قرار مجمع … رقم …» — ما كتبتش قرارًا ولا نسبته لجهة. المدخل اللي مصدره قرار مجمع بيظهر بنص مصدره زي أي مدخل تاني.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        cCard.addView(B2.t(ctx, "المحتوى لم يُوثَّق بعد", 11f, B2.GOLD_ON_DARK, bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        col.addView(B2.note(ctx, "أبواب هذه الفقه حساسة (حيض ونكاح وعبادات في بلاد غير مسلمة)، فحارس الاعتماد هنا بيمنع أي مدخل بلا مصدر من الظهور، حتى لو النص مكتوب."))
    }
}
