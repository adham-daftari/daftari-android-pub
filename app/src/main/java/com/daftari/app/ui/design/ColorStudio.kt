package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.graphics.Color

/**
 * استوديو الألوان الشخصي (البند ٧ من ضياء) — المنطق الخالص، بلا اعتماديات أندرويد
 * غير تحويل الألوان، عشان يُختبر على الـJVM.
 *
 * المستخدم يختار ثلاثة ألوان (أساسي، تمييز، ورق)، والتطبيق يشتق منها ثيمًا كاملًا،
 * ويفرض مستوى تباين AA بتصحيح تلقائي للون النص لو التباين أقل من المطلوب.
 * الثيم يُحفظ ويُصدَّر ويُستورد كـJSON، ويرجع للافتراضي بضغطة.
 */
object ColorStudio {

    /** أقصى/أدنى حد للتباين المطلوب في النص العادي (WCAG AA). */
    const val AA_NORMAL = 4.5
    /** النص الكبير يكفيه ٣:١. */
    const val AA_LARGE = 3.0

    data class Palette(val base: Int, val accent: Int, val paper: Int)

    /** الثيم المشتق: مفاتيحه زي مفاتيح ألوان التطبيق. */
    data class Tokens(
        val paper: Int,
        val card: Int,
        val ink: Int,
        val heading: Int,
        val muted: Int,
        val gold: Int,
        val onGold: Int,
        val line: Int,
        val accent: Int,
        val correctedInk: Boolean,
        val inkRatio: Double
    )

    private fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    /** نسبة التباين بين لونين حسب WCAG (من ١ إلى ٢١). */
    fun contrastRatio(a: Int, b: Int): Double {
        val la = 0.2126 * channel(Color.red(a)) + 0.7152 * channel(Color.green(a)) + 0.0722 * channel(Color.blue(a))
        val lb = 0.2126 * channel(Color.red(b)) + 0.7152 * channel(Color.green(b)) + 0.0722 * channel(Color.blue(b))
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    fun luminance(c: Int): Double =
        0.2126 * channel(Color.red(c)) + 0.7152 * channel(Color.green(c)) + 0.0722 * channel(Color.blue(c))

    /**
     * يفتح أو يغمّق اللون تدريجيًا لحد ما يحقق التباين المطلوب مع الخلفية.
     * بيجرّب الاتجاهين (تغميق وتفتيح) ويختار اللي يوصل؛ ولو مفيش، بياخد الأسود أو الأبيض الأقرب.
     */
    fun enforceAA(background: Int, text: Int, minRatio: Double = AA_NORMAL): Int {
        if (contrastRatio(background, text) >= minRatio) return text
        var dark = text
        var light = text
        repeat(40) {
            if (contrastRatio(background, dark) < minRatio) dark = darken(dark, 0.06f)
            if (contrastRatio(background, light) < minRatio) light = lighten(light, 0.06f)
        }
        val rd = contrastRatio(background, dark)
        val rl = contrastRatio(background, light)
        if (rd >= minRatio && rd >= rl) return dark
        if (rl >= minRatio) return light
        return if (rd >= rl) dark else light
    }

    fun darken(c: Int, f: Float): Int = Color.rgb(
        (Color.red(c) * (1f - f)).toInt().coerceIn(0, 255),
        (Color.green(c) * (1f - f)).toInt().coerceIn(0, 255),
        (Color.blue(c) * (1f - f)).toInt().coerceIn(0, 255)
    )

    fun lighten(c: Int, f: Float): Int = Color.rgb(
        (Color.red(c) + (255 - Color.red(c)) * f).toInt().coerceIn(0, 255),
        (Color.green(c) + (255 - Color.green(c)) * f).toInt().coerceIn(0, 255),
        (Color.blue(c) + (255 - Color.blue(c)) * f).toInt().coerceIn(0, 255)
    )

    /** يخلط لونين بنسبة. */
    fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt().coerceIn(0, 255),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt().coerceIn(0, 255),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt().coerceIn(0, 255)
        )
    }

    /** يشتق ثيمًا كاملًا من ثلاثة ألوان، مع تصحيح تلقائي لتباين النص. */
    fun derive(p: Palette, dark: Boolean = false): Tokens {
        val paper = if (dark) darken(p.paper, 0.78f) else p.paper
        val card = if (dark) mix(paper, Color.WHITE, 0.08f) else mix(paper, Color.WHITE, 0.55f)
        val rawInk = if (dark) mix(p.base, Color.WHITE, 0.86f) else darken(p.base, 0.55f)
        val ink = enforceAA(card, rawInk, AA_NORMAL)
        val heading = enforceAA(card, if (dark) p.accent else darken(p.accent, 0.25f), AA_LARGE)
        val muted = enforceAA(card, mix(ink, card, 0.42f), AA_NORMAL)
        val gold = if (dark) mix(p.accent, Color.WHITE, 0.25f) else darken(p.accent, 0.1f)
        val onGold = enforceAA(gold, if (dark) darken(p.base, 0.7f) else Color.WHITE, AA_NORMAL)
        val line = mix(card, ink, 0.18f)
        return Tokens(
            paper = paper,
            card = card,
            ink = ink,
            heading = heading,
            muted = muted,
            gold = gold,
            onGold = onGold,
            line = line,
            accent = p.accent,
            correctedInk = ink != rawInk,
            inkRatio = contrastRatio(card, ink)
        )
    }

    fun toJson(p: Palette): String =
        "{\"base\":${p.base},\"accent\":${p.accent},\"paper\":${p.paper}}"

    /** قراءة الثيم من JSON؛ يرجّع null لو الملف مش صالح (ما بنكسرش الواجهة بملف غلط). */
    fun fromJson(s: String): Palette? = try {
        val o = org.json.JSONObject(s.trim())
        // الألوان في أندرويد أعداد سالبة (ARGB كامل)، فما ينفعش نرفض السالب
        Palette(o.getInt("base"), o.getInt("accent"), o.getInt("paper"))
    } catch (e: Throwable) {
        null
    }

    /** ثيم افتراضي: نفس هوية دفتري الحالية. */
    val DEFAULT = Palette(base = AppColors.c_0f3d2e, accent = AppColors.c_c9a227, paper = AppColors.c_fbf7ef)

    /** عيّنات جاهزة للاختيار السريع (١٢ لونًا لكل دور). */
    val SWATCHES: List<Int> = listOf(
        AppColors.c_0f3d2e, AppColors.c_123f5a, AppColors.c_3b2f5c, AppColors.c_5a2e2e,
        AppColors.c_2e4a3f, AppColors.c_1b3b4a, AppColors.c_4a3b2e, AppColors.c_2b2b33,
        AppColors.c_7a5a2e, AppColors.c_6b4a6e, AppColors.c_35505a, AppColors.c_4b3a28
    )

    val PAPER_SWATCHES: List<Int> = listOf(
        AppColors.c_fbf7ef, AppColors.c_ffffff, AppColors.c_f5efe3, AppColors.c_f2f4f1,
        AppColors.c_eff3f6, AppColors.c_f7f2f7, AppColors.c_faf4ec, AppColors.c_f1efe8
    )
}
