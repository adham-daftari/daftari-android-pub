package com.daftari.app.build.quran

/**
 * ITM-0580 — منطق «تابع من حيث توقفت» بلا أندرويد، عشان يتّختبر على الـJVM مباشرة.
 *
 * ليه الملف ده موجود: الشاشة كانت بتعرض الموضع وخلاص — زر «افتح الموضع» كان بيغيّر
 * نص بس. الموضع اللي بيتفتح لازم يكون **موجود فعلًا**: سورة من ١ لـ١١٤، وآية جوّه
 * حدود السورة. موضع غلط ما بيفتحش صفحة فاضية؛ بيرجع `null` والشاشة بتقول إن مفيش موضع.
 */
object Qa580Nav {

    const val SURAS = 114

    /** الموضع الناتج للفتح. `clamped` = الآية المطلوبة كانت أكبر من آخر آية فاتقصّت. */
    data class Target(val sura: Int, val ayah: Int, val lastAyah: Int, val clamped: Boolean)

    /**
     * موضع صالح للفتح، أو `null` لو مش صالح.
     * [ayahCount] بترجّع عدد آيات السورة (من بيانات المصحف، مش مكتوب هنا).
     */
    fun target(sura: Int, ayah: Int, ayahCount: (Int) -> Int): Target? {
        if (sura < 1 || sura > SURAS) return null
        if (ayah < 1) return null
        val last = ayahCount(sura)
        if (last < 1) return null
        val a = if (ayah > last) last else ayah
        return Target(sura, a, last, a != ayah)
    }

    /** معرّف مسار مثبّت: بيتشال منه الفراغ على الطرفين، والفاضي أو اللي فيه حرف تحكّم مرفوض. */
    fun pinRoute(raw: String): String? {
        val r = raw.trim()
        if (r.isEmpty()) return null
        if (r.any { it.code < 0x20 }) return null
        return r
    }

    /** نص الصف: اسم السورة ورقم الآية، بأرقام غربية زي باقي التطبيق. */
    fun label(suraName: String, ayah: Int): String = "تابع: " + suraName + " · آية " + ayah
}
