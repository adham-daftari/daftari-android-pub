package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Paint

/**
 * نظام الطباعة العربي (البند ٥ من قسم «ضياء»، ملحق v14).
 *
 * مقياس من خمس درجات، وأنماط قراءة جاهزة، ومقاس مستقل لكل قسم (الواجهة، المصحف،
 * النصوص الشرعية)، وارتفاع سطر لا يقص التشكيل، وتحاشي الكشيدة في الواجهة.
 *
 * كل الأرقام هنا مقاسات حسابية اختارها المساعد كنقطة بداية — «من عند المساعد — ليست من المستخدم».
 */
object Typography {

    /** الأقسام اللي ليها مقاس مستقل. */
    const val SEC_UI = "ui"
    const val SEC_MUSHAF = "mushaf"
    const val SEC_TEXT = "text"

    val SECTIONS = listOf(SEC_UI, SEC_MUSHAF, SEC_TEXT)

    fun sectionAr(s: String): String = when (s) {
        SEC_MUSHAF -> "المصحف"
        SEC_TEXT -> "النصوص الشرعية"
        else -> "الواجهة"
    }

    /** نمط قراءة جاهز: زيادة على المقاس وارتفاع السطر. */
    data class Style(val id: String, val name: String, val deltaSp: Float, val lineFactor: Float, val note: String)

    val STYLES = listOf(
        Style("fast", "سريع", -1f, 1.5f, "أصغر قليلًا وسطور أقرب، لمحتوى طويل يُقرأ بسرعة."),
        Style("comfort", "مريح", 0f, 1.7f, "الافتراضي: مقاس عادي وسطر واسع يمنع تقارب الأسطر."),
        Style("elder", "كبار السن", 3f, 1.9f, "أكبر بثلاث درجات وسطر أوسع، مع بقاء التشكيل ظاهرًا."),
        Style("hifz", "حفظ", 1f, 2.1f, "سطر واسع جدًا لكتابة الملاحظات فوق الكلمات أثناء الحفظ.")
    )

    fun style(id: String): Style = STYLES.firstOrNull { it.id == id } ?: STYLES[1]

    /** مقاس الخط النهائي: المقاس الأساسي + زيادة النمط، مضروبًا في مقياس المستخدم. */
    fun sizeSp(base: Float, styleId: String, scale: Float): Float {
        val s = style(styleId)
        val v = (base + s.deltaSp) * scale.coerceIn(0.85f, 1.6f)
        return v.coerceIn(10f, 40f)
    }

    /** ارتفاع السطر بالـ sp، مبني على النمط — يضمن ما يقصّش التشكيل. */
    fun lineSp(size: Float, styleId: String): Float = size * style(styleId).lineFactor

    /** المقاس الافتراضي لكل قسم قبل زيادة النمط. */
    fun baseSp(section: String): Float = when (section) {
        SEC_MUSHAF -> 24f
        SEC_TEXT -> 19f
        else -> 15f
    }

    fun prefs(ctx: Context) = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)

    fun styleOf(ctx: Context, section: String): String =
        prefs(ctx).getString("type_style_$section", "comfort") ?: "comfort"

    fun scaleOf(ctx: Context, section: String): Float = prefs(ctx).getFloat("type_scale_$section", 1f)

    fun setStyle(ctx: Context, section: String, styleId: String): Boolean {
        if (STYLES.none { it.id == styleId }) return false
        return prefs(ctx).edit().putString("type_style_$section", styleId).commit()
    }

    fun setScale(ctx: Context, section: String, scale: Float): Boolean =
        prefs(ctx).edit().putFloat("type_scale_$section", scale.coerceIn(0.85f, 1.6f)).commit()

    /** المقاس الفعلي لقسم معيّن. */
    fun effectiveSp(ctx: Context, section: String): Float =
        sizeSp(baseSp(section), styleOf(ctx, section), scaleOf(ctx, section))

    /**
     * محاذاة عنوان بالكشيدة (SYS-131): بيمدّ النص لعرض [widthPx] بكشيدة بين حروف
     * متصلة بس، وبعد التشكيل مش قبله. بيرجّع النص زي ما هو لو كان واصل أو مفيش موضع.
     */
    fun justifyTitle(paint: Paint, text: String, widthPx: Float): String =
        Kashida.justify(text, { paint.measureText(it) }, widthPx)

    /**
     * مسافة زيادة تحت سطر العنوان عشان التشكيل ما يتقصّش (SYS-131): الشدة والحركات
     * بتمتد فوق الحرف، وخط العنوان المضغوط بيقصّها من فوق.
     */
    fun titleExtraSpacingSp(sizeSp: Float): Float = sizeSp * 0.18f
}
