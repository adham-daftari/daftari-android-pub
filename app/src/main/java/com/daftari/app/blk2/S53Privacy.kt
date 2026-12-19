package com.daftari.app.blk2

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment

/** 53 — الخصوصية: أربع كروت سياسة، أذونات، وروابط. */
class S53Privacy : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "الخصوصية", "آخر تحديث للسياسة")
        val col = sc.col

        col.addView(block(ctx, "مفيش حاجة بتخرج من جهازك",
            "كل حاجة بتتكتبها أو بتقراها في دفتري بتتخزن على الجهاز نفسه. مفيش حساب، ومفيش سيرفر بيستقبل بياناتك، ومفيش تحليلات ولا تتبّع.", null))
        col.addView(block(ctx, null, null, listOf(
            "مفيش تسجيل ولا حساب ولا بريد إلكتروني.",
            "مفيش إعلانات ولا أدوات تتبّع.",
            "مفيش رفع لأي سيرفر ولا نسخ سحابي.",
            "مفيش مشاركة مع أي طرف تالت.")))
        col.addView(block(ctx, "اللي بيتخزن على جهازك", null, listOf(
            "الأذكار اللي واظبت عليها وعدّاد التسبيح.",
            "مواضع الحفظ وعلامات الورد.",
            "النسخ الاحتياطية المحفوظة عندك.")))
        col.addView(block(ctx, "التصدير والحذف",
            "تقدر تصدّر كل بياناتك في ملف واحد، وتمسحها كلها في أي وقت، من غير ما تسأل حد.", null))

        col.addView(B2.section(ctx, "الأذونات"))
        col.addView(B2.row(ctx, GlyphKind.BELL, "الإشعارات", "للأذان والتذكير بالورد", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.PIN, "الموقع", "لحساب المواقيت والقبلة", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.MIC, "الميكروفون", "للتسجيل في التلاوة بس", chevron = true))

        col.addView(B2.section(ctx, "اقرأ كمان"))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "المصادر والمراجعون", chevron = true))
        col.addView(B2.row(ctx, GlyphKind.FILE, "التراخيص", chevron = true))
        col.addView(B2.note(ctx, "أي إذن بتقدر تلغيه من إعدادات النظام، والتطبيق يفضل شغال."))
        return sc.root
    }

    private fun block(ctx: android.content.Context, title: String?, body: String?, bullets: List<String>?): View {
        val card = B2.card(ctx, 12, 12, 14)
        if (!title.isNullOrBlank()) card.addView(B2.t(ctx, title, 13f, B2.INK, bold = true))
        if (!body.isNullOrBlank()) card.addView(B2.t(ctx, body, 12f, B2.INK).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        bullets?.forEach { b ->
            card.addView(B2.t(ctx, "•  " + b, 12f, B2.INK).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 3)
                }
            })
        }
        return card
    }
}
