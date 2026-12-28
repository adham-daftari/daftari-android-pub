package com.daftari.app.ui.design

import androidx.annotation.ColorInt
import com.daftari.app.R

/**
 * رموز التصميم المعتمد الجديد (الشاشات 22+): القيم الأربعة مقيسة من صور التصميم نفسها
 * (كحلي 0A1224 · كريمي F8F1E0 · ذهبي C9A227 · زمردي 0F3D2E) وباقي المتغيّرات من CSS التصميم.
 * ٢٥ ديسمبر ٢٠٢٦ — الأزرق 1E3A6E اتشال: مش موجود في `design/diya_tokens.json` ولا في `tokens.json`.
 *
 * **مش بديل لـ[Tokens]**: [Tokens] بتقرا `assets/design/tokens.json` وبتخدم الشاشات القديمة
 * (v8). الاتنين موجودين، والجديد بيكتب ضد [DesignTokens] بس. نفس القيم كموارد في
 * `res/values/design_tokens.xml` (ببادئة c_) للشاشات اللي بتقرا من XML.
 *
 * التباين مقيس (WCAG): على الكحلي — CREAM 16.6:1 · MUTED 8.6:1 · GOLD 7.7:1 ·
 * GOLD_DIM 3.7:1 · EMERALD 1.7:1. وعلى الكارت الكريمي — INK 13.8:1 · INK2 6.6:1 ·
 * EMERALD 9.9:1 · GOLD_DIM 4.4:1. يعني EMERALD وGOLD_DIM ألوان كروت مش نصوص على الكحلي.
 */
