package com.daftari.app.ui.design

import android.content.Context

/**
 * كثافة الواجهة — مستهلك `s28_mode` الحقيقي (١٦ ديسمبر ٢٠٢٦).
 *
 * السبيك: «الهيكل (Skin): شكل المكوّنات وكثافتها وتخطيطها. ثلاثة أنماط كثافة:
 * مريح، متوازن، مضغوط». المفتاح كان بيتحفظ ومفيش حد بيقراه، وكانت التسمية التالتة
 * «كروت» — مش في السبيك. هنا بنسمّي زي السبيك وبنقرا المفتاح فعلًا في بانيَي الصفوف
 * (`B2.row` و`B4.row`)، فأي قايمة في التطبيق بتتغيّر كثافتها بالاختيار.
 *
 * التخزين: نفس ملف `daftari_sys` اللي `S.prefs` بيكتب فيه، عشان الشاشة والمحرك
 * يقروا نفس القيمة بالحرف.
 */
object Density {

    const val KEY = "s28_mode"

    /** 0 = مريح · 1 = متوازن · 2 = مضغوط */
    fun mode(c: Context): Int = try {
        c.getSharedPreferences("daftari_sys", Context.MODE_PRIVATE).getString(KEY, "1")?.toIntOrNull() ?: 1
    } catch (e: Throwable) { 1 }

    fun label(c: Context): String = when (mode(c)) { 0 -> "مريح"; 2 -> "مضغوط"; else -> "متوازن" }

    /** ارتفاع الصف بالـdp. */
    fun rowH(c: Context): Int = when (mode(c)) { 0 -> 44; 2 -> 28; else -> 34 }

    /** الحشو الرأسي بالـdp. */
    fun padV(c: Context): Int = when (mode(c)) { 0 -> 7; 2 -> 2; else -> 3 }

    /** حجم نص الصف بالـsp. */
    // ITM-0014: مقياس الإتاحة اللي المستخدم بيختاره في شاشة «الإتاحة» (QItm0014).
    // الافتراضي ١٦ = حياد تام (المخرَج زي ما هو)، وفوقه بيكبّر صفوف التطبيق كلها
    // لأن `B2.row` و`B4.row` بيمرّوا من هنا. مفيش تغيير سلوك لو المستخدم ما فتحش الشاشة.
    fun textSp(c: Context): Float {
        val base = when (mode(c)) { 0 -> 15f; 2 -> 13f; else -> 14f }
        val chosen = try {
            c.getSharedPreferences("daftari_live", Context.MODE_PRIVATE).getString("a11y_size", "16")?.toIntOrNull() ?: 16
        } catch (e: Throwable) { 16 }
        return base * (chosen.coerceIn(12, 30) / 16f)
    }
}
