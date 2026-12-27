package com.daftari.app.ui.home

import com.daftari.app.ui.design.ScopedPalette

import android.graphics.drawable.GradientDrawable
import java.util.Date

/**
 * لوحات الرئيسية الثمانية (ITM-0148): الخلفية بتتغير بالوقت، والنص بيتقلب معاها.
 *
 * **المصدر الرسمي:** `assets/design/home-palettes.json` — ٨ لوحات × (bg1 · bg2 · ink ·
 * muted · heading · accentText · divider)، وكل نسبة فيه محسوبة على **أسوأ طرف** في
 * التدرّج مش على الطرف الأول. القيم هنا منقولة **حرف بحرف** من الملف، وتست
 * `HomeStatesTest` بيقرا نفس الملف ويقارن — فلو التصميم غيّر لون، التست بيفشل
 * بدل ما يفضل أخضر على رقم قديم. مفيش قيمة مشتقة ولا مخترعة هنا.
 *
 * القاعدة اللي بتحكم: **التباين شرط مش تحسين**. شروق/ضحى/ظهر/عصر خلفياتهم فاتحة،
 * فنصّهم غامق (`#1B2436` · `#123047` · `#153F3A`) — مش الخلفية اللي بتتغمّق.
 *
 * و`accent`/`gold` (#F0A500) مش بيستعملوا كنص هنا خالص: تعبئة بس. أيقونات الهيدر
 * بتاخد `accentText` من اللوحة.
 */
object HomePalette {

    enum class Slot(val id: String, val label: String) {
        FAJR("fajr", "فجر"),
        SUNRISE("sunrise", "شروق"),
        DUHA("duha", "ضحى"),
        DHUHR("dhuhr", "ظهر"),
        ASR("asr", "عصر"),
        MAGHRIB("maghrib", "مغرب"),
        ISHA("isha", "عشاء"),
        NIGHT("night", "ليل")
    }

    /**
     * لوحة واحدة بقيم التصميم. `light` مش خاصية مكتوبة بالإيد: محسوبة من سطوع
     * الخلفية عشان ما تتناقضش مع الألوان لو التصميم غيّر لوحة.
     */
    data class Palette(
        val slot: Slot,
        val bg1: Int,
        val bg2: Int,
        val ink: Int,
        val muted: Int,
        val heading: Int,
        val accentText: Int,
        val divider: Int
    ) {
        /** اسم الشريحة تحت الدايرة: نفس نص الصفحة، عشان يعدّي على نفس اللوحة. */
        val tileLabel: Int get() = ink

        /** أيقونات الهيدر (جير/مزيد/سهمَي اليوم): لون التمييز النصي للوحة. */
        val iconTint: Int get() = accentText

        /** خلفية الصفحة فاتحة؟ (سطوع أسوأ طرف) */
        val light: Boolean get() = HomePalette.luminance(if (HomePalette.luminance(bg1) < HomePalette.luminance(bg2)) bg1 else bg2) > 0.35

        /**
         * تعبئة شريط اليوم: **كحلي في كل اللوحات** (٢٧ ديسمبر ٢٠٢٦، قرار الوالد النهائي).
         * الموكاب المعتمد فيه الشريط كحلي بأعمدة. قبل كده كانت كريمي على اللوحات الفاتحة،
         * وأحبار الشريط كريمي — فالشريط كان نص في الشجرة وصفر حبر في اللقطة (nav16).
         * قاعدة: **السطح ما يتغيّرش واللوحة، لأن الحبر ما بيتغيّرش معاها.**
         */
        val stripFill: Int get() = ScopedPalette.NAVY

        /** حد الشريط: ذهب هادي على الكحلي زي الأصل. */
        val stripStroke: Int get() = ScopedPalette.GOLD
    }

    /** ٨ لوحات × ٧ قيم — منقولة من `assets/design/home-palettes.json` حرف بحرف. */
    val ALL: List<Palette> = listOf(
        Palette(Slot.FAJR, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.SUNRISE, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.DUHA, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.DHUHR, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.ASR, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.MAGHRIB, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.ISHA, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD),
        Palette(Slot.NIGHT, ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.CREAM, ScopedPalette.GOLD, ScopedPalette.GOLD)
    )

    fun of(slot: Slot): Palette = ALL.first { it.slot == slot }

    fun forMoment(nowMs: Long, times: Map<String, Date>): Palette = of(slotFor(nowMs, times))

    // ── حساب اللون والتباين (نفس المعادلة اللي التست بيستخدمها) ─────────────

