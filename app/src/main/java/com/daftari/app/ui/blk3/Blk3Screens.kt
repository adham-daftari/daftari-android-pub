package com.daftari.app.ui.blk3

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * أغلفة Fragment لشاشات النطاق 61–79، لتركيبها في شجرة التطبيق.
 *
 * كل شاشة بتبني نفسها بنفسها (Deep.page) — مفيش اعتماد على ToolScreen ولا على أي ملف مشترك.
 * المالك بيضيف السطر في Routes زي أي شاشة تانية:
 * `"S61Screen" to "مراجعة المزيد"`.
 */
abstract class DeepScreen : Fragment() {
    abstract val screenId: String
    abstract val screenTitle: String
    protected abstract fun build(ctx: android.content.Context): View

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, saved: Bundle?): View =
        build(requireContext())
}

class S61Screen : DeepScreen() {
    override val screenId = "61-review-more"
    override val screenTitle = "مراجعة المزيد"
    override fun build(ctx: android.content.Context) = S61.build(ctx)
}

class S62Screen : DeepScreen() {
    override val screenId = "62-color-studio"
    override val screenTitle = "استوديو الألوان"
    override fun build(ctx: android.content.Context) = S62.build(ctx)
}

class S63Screen : DeepScreen() {
    override val screenId = "63-type-styles"
    override val screenTitle = "الأنماط والخطوط"
    override fun build(ctx: android.content.Context) = S63.build(ctx)
}

class S64Screen : DeepScreen() {
    override val screenId = "64-ui-packs"
    override val screenTitle = "حزم الواجهة"
    override fun build(ctx: android.content.Context) = S64.build(ctx)
}

class S65Screen : DeepScreen() {
    override val screenId = "65-gallery"
    override val screenTitle = "المعرض"
    override fun build(ctx: android.content.Context) = S65.build(ctx)
}

class S66Screen : DeepScreen() {
    override val screenId = "66-charts"
    override val screenTitle = "الرسوم"
    override fun build(ctx: android.content.Context) = S66.build(ctx)
}

class S67Screen : DeepScreen() {
    override val screenId = "67-text-tools"
    override val screenTitle = "أدوات النص"
    override fun build(ctx: android.content.Context) = S67.build(ctx)
}

class S68Screen : DeepScreen() {
    override val screenId = "68-my-tools"
    override val screenTitle = "أدواتي"
    override fun build(ctx: android.content.Context) = S68.build(ctx)
}

class S69Screen : DeepScreen() {
    override val screenId = "69-goals"
    override val screenTitle = "أهدافي"
    override fun build(ctx: android.content.Context) = S69.build(ctx)
}

class S70Screen : DeepScreen() {
    override val screenId = "70-weekly-faith"
    override val screenTitle = "أسبوعي الإيماني"
    override fun build(ctx: android.content.Context) = S70.build(ctx)
}

class S71Screen : DeepScreen() {
    override val screenId = "71-fasting-days"
    override val screenTitle = "أيام الصيام"
    override fun build(ctx: android.content.Context) = S71.build(ctx)
}

class S72Screen : DeepScreen() {
    override val screenId = "72-nearby-mosques"
    override val screenTitle = "أقرب المساجد"
    override fun build(ctx: android.content.Context) = S72.build(ctx)
}

class S73Screen : DeepScreen() {
    override val screenId = "73-isnad"
    override val screenTitle = "الإسناد"
    override fun build(ctx: android.content.Context) = S73.build(ctx)
}

class S74Screen : DeepScreen() {
    override val screenId = "74-fatawa"
    override val screenTitle = "الفتاوى"
    override fun build(ctx: android.content.Context) = S74.build(ctx)
}

class S75Screen : DeepScreen() {
    override val screenId = "75-deeds"
    override val screenTitle = "الطاعات"
    override fun build(ctx: android.content.Context) = S75.build(ctx)
}

class S76Screen : DeepScreen() {
    override val screenId = "76-license"
    override val screenTitle = "الرخصة"
    override fun build(ctx: android.content.Context) = S76.build(ctx)
}

class S77Screen : DeepScreen() {
    override val screenId = "77-istiwa"
    override val screenTitle = "الاستواء"
    override fun build(ctx: android.content.Context) = S77.build(ctx)
}

class S78Screen : DeepScreen() {
    override val screenId = "78-present-prayer"
    override val screenTitle = "الصلاة الحاضرة"
    override fun build(ctx: android.content.Context) = S78.build(ctx)
}

class S79Screen : DeepScreen() {
    override val screenId = "79-printing"
    override val screenTitle = "الطباعة"
    override fun build(ctx: android.content.Context) = S79.build(ctx)
}
