package com.daftari.app.zakat

/**
 * حاسبة الزكاة — المحرك النقي (١٦ ديسمبر ٢٠٢٦).
 *
 * المشكلة اللي بيحلها: `ZakatFragment` القديم كان بيعمل `amt * 0.025` على أي مبلغ،
 * يعني بيقول لواحد مالكش نصاب إن عليه زكاة — **حكم شرعي غلط**.
 *
 * القواعد (من مدقق المحتوى الديني):
 * - **النصاب شرط، والحول شرط**: (المال − الديون) ≥ النصاب **و** مرّ الحول، قبل الضرب في ٠٫٠٢٥.
 * - النصاب الافتراضي **الفضة ٥٩٥ جم** (قول الجمهور، الأنفع للفقراء)، والبديل **الذهب ٨٥ جم**.
 *   ⚠ نصاب الذهب مذهب فقهي مش حديث — ميتكتبش في الواجهة على إنه حديث.
 * - التطبيق **ميسعّرش**: المستخدم يدخل قيمة النصاب بنفسه (أو سعر الجرام)، مفيش سعر من الإنترنت.
 * - **الديون اللي عليه تُخصم**، واللي له **متتضمش** افتراضيًا.
 * - **التقريب لأسفل** — مفيش تقريب لأعلى.
 * - الحول هجري، بيبدأ من يوم بلوغ النصاب (المستخدم هو اللي بيقول مرّ الحول ولا لأ).
 */
object Zakat {

    const val RATE = 0.025
    const val NISAB_SILVER_GRAMS = 595.0
    const val NISAB_GOLD_GRAMS = 85.0

    enum class Status {
        /** المال بعد الديون صفر أو أقل. */
        NO_WEALTH,
        /** المال بعد الديون أقل من النصاب — مفيش زكاة. */
        BELOW_NISAB,
        /** بلغ النصاب بس الحول لسه ما مرّش — مفيش زكاة دلوقتي. */
        NO_HAWL,
        /** زكاة مستحقة. */
        DUE
    }

    data class Result(val status: Status, val base: Double, val due: Double)

    /**
     * @param wealth مجموع المال الزكوي (نقد · ذهب · فضة · عروض تجارة)
     * @param debts الديون اللي عليه (تُخصم)
     * @param nisabValue قيمة النصاب بالعملة نفسها
     * @param hawlPassed هل مرّ الحول الهجري على بلوغ النصاب
     */
    fun compute(wealth: Double, debts: Double, nisabValue: Double, hawlPassed: Boolean): Result {
        val w = if (wealth.isFinite() && wealth > 0) wealth else 0.0
        val d = if (debts.isFinite() && debts > 0) debts else 0.0
        val n = if (nisabValue.isFinite() && nisabValue > 0) nisabValue else 0.0
        val base = w - d
        if (base <= 0.0) return Result(Status.NO_WEALTH, 0.0, 0.0)
        if (n <= 0.0) return Result(Status.BELOW_NISAB, base, 0.0)
        if (base < n) return Result(Status.BELOW_NISAB, base, 0.0)
        if (!hawlPassed) return Result(Status.NO_HAWL, base, 0.0)
        // التقريب لأسفل — مفيش تقريب لأعلى.
        val raw = base * RATE
        val due = Math.floor(raw * 100.0) / 100.0
        return Result(Status.DUE, base, due)
    }

    /** النصاب بالعملة من سعر الجرام اللي المستخدم دخّله. */
    fun nisabFromGramPrice(gramPrice: Double, metal: Metal): Double {
        val grams = when (metal) { Metal.SILVER -> NISAB_SILVER_GRAMS; Metal.GOLD -> NISAB_GOLD_GRAMS }
        val p = if (gramPrice.isFinite() && gramPrice > 0) gramPrice else 0.0
        return p * grams
    }

    enum class Metal { SILVER, GOLD }
}

/**
 * الحالات الستة اللي التطبيق بيقول فيها «راجع شيخك» بدل ما يفتي.
 * النصوص منقولة **حرف بحرف** من ملف مدقق المحتوى الديني — مفيش صياغة من عندي.
 */
object ZakatReview {

    const val CROPS = "التطبيق مش بيحسب زكاة الزروع.\n" +
        "المحصول بيتزكى بـالعُشر لو اتسقى بمطر، ونصف العُشر لو اتسقى بآلة وتكلفة. والتطبيق مش عارف أرضك بتتسقى إزاي.\n" +
        "اللي تعمله: احسبها مع شيخك، أو اسأل أقرب جمعية زراعية في بلدك."

    const val LIVESTOCK = "التطبيق مش بيحسب زكاة الأنعام.\n" +
        "كل نوع ليه جدول بأسنان محددة (بنت مخاض، بنت لبون، حقّة…) وبيختلف لو الأنعام مختلطة بين شريكين.\n" +
        "اللي تعمله: خد عددك ونوعه لشيخك، وهو يطلعلك الواجب بالسنّ."

    const val MIXED = "التطبيق مش بيحسب مال الشركة ولا المال المختلط.\n" +
        "لو مالك مع شريك، أو فيه مال مش واضح مصدره، الحساب بيتغيّر.\n" +
        "اللي تعمله: راجع شيخك بالتفاصيل. متعتمدش على رقم التطبيق."

    const val SHARES = "التطبيق مش بيحسب زكاة الأسهم لوحدها.\n" +
        "الأسهم بتتزكى بقيمتها السوقية يوم الحول، ولو الشركة بتزكّي عن مساهميها مش بتتزكى تاني.\n" +
        "اللي تعمله: اسأل شركتك بتزكّي ولا لأ، وبعدين راجع شيخك."

    const val FITR = "التطبيق مش بيحسب زكاة الفطر.\n" +
        "دي صاع من طعام لكل فرد في البيت، مش نسبة من المال — ومقياسها مختلف تمامًا عن الزكاة العادية.\n" +
        "اللي تعمله: اسأل شيخك عن مقدار الصاع في بلدك."

    const val DISPUTE = "الرقم اللي فوق مبني على مذهب مختار، وفيه خلاف.\n" +
        "زي: هل تُخصم الديون اللي لك؟ هل الذهب المستعمل بيتزكى؟ المذاهب مختلفة.\n" +
        "اللي تعمله: اختار مذهبك من الإعدادات، أو راجع شيخك قبل ما تخرج الزكاة."
}
