package com.daftari.app.blk2.sys

/**
 * أوضاع العرض: كل وضع **بيوصف اللي بيتغيّر فيه** كبيانات، مش مفتاح وشخلاص.
 *
 * القيم محسوبة: تحويل التباين والتدرّج الرمادي بيتم فعلًا على لونين مرجعيين (خلفية ونص)،
 * فالشاشة بتعرض النتيجة النهائية مش وصف كلامي.
 */
object Modes {

    class Change(val what: String, val from: String, val to: String)
    class DisplayMode(
        val id: String,
        val name: String,
        val summary: String,
        val changes: List<Change>,
        val needs: String?
    )

    /** درجة سطوع (٠..٢٥٥) بوزن الإدراك البشري. */
    fun luminance(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (0.2126 * r + 0.7152 * g + 0.0722 * b).toInt()
    }

    /** تدرّج رمادي حقيقي للون. */
    fun grayscale(color: Int): Int {
        val l = luminance(color)
        return (0xFF shl 24) or (l shl 16) or (l shl 8) or l
    }

    /** نسبة التباين بين لونين (WCAG): (L1+0.05)/(L2+0.05). */
    fun contrastRatio(a: Int, b: Int): Double {
        val la = relative(a)
        val lb = relative(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun relative(color: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = ch((color shr 16) and 0xFF)
        val g = ch((color shr 8) and 0xFF)
        val b = ch(color and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** الأوضاع الأربعة — كل تغيير مذكور بسببه. */
    fun all(background: Int, ink: Int): List<DisplayMode> = listOf(
        DisplayMode(
            "stability", "وضع الثبات",
            "شاشة ما بتتحركش: بلا حركة، تحديث أقل، وأهداف لمس أكبر.",
            listOf(
                Change("الحركة", "انتقالات ورسوم متحركة", "مقفولة"),
                Change("تحديث البيانات", "كل ثانية", "عند الفتح بس"),
                Change("أهداف اللمس", "صغيرة", "كبيرة"),
                Change("الاهتزاز", "مفعّل", "مقفول")
            ), null
        ),
        DisplayMode(
            "eink", "وضع الحبر الإلكتروني",
            "رمادي كامل وتباين عالي، بلا ألوان ولا حركة.",
            listOf(
                Change("الألوان", "لوحة كاملة", "رمادي · تباين " + com.daftari.app.U.digits(String.format("%.1f", contrastRatio(grayscale(background), grayscale(ink)))) + ":1"),
                Change("الخلفية", hex(background), hex(grayscale(background))),
                Change("النص", hex(ink), hex(grayscale(ink))),
                Change("الحركة", "مفعّلة", "مقفولة")
            ), null
        ),
        DisplayMode(
            "sun", "وضع الشمس",
            "أقصى تباين وسماكة خط أعلى، للقراءة تحت الشمس.",
            listOf(
                Change("التباين", com.daftari.app.U.digits(String.format("%.1f", contrastRatio(background, ink))) + ":1", com.daftari.app.U.digits(String.format("%.1f", contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()))) + ":1"),
                Change("سماكة الخط", "عادي", "عريض"),
                Change("ظل النص", "مفيش", "مفعّل")
            ), "السطوع الأقصى محتاج صلاحية تعديل سطوع الشاشة — مش متعمولة هنا."
        ),
        DisplayMode(
            "car", "وضع السيارة",
            "أزرار كبيرة وخط كبير وأقل عدد خطوات.",
            listOf(
                Change("عناصر الشاشة", "كل العناصر", "4 عناصر أساسية"),
                Change("حجم اللمس", "صغير", "كبير"),
                Change("الخط", "صغير", "كبير"),
                Change("الإشعارات", "كلها", "الأذان بس")
            ), null
        )
    )

    fun byId(background: Int, ink: Int, id: String): DisplayMode? = all(background, ink).firstOrNull { it.id == id }

    fun hex(color: Int): String = String.format("#%06X", color and 0xFFFFFF)
}
