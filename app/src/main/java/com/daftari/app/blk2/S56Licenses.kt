package com.daftari.app.blk2

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** 56 — التراخيص: الخطوط برخصها، نصوص التراخيص، وحالة الاستخدام. */
class S56Licenses : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "تراخيص الخطوط والمكتبات", "الخطوط والمكتبات المفتوحة المصدر")
        val col = sc.col

        val open = B2.card(ctx, 12, 12, 14)
        open.addView(B2.t(ctx, "مفتوح المصدر", 13f, B2.INK, bold = true))
        open.addView(B2.t(ctx, "دفتري بيعتمد على خطوط مفتوحة المصدر، وكل خط بترخيصه المكتوب. نصوص التراخيص بتتضمن مع التطبيق وبتتقري من غير نت.", 12f, B2.INK).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(open)

        col.addView(B2.section(ctx, "الخطوط", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.FONT, "Cairo", "The Cairo Project Authors · 2009", chip = "OFL 1.1"))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "Amiri", "The Amiri Project Authors · 2010–2022", chip = "OFL 1.1"))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "Amiri Quran", "The Amiri Quran Project Authors · 2010–2022", chip = "OFL 1.1"))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "KFGQPC Hafs", "مجمع الملك فهد لطباعة المصحف", chip = "رخصة KFGQPC"))

        col.addView(B2.section(ctx, "نصوص التراخيص", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.FILE, "رخصة الخطوط · OFL 1.1", chevron = true))
        // صفّين اتشالوا: `assets/licenses/` فيه `Amiri-OFL-1.002.txt` و`Cairo-OFL.txt` بس.
        // صف «رخصة KFGQPC Hafs خط» و«إشعارات المكتبات» مالهمش ملف — وصف بلا نص ترخيص
        // وعد بلا مخرج، ونفس قاعدة صف الحجم: اللي ملوش مصدر ميتعرضش كإنه موجود.

        col.addView(B2.section(ctx, "الاستخدام", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.CHECK, "خطوط · OFL · التعديل والتوزيع", value = "مسموح"))
        col.addView(B2.row(ctx, GlyphKind.SHARE, "خطوط · OFL · تغيير الاسم بعد التعديل", value = "ممنوع"))
        col.addView(B2.row(ctx, GlyphKind.CHECK, "KFGQPC Hafs · التوزيع مع الرخصة", value = "مسموح"))
        col.addView(B2.row(ctx, GlyphKind.SHARE, "KFGQPC Hafs · التعديل", value = "ممنوع"))
        col.addView(B2.note(ctx, "رخصة KFGQPC: التوزيع مع الرخصة مسموح، والتعديل ممنوع. OFL: تعديل وتوزيع مسموح بشرط ما يتغيّرش اسم الخط."))
        return sc.root
    }
}
