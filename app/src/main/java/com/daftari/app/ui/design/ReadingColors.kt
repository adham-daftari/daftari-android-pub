package com.daftari.app.ui.design

import android.content.Context

/**
 * ITM-1186 — ألوان أنماط القراءة الأربعة.
 *
 * الأرقام الطباعية (deltaSp/lineFactor/baseSp) في [Typography] ومكانتش جزءًا من الشغل ده.
 * اللي هنا الألوان بس، من ملف التصميم النهائي، وكل لون جنبه نسبة تباينه محسوبة بـ
 * [ColorStudio.contrastRatio] — مفيش رقم بإيد في تعليق.
 *
 * «مريح» هو الافتراضي والسلوك الحالي بالحرف: نفس paper و ink و muted (#64717D، تباين 4.60).
 * التصميم كان بيقترح #5A6773 (5.34)، واترفض: المستخدم الموجود مش المفروض يحس بتغيير،
 * و4.60 بيعدّي حد 4.5.
 */
object ReadingColors {

    data class Palette(
        val styleId: String,
        val bg: Int,
        val ink: Int,
        val muted: Int,
        val heading: Int,
        val accentText: Int,
        val divider: Int
    ) {
        fun inkOnBg(): Double = ColorStudio.contrastRatio(ink, bg)
        fun mutedOnBg(): Double = ColorStudio.contrastRatio(muted, bg)
        fun accentOnBg(): Double = ColorStudio.contrastRatio(accentText, bg)
    }

    val FAST = Palette("fast", 0xFFFFFFFF.toInt(), 0xFF101820.toInt(), 0xFF5A6570.toInt(), 0xFF0A6E99.toInt(), 0xFF0A6E99.toInt(), 0xFFE1E9F0.toInt())
    val COMFORT = Palette("comfort", 0xFFF2F6FA.toInt(), 0xFF17242E.toInt(), 0xFF64717D.toInt(), 0xFF0A6E99.toInt(), 0xFF0A6E99.toInt(), 0xFFE1E9F0.toInt())
    val ELDER = Palette("elder", 0xFFFFFFFF.toInt(), 0xFF0B1420.toInt(), 0xFF3F4A55.toInt(), 0xFF0A5E85.toInt(), 0xFF075A7A.toInt(), 0xFFE1E9F0.toInt())
    val HIFZ = Palette("hifz", 0xFFEFE9DB.toInt(), 0xFF1F2A33.toInt(), 0xFF55606A.toInt(), 0xFF0A6E99.toInt(), 0xFF0A6E99.toInt(), 0xFFE1E9F0.toInt())

    val ALL = listOf(FAST, COMFORT, ELDER, HIFZ)

    /** ألوان نمط بمعرّفه؛ أي معرّف غير معروف بيرجع «مريح» زي [Typography.style]. */
    fun of(styleId: String): Palette = ALL.firstOrNull { it.styleId == styleId } ?: COMFORT

    /** ألوان النمط المختار لقسم معيّن. */
    fun forSection(ctx: Context, section: String): Palette = of(Typography.styleOf(ctx, section))
}
