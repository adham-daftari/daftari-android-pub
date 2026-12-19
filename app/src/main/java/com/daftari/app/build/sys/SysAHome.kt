package com.daftari.app.build.sys

import android.content.Context
import com.daftari.app.ui.design.Modules

/**
 * ترتيب وحدات الرئيسية وإظهارها — مصدر واحد تقراه شاشات الباب والرئيسية نفسها.
 *
 * القايمة الأصلية هي [Modules.ALL]؛ الشاشات هنا بتكتب ترتيب وإخفاء، والرئيسية بتقرا
 * [units] بدل `Modules.ALL` مباشرة. مفيش قايمة وحدات تانية مكتوبة بإيد.
 */
object SysAHome {
    const val KEY_ORDER = "s32_order"
    const val KEY_HIDDEN = "s32_hidden"

    fun allLabels(): List<String> = Modules.ALL.map { it.label }

    /**
     * دالة نقية: الترتيب المحفوظ مطبَّقًا على القايمة الأصلية.
     * اللي في الترتيب الأول (وبس اللي لسه موجود ومش مخفي)، وبعده أي وحدة اتضافت بعد
     * الحفظ بترتيبها الأصلي — فحفظ قديم ما بيخفيش وحدة جديدة.
     */
    fun apply(saved: List<String>, hidden: List<String>, labels: List<String>): List<String> {
        val hs = hidden.toSet()
        val kept = labels.filter { it !in hs }
        val head = saved.filter { it in kept }.distinct()
        return head + kept.filter { it !in head }
    }

    /** الوحدات اللي الرئيسية المفروض تعرضها، بالترتيب. */
    fun units(c: Context): List<Modules.Mod> =
        apply(SA.list(c, KEY_ORDER), SA.list(c, KEY_HIDDEN), allLabels())
            .mapNotNull { l -> Modules.ALL.firstOrNull { it.label == l } }
}
