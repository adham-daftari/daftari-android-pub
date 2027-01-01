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
 * ITM-0040 — الفقه الميسّر.
 *
 * **اللي اتعمل:** فهرس كتب الفقه اللي البند نفسه بيسمّيها، وكل كتاب بيقرا مداخله من
 * `library2/fiqh-easy.json` بمصدره، وقسم **مقارنة المذاهب الأربعة** جاهز كجدول بأربعة أعمدة
 * بيتملّى من نفس الملف (الوسم = اسم المذهب)، وحارس الاعتماد شغال على كل مدخل.
 *
 * **اللي مش هنا:** أي نص فقهي. ما كتبتش مسألة واحدة من عندي — لا في الطهارة ولا في المعاملات
 * ولا في الميراث. المداخل بتنزل من المسار الديني المتخصص بمصدرها ودرجتها.
 */
class PrayFiqhEasy : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var open = -1

    private val books = listOf(
        "الطهارة", "الصلاة", "الزكاة", "الصيام", "الحج", "المعاملات", "النكاح والطلاق",
        "الأطعمة والأشربة", "الأيمان والنذور", "الجنائز", "الميراث"
    )
    private val madhhabs = listOf("الحنفي", "المالكي", "الشافعي", "الحنبلي")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "الفقه الميسّر", "فهرس الكتب ومقارنة المذاهب")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "الفقه الميسّر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "فهرس الكتب ومقارنة المذاهب", 11f, B2.SUB, center = true))

        Content.countRow(ctx, col, Content.audit(ctx, "fiqh-easy"), "الفقه الميسّر")

        col.addView(B2.section(ctx, "الكتب", onDark = true))
        for ((idx, b) in books.withIndex()) {
            val entries = Content.ofTag(ctx, "fiqh-easy", b)
            val isOpen = idx == open
            val row = B2.row(ctx, GlyphKind.BOOK, b,
                if (entries.isEmpty()) "محتاج مصدر" else PK.n(ctx, entries.size) + " مسألة معتمدة",
                chip = if (entries.isEmpty()) "ناقص" else "معتمد", chipDark = entries.isNotEmpty())
            row.setOnClickListener { open = if (isOpen) -1 else idx; build() }
            col.addView(row)
            if (isOpen) {
                if (entries.isEmpty()) Content.empty(ctx, col, "كتاب «" + b + "»", "fiqh-easy")
                else for (e in entries) Content.card(ctx, col, e)
            }
        }

        col.addView(B2.section(ctx, "مقارنة المذاهب الأربعة", onDark = true))
        val mCard = B2.card(ctx, 12, 10, 14)
        col.addView(mCard)
        val rows = Content.visible(ctx, "fiqh-easy").filter { e -> madhhabs.any { e.tags.contains(it) } }
        if (rows.isEmpty()) {
            mCard.addView(B2.t(ctx, "مفيش مسائل مقارنة معتمدة بعد", 12f, B2.GOLD_ON_DARK, bold = true))
            mCard.addView(B2.t(ctx, "الجدول جاهز بأربعة أعمدة: " + madhhabs.joinToString(" · ") + ". كل صف بيتقرا من مدخل معتمد وسومه فيها اسم المذهب.", 11f, B2.MUTED).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
            mCard.addView(B2.t(ctx, "المحتوى لم يُوثَّق بعد", 11f, B2.GOLD_ON_DARK, bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
        } else {
            PK.tableHead(ctx, mCard, listOf("المسألة") + madhhabs)
            for (e in rows) {
                PK.tableRow(ctx, mCard, listOf(e.title) + madhhabs.map { m -> if (e.tags.contains(m)) "✓" else "—" })
            }
        }

        col.addView(B2.note(ctx, "المقارنة هنا بين المذاهب الأربعة كما ترد في المصادر المعتمدة، مش ترجيح من التطبيق. والمدخل اللي بلا مصدر ما بيظهرش خالص."))
    }
}
