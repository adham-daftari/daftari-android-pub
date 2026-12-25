package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * FAMILY-09 — تحسين تجربة كبار السن والأطفال: مقاسات وتباين ولمس أوضح.
 * الاختيارات بتتحفظ، والمقاس المعروض محسوب من الاختيار. التطبيق على الشاشات محتاج الثيم.
 */
class F09Accessibility : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val sc = B2.screen(ctx, "سهولة الاستخدام", "لكبار السن والأطفال")
        val col = sc.col

        val scale = store.i("a11y_font", 100)
        col.addView(B2.section(ctx, "حجم الخط", onDark = true))
        for (pct in listOf(100, 125, 140)) {
            col.addView(B2.row(ctx, GlyphKind.FONT, com.daftari.app.U.digits(pct.toString()) + "٪",
                if (pct == scale) "المختار · " + (pct - 100) + "٪ أكبر من الأساس" else null, chevron = true,
                onClick = {
                    store.setI("a11y_font", pct)
                    // ١٥ ديسمبر ٢٠٢٦: المفتاح ده كان بيتحفظ ومحدش بيقراه. الميكانيزم الحقيقي
                    // موجود أصلًا: MainActivity.attachBaseContext بيقرا font_pct ويحطه في
                    // cfg.fontScale قبل بناء أي شاشة، فنكتبه هنا كمان ونعيد تشغيل الأكتيفيتي.
                    com.daftari.app.tools.T.sp(ctx).edit().putInt("font_pct", pct).apply()
                    recreate()
                    try { activity?.recreate() } catch (e: Throwable) {}
                }))
        }

        col.addView(B2.section(ctx, "الوضوح", onDark = true))
        // التلات مفاتيح دول كانوا بيتحفظوا ومحدش بيقراهم في التطبيق كله:
        // `grep "a11y_contrast"|"a11y_touch"|"a11y_haptic"` → الكاتب هنا بس، صفر قارئ.
        // مفتاح بيتحفظ ومش بيتقرا بيكسب ثقة كدابة، فاتشالوا بدل ما يتسابوا «لسه».

        col.addView(B2.section(ctx, "الحركة", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.CLOCK, "تقليل الحركة", toggle = store.b("a11y_reduce", true),
            onClick = {
                val nv = !store.b("a11y_reduce", true)
                store.setB("a11y_reduce", nv)
                // نفس الحكاية: Gate.still بيقرا Prefs.reduceMotion وبيقفل كل الانتقالات.
                try { com.daftari.app.data.Prefs(ctx).reduceMotion = nv } catch (e: Throwable) {}
                recreate()
            }))
        // ١٥ ديسمبر ٢٠٢٦: النص القديم كان بيقول إن مفيش حاجة بتتطبق — وده بقى غلط في حاجتين.
        // النص الجديد بيقول الصحيح بس: اللي بيتطبق فعلًا، واللي لسه لأ.
        col.addView(B2.note(ctx, "حجم الخط وتقليل الحركة بيتطبقوا على التطبيق كله فورًا."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
