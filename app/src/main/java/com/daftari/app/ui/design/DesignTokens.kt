package com.daftari.app.ui.design

import androidx.annotation.ColorInt
import com.daftari.app.R

/**
 * رموز التصميم المعتمد الجديد (الشاشات ٢٢+): القيم الأربعة مقيسة من صور التصميم نفسها
 * (كحلي 0A1224 · كريمي F8F1E0 · ذهبي C9A227 · لازوردي 1E3A6E) وباقي المتغيّرات من CSS التصميم.
 *
 * **مش بديل لـ[Tokens]**: [Tokens] بتقرا `assets/design/tokens.json` وبتخدم الشاشات القديمة
 * (v8). الاتنين موجودين، والجديد بيكتب ضد [DesignTokens] بس. نفس القيم كموارد في
 * `res/values/design_tokens.xml` (ببادئة c_) للشاشات اللي بتقرا من XML.
 *
 * التباين مقيس (WCAG): على الكحلي — CREAM 16.6:1 · MUTED 8.6:1 · GOLD 7.7:1 ·
 * GOLD_DIM 3.7:1 · LAPIS 1.7:1. وعلى الكارت الكريمي — INK 13.8:1 · INK2 6.6:1 ·
 * LAPIS 9.9:1 · GOLD_DIM 4.4:1. يعني LAPIS وGOLD_DIM ألوان كروت مش نصوص على الكحلي.
 */
object DesignTokens {
    @ColorInt val BG = 0xFF0A1224.toInt()
    @ColorInt val CARD = 0xFFF8F1E0.toInt()
    @ColorInt val CREAM = 0xFFF8F1E0.toInt()
    @ColorInt val CREAM2 = 0xFFEFE3C9.toInt()
    @ColorInt val GOLD = 0xFFC9A227.toInt()
    @ColorInt val GOLD2 = 0xFFC9A227.toInt()
    @ColorInt val GOLD_DIM = 0xFF8D6A18.toInt()
    /** ٢٤ ديسمبر ٢٠٢٦ — **ذهبي-نص على الورق.** الذهبي نفسه على الكريمي ٢٫١٥:١، وGOLD_DIM
     *  ٤٫٤٣ (تحت ٤٫٥). ده ٦٫٣٥ على الكريمي · ٧٫٠٣ على CARD · ٤٫٧١ على الشريحة. */
    @ColorInt val GOLD_INK = 0xFF6E5410.toInt()
    @ColorInt val INK = 0xFF1B2436.toInt()
    @ColorInt val INK2 = 0xFF4A5570.toInt()
    @ColorInt val MUTED = 0xFFA8B0C4.toInt()
    @ColorInt val SUB = 0xFFA8B0C4.toInt()
    @ColorInt val LAPIS = 0xFF1E3A6E.toInt()
    @ColorInt val GREEN = 0xFF1E3A6E.toInt()
    /** ٢٣ ديسمبر ٢٠٢٦ — الزمردي، دور الإبراز (بدل الأزرق القديم #24446E). */
    @ColorInt val EMERALD = 0xFF0F3D2E.toInt()
    /** ٢٣ ديسمبر ٢٠٢٦ — الإبراز (مكان الأزرق القديم #24446E). */
    @ColorInt val ACCENT = 0xFF14533E.toInt()
    @ColorInt val HAIR = 0x38C9A227

    /** أسماء الموارد — للشاشات اللي بتقرا من XML. */
    object Res {
        val bg = R.color.c_bg
        val card = R.color.c_card
        val cream = R.color.c_cream
        val gold = R.color.c_gold
        val ink = R.color.c_ink
        val lapis = R.color.c_lapis
    }
}

/**
 * طبقة العمق — الأرقام اللي بتعمل «الحفر» في المرجع اللي بعته صاحب التطبيق (١٧ ديسمبر ٢٠٢٦).
 *
 * **مقاسة من الصورتين بالبكسل** (سكربت عيّنات على 1080×2340، مقسومة على ٣ لأن الشاشة ٣٦٠dp):
 * الإطار خط ١dp داخل من الحافة ٦dp بزاوية ١٤dp · الكارت زاوية ١٨dp وحدّ ١dp ·
 * الظل بيمتد ٦dp تحت الحد السفلي · الشارة ٢٨dp · النجمة ١١dp.
 *
 * **مفيش لون جديد هنا.** ألوان الطبقة (تدرّج الكارت والخلفية والشارة) بتتحسب في
 * [Depth] بمزج الأربعة المعتمدين فوق، والنسخة الـXML في `design_tokens.xml` بنفس الأسماء
 * (بادئة `d_`) — و`DepthTokensTest` بيتأكد إن الاتنين متطابقين، فمافيش مصدرين للحقيقة.
 */
/**
 * جدول الأدوار اتوحّد في [Depth.Role] — أربعة أدوار بس (`ROW` · `CARD` · `SHEET` · `DIALOG`)
 * بأرقامها منصوص عليها من صاحب التطبيق (١٨ ديسمبر ٢٠٢٦). الجدول القديم كان ست درجات
 * (`SECTION`/`NOTE`/`TAB`) بلا أرقام مكتوبة، فاتشال: مصدر واحد للأدوار، زي مصدر الألوان.
 */
object DepthTokens {
    /** بُعد الإطار عن حافة الشاشة. */
    const val FRAME_INSET_DP = 6f
    /** سماكة خط الإطار. */
    const val FRAME_STROKE_DP = 1f
    /** زاوية الإطار. */
    const val FRAME_RADIUS_DP = 14f
    /** زاوية الكارت. */
    const val CARD_RADIUS_DP = 18f
    /** حدّ الكارت. */
    const val CARD_STROKE_DP = 1f
    /**
     * تلات ظلال لكل سطح بارز — مش ظل واحد.
     * التلامس بيربط السطح بالصفحة، والمتوسط بيدي الارتفاع، والمحيطي بيدي النور المنتشر.
     * التلاتة مع بعض = «قاعد على الصفحة»، وواحد بس = «طاير فوقها» أو «ملزوق ستيكر».
     */
    const val SHADOW_CONTACT_DP = 4f
    const val SHADOW_MID_DP = 6f
    const val SHADOW_AMBIENT_DP = 8f
    /** إزاحة الظل تحت السطح (النور من فوق). */
    const val SHADOW_DY_DP = 5f
    /**
     * المساحة المحجوزة للظلين جوّه حدود الكارت (حشو، مش رسم بره).
     * الجانب = مدى المحيطي (١٨dp) عشان البنومبرا تخلص عند الحد بالظبط، ومافيش قصّ حادّ.
     * تحت = ١٨ + إزاحة ٨ = ٢٦dp.
     */
    const val CARD_SHADOW_PAD_DP = 8f
    const val CARD_SHADOW_PAD_TOP_DP = 6f
    const val CARD_SHADOW_PAD_BOTTOM_DP = 14f
    /** عرض الشطف (bevel) على الحرف: أعلى/شمال فاتح، أسفل/يمين غامق. */
    const val BEVEL_DP = 3f
    /** خطوط الإطار المحفور: فاتح من بره، دهبي في النص، غامق من جوّه. */
    const val FRAME_LIGHT_DP = 1f
    const val FRAME_DARK_DP = 1f
    /** قطر الشارة الدائرية. */
    const val BADGE_DP = 28f
    /** قطر النجمة الزخرفية تحت العنوان. */
    const val STAR_DP = 11f
    /** ارتفاع كارت بعمق واحد (لمّا الكروت تتراكم في نفس العمود). */
    const val CARD_GAP_DP = 8f
}
