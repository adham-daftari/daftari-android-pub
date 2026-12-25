package com.daftari.app.blk2.sys

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * SYS-146 — لمسات أندرويد الحديثة.
 *
 * **الفحص حقيقي:** كل بند بيتقارن بإصدار النظام الفعلي على الجهاز (`Build.VERSION.SDK_INT`)،
 * فالوحدة بتقول «مدعوم على الجهاز ده» أو «محتاج API كذا» — مش قايمة كلام.
 *
 * اللي محتاج Activity أو مانيفست مذكور صريح في كل بند.
 */
class S146Modern : Fragment() {

    private class Item(val name: String, val minApi: Int, val what: String, val needs: String)

    private val items = listOf(
        Item("Edge-to-edge", 29, "المحتوى بيتسحب تحت شرائط النظام مع insets", "MainActivity + theme"),
        Item("الرجوع التنبؤي", 34, "معاينة الشاشة قبل الرجوع", "manifest: enableOnBackInvokedCallback"),
        Item("لغة التطبيق", 33, "لغة مختلفة للتطبيق عن النظام", "manifest: localeConfig + res/xml"),
        Item("منتقي الصور", 33, "اختيار صورة من غير صلاحية تخزين", "Activity Result + Photo Picker"),
        Item("شاشة البداية", 31, "SplashScreen API بدل شاشة تقليدية", "manifest theme + androidx.core.splashscreen")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = SysStore(ctx)
        val sc = B2.screen(ctx, "لمسات أندرويد الحديثة", "إصدار النظام: " + Build.VERSION.RELEASE)
        val col = sc.col

        val sdk = Build.VERSION.SDK_INT
        val supported = items.count { sdk >= it.minApi }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.U.digits(supported.toString()) + " / " + com.daftari.app.U.digits(items.size.toString()), 22f, B2.INK, bold = true, center = true).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "API " + sdk + " · مدعوم على الجهاز ده", 11f, B2.MUTED, center = true))
        card.addView(B2.progress(ctx, supported.toFloat() / items.size, 5))
        col.addView(card)

        col.addView(B2.section(ctx, "البند والحالة", onDark = true))
        for (item in items) {
            val ok = sdk >= item.minApi
            col.addView(B2.row(ctx, if (ok) GlyphKind.CHECK else GlyphKind.LOCK, item.name,
                item.what, chip = if (ok) "مدعوم" else "محتاج API " + item.minApi, chipDark = !ok))
        }

        col.addView(B2.section(ctx, "المطلوب لكل بند", onDark = true))
        for (item in items) {
            val line = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 4) }
            }
            line.addView(B2.t(ctx, item.name, 12f, B2.INK, bold = true))
            line.addView(B2.t(ctx, item.needs, 10.5f, B2.MUTED))
            col.addView(line)
        }

        val preferred = store.s("lang_pref", "")
        col.addView(B2.section(ctx, "لغة التطبيق المختارة"))
        for (code in listOf("ar", "en")) {
            col.addView(B2.row(ctx, GlyphKind.GLOBE, if (code == "ar") "العربية" else "English",
                if (preferred == code) "المختارة" else null, chevron = true,
                onClick = {
                    store.set("lang_pref", code)
                    recreate()
                }))
        }
        col.addView(B2.note(ctx, "الاختيار بيتحفظ هنا. تفعيله على مستوى النظام محتاج localeConfig في المانيفست — بره نطاق الوحدة."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