    fun luminance(color: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch((color shr 16) and 0xFF) + 0.7152 * ch((color shr 8) and 0xFF) + 0.0722 * ch(color and 0xFF)
    }

    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = if (la > lb) la else lb
        val lo = if (la > lb) lb else la
        return (hi + 0.05) / (lo + 0.05)
    }

    /**
     * اللوحة اللي تخص اللحظة دي. المواقيت بتحكم (الفجر لحد الشروق = فجر، وبعد
     * الشروق بساعة = شروق، وهكذا). لو المواقيت مش متاحة، ساعة الحائط بديل مش تخمين
     * لصلاة: نفس الحدود تقريبًا.
     */
    fun slotFor(nowMs: Long, times: Map<String, Date>): Slot {
        fun t(n: String): Long? = times[n]?.time
        val fajr = t("الفجر")
        val rise = t("الشروق")
        val dhuhr = t("الظهر")
        val asr = t("العصر")
        val maghrib = t("المغرب")
        val isha = t("العشاء")
        if (fajr == null || rise == null || dhuhr == null || asr == null || maghrib == null || isha == null) {
            val h = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
                .get(java.util.Calendar.HOUR_OF_DAY)
            return when {
                h < 5 -> Slot.NIGHT
                h < 6 -> Slot.FAJR
                h < 8 -> Slot.SUNRISE
                h < 11 -> Slot.DUHA
                h < 14 -> Slot.DHUHR
                h < 17 -> Slot.ASR
                h < 19 -> Slot.MAGHRIB
                h < 21 -> Slot.ISHA
                else -> Slot.NIGHT
            }
        }
        val sunriseEnd = rise + 60L * 60_000L
        val duhaEnd = dhuhr - 30L * 60_000L
        val ishaEnd = isha + 2L * 60L * 60_000L
        return when {
            nowMs < fajr -> Slot.NIGHT
            nowMs < rise -> Slot.FAJR
            nowMs < sunriseEnd -> Slot.SUNRISE
            nowMs < duhaEnd -> Slot.DUHA
            nowMs < asr -> Slot.DHUHR
            nowMs < maghrib -> Slot.ASR
            nowMs < isha -> Slot.MAGHRIB
            nowMs < ishaEnd -> Slot.ISHA
            else -> Slot.NIGHT
        }
    }

    /** خلفية الصفحة: تدرّج رأسي بين طرفَي اللوحة. */
    fun background(p: Palette): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(p.bg2, p.bg1))

    /** شريط اليوم: تعبئة اللوحة + حد رفيع. */
    fun stripBackground(p: Palette, dp1: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (12 * dp1).toFloat()
            setColor(p.stripFill)
            setStroke(dp1, p.stripStroke)
        }

    // ── أسطح ثابتة مش من اللوحة: كارت المواقيت ─────────────────────────────
    // ٢٧ ديسمبر ٢٠٢٦ — **الكارت الكريمي بقى للقرص بس.** شريط المواقيت جواه (`mh_times_row`)
    // كحلي في كل الحالات، كحلي كمان في «الأذان الآن» — قبل كده الكود كان بيشيل خلفيته في
    // الحالة العادية فيسيب أحباره الكريمي على الكريمي. أي لون نص بيتحط على السطحين دول
    // لازم يبقى ثابت هنا — مش رقم مكتوب بالإيد في الشاشة، عشان تست التباين يوصله
    // (كان `iqama` بلون غامق على كحلي = 1.76:1).

    /** حد ذهبي هادي للزرار التانوي على السطحين. */
    val STROKE_SOFT: Int = ScopedPalette.GOLD

    /** طرفا تدرّج الكارت الكريمي (bg_astro_card). */
    val CREAM_ENDS: IntArray = intArrayOf(ScopedPalette.CREAM, ScopedPalette.CREAM)

    /** طرفا تدرّج كارت الأذان الكحلي (bg_astro_card_adhan). */
    val ADHAN_ENDS: IntArray = intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY)

    /** نص شبكة المواقيت جوه الكارت الكريمي: أساسي · باهت · تمييز (الصلاة القادمة). */
    val cardInk: Int = ScopedPalette.NAVY
    val cardMuted: Int = ScopedPalette.EMERALD
    val cardAccent: Int = ScopedPalette.EMERALD

    /** عدّاد «الإقامة بعد …»: ذهبي فاتح على الكحلي، وذهبي غامق على الكريمي. */
    val iqamaOnAdhan: Int = ScopedPalette.CREAM
    val iqamaOnCream: Int = ScopedPalette.NAVY

    /** أزرار كارت الأذان على السطح الكحلي: أساسي كريمي، وتانوي شفاف بنص كريمي. */
    val btnPrimaryFillAdhan: Int = ScopedPalette.CREAM
    val btnPrimaryInkAdhan: Int = ScopedPalette.NAVY
    val btnSecondaryFillAdhan: Int = ScopedPalette.NAVY
    val btnSecondaryInkAdhan: Int = ScopedPalette.CREAM

    /** نفس الزرارين على الكارت الكريمي (حالة «بعد الأذان»): أساسي كحلي، وتانوي رمادي خفيف. */
    val btnPrimaryFillCream: Int = ScopedPalette.NAVY
    val btnPrimaryInkCream: Int = ScopedPalette.CREAM
    val btnSecondaryFillCream: Int = ScopedPalette.CREAM
    val btnSecondaryInkCream: Int = ScopedPalette.EMERALD
}