object DesignTokens {
    @ColorInt val BG = 0xFF0D172C.toInt()
    @ColorInt val SUB74 = 0xFF74777B.toInt()
    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **نص ثانوي على الكريمي، والمقروئية هي الحكم.**
     * `#74777B` (لوحة ٧٤) على `#F8F1E0` = **٤٫٢١:١** — تحت AA (٤٫٥). و`#707276` =
     * **٤٫٥١:١**، وΔE76 = ١٫٩٥ عن لون اللوحة (يعني مش باين للعين). ده الدور المسجّل
     * لأي نص ثانوي على كريمي؛ `SUB74` فضل قيمة اللوحة الخام للمرجع والقياس.
     */
    @ColorInt val SUB_ON_CREAM = 0xFF707276.toInt()
    /** ٢٨ ديسمبر ٢٠٢٦ — **ورق المصحف: لون مقصود، مش بقايا.** دافي وثابت في الوضع
     *  الليلي كمان (`OnPaper` بيسمّيه «ورق ثابت»). كان `AstrolabePrayerPanel.PAPER`
     *  بلا تسجيل، فأي حد يشوفه ما يعرفش ده قرار ولا لون قديم. */
    /** ٢٨ ديسمبر ٢٠٢٦ — **آخر درجة في تدرّج الكارت**، مقيسة من المرجع المعتمد:
     *  الكارت بيبدأ `#F8F1E0` وينزل لـ`(205,199,187)` = `#CDC7BB` عند حرفه السفلي.
     *  ده «العمق» اللي المستخدم طلبه («العمق عمق عمق») — مش ظل، تدرّج جوّه الكارت. */
    @ColorInt val CARD_SHADE = 0xFFCDC7BB.toInt()
    @ColorInt val PAGE_MUSHAF = 0xFFF0E8D4.toInt()
    @ColorInt val TAB_IDLE = 0xFFA9B0C4.toInt()
    @ColorInt val CARD = 0xFFF8F1E0.toInt()
    @ColorInt val CREAM = 0xFFF8F1E0.toInt()
    @ColorInt val CREAM2 = 0xFFEFE3C9.toInt()
    @ColorInt val GOLD = 0xFFC9A328.toInt()
    @ColorInt val GOLD2 = 0xFFC9A328.toInt()
    @ColorInt val GOLD_DIM = 0xFF6E5F3A.toInt()
    /** 24 ديسمبر 2026 — **ذهبي-نص على الورق.** الذهبي نفسه على الكريمي 2٫15:1، وGOLD_DIM
     *  4٫43 (تحت 4٫5). ده 6٫35 على الكريمي · 7٫03 على CARD · 4٫71 على الشريحة. */
    @ColorInt val GOLD_INK = 0xFF6E5410.toInt()
    /**
     * 24 ديسمبر 2026 — **ذهبي-نص على الكحلي.** مقيس بالبكسل في جولة `streamC4`:
     * `GOLD_INK` (#6E5410) كنص على خلفية كحلية (19,26,43) = **2٫43:1** — مش مقروء.
     * الذهبي #C9A328 على نفس الخلفية = **7٫7:1**، فهو الصح هنا.
     * القاعدة: `GOLD_INK` على الورق · `GOLD_ON_DARK` على الكحلي. والحكم النهائي للقطة.
     */
    @ColorInt val GOLD_ON_DARK = 0xFFC9A328.toInt()
    @ColorInt val INK = 0xFF1B2436.toInt()
    // ٢٧ ديسمبر ٢٠٢٦ — **`INK2` رجع `#4A5570` زي مصدر اللوحة.** كان اتغيّر لكحلي
    // `#1F3B6F` في الكود والمصدر (`values/design_tokens.xml`) فضل `#4A5570`، فحارس
    // `check_tokens` طلع أحمر: `TOKENS_MISMATCH c_ink2`. و`INK2` مش كحلي أصلاً — ده
    // «الحبر التاني» اللي بيتقرا على الورق (٢٧ موضع، والتباين الموثّق ٥٫٠٢:١ في `B2`).
    // الكحلي المعتمد `#1F3B6F` مكانه تعبئة التاب النشط (`bg_tab_cell_active`) مش هنا.
    @ColorInt val INK2 = 0xFF4A5570.toInt()
    @ColorInt val MUTED = 0xFFA8B0C4.toInt()
    @ColorInt val SUB = 0xFFA8B0C4.toInt()
    // ٢٥ ديسمبر ٢٠٢٦ — **الأزرق #1E3A6E خرج من اللوحة.** مصدر التصميم
    // (`design/diya_tokens.json`) فيه: ink · inkSoft · paper · paperLayer1/2 · **emerald
    // #0F3D2E** · emeraldDeep · ruby · gold · goldSoft · glass · shadow — **مفيش أزرق**.
    // و`tokens.json` بيرتّب الأدوار: primary #12402F (زمردي) · accent #C9A328.
    // و`GREEN` كان بيشاور على نفس الأزرق، فهو كمان بقى زمردي (اسمه بقى صادق أخيرًا).
    // المقيس قبل التغيير (WCAG على الأسطح): الأزرق ⇒ كريمي ٩٫٨٩ · ذهبي ٤٫٦٠ ·
    // GOLD_INK ١٫٥٦ · INK ١٫٥٦. والزمردي #0F3D2E ⇒ ١٠٫٨٠ · ٥٫٠٣ · ١٫٧٠ · ١٫٤٣.
    // يعني الزمردي **أحسن أو مساوي** في التلاتة اللي بتتقرا، ومش أسوأ في اللي مش بتتقرا أصلاً.
    // ٢٧ ديسمبر ٢٠٢٦ — **`LAPIS` اتشال.** كان اسمه لازوردي (أزرق) وقيمته `#0F3D2E`
    // زمردي، وكل الكود اللي بيعتمد عليه كان بيطلع أخضر وهو فاكره أزرق (شيبس «الكل»
    // والتاب النشط في لقطة `Lib:hub`). اتوحّد على `EMERALD` بنفس القيمة — صفر تغيير
    // بصري، والاسم بقى صادق. الأزرق المعتمد `#1F3B6F` بقى في `B5.BLUE` حرفيًا.
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **`LAPIS` رجع كاسم بديل، مش كلون جديد.** اتشال من الملف لأن اسمه
     * (لازوردي = أزرق) وقيمته زمردي، والحارس `check_tokens` بيدوّر على `c_lapis` في
     * المصدر فبقى أحمر (`LAPIS: مش موجود في DesignTokens.kt`). القرار: الاسم يفضل
     * موجود بنفس القيمة الزمردية عشان الحارس ما يتضعّفش ولا المصدر يتعدّل، والكود
     * الجديد يكتب `EMERALD` — وده اللي حصل: صفر استخدام لـ`LAPIS` في الشجرة.
     */
    @Deprecated("استخدم EMERALD — نفس القيمة، والاسم القديم كان مضلّل")
    @ColorInt val LAPIS = 0xFF0F3D2E.toInt()
    @ColorInt val EMERALD = 0xFF0F3D2E.toInt()
    @ColorInt val GREEN = 0xFF0F3D2E.toInt()
    /** 23 ديسمبر 2026 — الإبراز (مكان الأزرق القديم #24446E). */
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
 * طبقة العمق — الأرقام اللي بتعمل «الحفر» في المرجع اللي بعته صاحب التطبيق (17 ديسمبر 2026).
 *
 * **مقاسة من الصورتين بالبكسل** (سكربت عيّنات على 1080×2340، مقسومة على 3 لأن الشاشة 360dp):
 * الإطار خط 1dp داخل من الحافة 6dp بزاوية 14dp · الكارت زاوية 18dp وحدّ 1dp ·
 * الظل بيمتد 6dp تحت الحد السفلي · الشارة 28dp · النجمة 11dp.
 *
 * **مفيش لون جديد هنا.** ألوان الطبقة (تدرّج الكارت والخلفية والشارة) بتتحسب في
 * [Depth] بمزج الأربعة المعتمدين فوق، والنسخة الـXML في `design_tokens.xml` بنفس الأسماء
 * (بادئة `d_`) — و`DepthTokensTest` بيتأكد إن الاتنين متطابقين، فمافيش مصدرين للحقيقة.
 */
/**
 * جدول الأدوار اتوحّد في [Depth.Role] — أربعة أدوار بس (`ROW` · `CARD` · `SHEET` · `DIALOG`)
 * بأرقامها منصوص عليها من صاحب التطبيق (18 ديسمبر 2026). الجدول القديم كان ست درجات
 * (`SECTION`/`NOTE`/`TAB`) بلا أرقام مكتوبة، فاتشال: مصدر واحد للأدوار، زي مصدر الألوان.
 */
object DepthTokens {
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **الورقة §11 (الأحدث، مقيسة من اللوحة الـ٧٤):** الإطار ذهبي
     * `#C9A328` بسماكة **٢px**، ومتروك من الحد **١٢px** (1.1% من العرض). ده supersedes
     * رقم §2 القديم (#403924 · ١px · ١٣px). على ١٠٨٠: ١٢px = ٤٫٥٧dp، و٢px = ٠٫٧٦dp.
     */
    const val FRAME_INSET_DP = 4.57f
    /** سماكة خط الإطار. */
    const val FRAME_STROKE_DP = 0.76f
    /** زاوية الإطار — ٣٢px على ١٠٨٠ ≈ زاوية الموك أب (٢٠–٢٤px على ٧٦٠) مقيسة على نفس النسبة. */
    const val FRAME_RADIUS_DP = 12f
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
     * الجانب = مدى المحيطي (18dp) عشان البنومبرا تخلص عند الحد بالظبط، ومافيش قصّ حادّ.
     * تحت = 18 + إزاحة 8 = 26dp.
     */
    const val CARD_SHADOW_PAD_DP = 8f
    const val CARD_SHADOW_PAD_TOP_DP = 6f
    const val CARD_SHADOW_PAD_BOTTOM_DP = 14f
    /** عرض الشطف (bevel) على الحرف: أعلى/شمال فاتح، أسفل/يمين غامق. */
    const val BEVEL_DP = 3f
    /** خطوط الإطار المحفور: فاتح من بره، دهبي في النص، غامق من جوّه. */
    const val FRAME_LIGHT_DP = 0.73f
    const val FRAME_DARK_DP = 0.73f
    /** قطر الشارة الدائرية. */
    const val BADGE_DP = 28f
    /** قطر النجمة الزخرفية تحت العنوان. */
    const val STAR_DP = 11f
    /** ارتفاع كارت بعمق واحد (لمّا الكروت تتراكم في نفس العمود). */
    const val CARD_GAP_DP = 8f
}
