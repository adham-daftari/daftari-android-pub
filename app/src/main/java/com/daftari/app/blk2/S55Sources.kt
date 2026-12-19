package com.daftari.app.blk2

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** 55 — المصادر: منهج التوثيق، ملخص الأرقام، وقائمة المصادر المشحونة. */
class S55Sources : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "المصادر")
        val col = sc.col

        val method = B2.card(ctx, 12, 12, 14)
        method.addView(B2.t(ctx, "منهج التوثيق", 13f, B2.INK, bold = true))
        method.addView(B2.t(ctx, "كل نص ديني في التطبيق مربوط بكتابه وبابه ورقمه، ومفيش نص مكتوب من غير مصدر. التخريج لسه مش مكتوب، وحالته ظاهرة في شاشة التغطية.", 12f, B2.INK).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(method)

        val summary = B2.card(ctx, 12, 12, 14)
        summary.addView(B2.t(ctx, "ملخص", 13f, B2.INK, bold = true))
        // الأرقام بتتقرا من البيانات (خريطة الصفحات وأسماء السور)، مش مكتوبة بالإيد.
        val suraCount = com.daftari.app.quran.QuranDb.SURA_NAMES.size
        val pageCount = try { com.daftari.app.library.PageMap.starts(ctx).size } catch (e: Throwable) { 0 }
        val juzCount = if (pageCount > 0) try { com.daftari.app.library.PageMap.labeledJuz(ctx, pageCount) } catch (e: Throwable) { 0 } else 0
        summary.addView(B2.statRow(ctx, "سور القرآن", com.daftari.app.U.digits(suraCount.toString())))
        summary.addView(B2.statRow(ctx, "أجزاء القرآن", com.daftari.app.U.digits(juzCount.toString())))
        summary.addView(B2.statRow(ctx, "صفحات المصحف", com.daftari.app.U.digits(pageCount.toString())))
        col.addView(summary)

        col.addView(B2.section(ctx, "المصادر"))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "القرآن الكريم", "متن · رواية حفص عن عاصم", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "صحيح البخاري", "متن حديث", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "صحيح مسلم", "متن حديث", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "تفسير ابن كثير", "تفسير", chevron = true))
        col.addView(B2.note(ctx, "المصادر دي هي اللي التطبيق بيشحنها."))
        return sc.root
    }
}
