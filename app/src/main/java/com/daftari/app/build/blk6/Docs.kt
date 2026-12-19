package com.daftari.app.build.blk6

/**
 * MONEY-24: نماذج الوثائق. التعريف هنا بحت (بدون أندرويد) عشان الاختبار يتحقق منه من غير جهاز.
 *
 * قاعدة ملزمة في الملف ده: **مفيش حكم شرعي ولا قانوني مخترع**. البنود الثابتة بتقول إيه اللي
 * الورقة بتعمله، وبتوجّه للجهة المختصة في الحدود والأنصبة. اللي بيتغير بالنموذج هو بيانات
 * المستخدم بس.
 */
data class DocField(
    val key: String,
    val label: String,
    val required: Boolean,
    val numeric: Boolean = false,
    val multiline: Boolean = false,
    val hint: String = ""
)

data class DocTemplate(
    val id: String,
    val title: String,
    val summary: String,
    val fields: List<DocField>,
    /** بنود ثابتة في الورقة، بتتطبع بالحرف زي ما هي. */
    val clauses: List<String>,
    /** سطر التوقيعات. */
    val signatures: String
)

/** حالة الورقة وبيانات المراجعة. MONEY-24 بيطلب «حالة المسودة والمعتمد واسم المراجع». */
data class DocMeta(
    val approved: Boolean,
    val reviewer: String,
    val date: String,
    val place: String
) {
    val statusLabel: String get() = if (approved) "معتمد" else "مسودة"
}

object Docs {

    const val NOTE = "نموذج للاستعمال الشخصي، وليس استشارة قانونية ولا فتوى. راجع الجهة المختصة أو أهل العلم قبل التوقيع."

    val all: List<DocTemplate> = listOf(
        DocTemplate(
            id = "debt",
            title = "إقرار دين",
            summary = "إقرار بمبلغ في ذمة المُقر لصالح المُقر له، بمقداره وتاريخ استحقاقه.",
            fields = listOf(
                DocField("debtor", "اسم المُقر", required = true),
                DocField("creditor", "اسم المُقر له", required = true),
                DocField("amount", "المبلغ", required = true, numeric = true, hint = "أرقام فقط"),
                DocField("currency", "العملة", required = true, hint = "مثال: ج.م"),
                DocField("reason", "سبب الدين", required = false, multiline = true),
                DocField("due", "تاريخ الاستحقاق", required = false, hint = "مثال: 2027-01-31"),
                DocField("place", "مكان الإقرار", required = false),
                DocField("date", "تاريخ الإقرار", required = true),
                DocField("w1", "شاهد أول", required = false),
                DocField("w2", "شاهد ثانٍ", required = false)
            ),
            clauses = listOf(
                "المُقر يقر بأن المبلغ المذكور أعلاه في ذمته للمُقر له.",
                "يُسدَّد المبلغ في تاريخ الاستحقاق المذكور، أو عند الطلب لو التاريخ مَتْرك فاضي.",
                "حُرِّر هذا الإقرار برضا الطرفين، ولكل طرف نسخة."
            ),
            signatures = "توقيع المُقر: ..............        توقيع المُقر له: .............."
        ),
        DocTemplate(
            id = "wakala",
            title = "وكالة",
            summary = "توكيل شخص في أمر محدد، بحدوده ومدته.",
            fields = listOf(
                DocField("principal", "اسم الموكل", required = true),
                DocField("agent", "اسم الوكيل", required = true),
                DocField("subject", "موضوع الوكالة", required = true, multiline = true),
                DocField("limits", "حدود الوكالة وما يُستثنى منها", required = false, multiline = true),
                DocField("duration", "مدة الوكالة", required = false, hint = "مثال: سنة من تاريخه"),
                DocField("place", "مكان التحرير", required = false),
                DocField("date", "التاريخ", required = true)
            ),
            clauses = listOf(
                "الوكيل يتصرف في حدود ما ذُكر أعلاه فقط، وما يخرج عنه يحتاج توكيلًا جديدًا.",
                "للموكل عزل الوكيل وإبلاغه، وتنتهي الوكالة بانتهاء مدتها أو بوفاة الموكل.",
                "التوثيق الرسمي، لو احتاجه التصرف، يكون أمام الجهة المختصة."
            ),
            signatures = "توقيع الموكل: ..............        توقيع الوكيل: .............."
        ),
        DocTemplate(
            id = "waqf",
            title = "وقف",
            summary = "حبس مال وتسبيل منفعته على جهة أو مصرف مذكور.",
            fields = listOf(
                DocField("waqif", "اسم الواقف", required = true),
                DocField("asset", "المال الموقوف", required = true, multiline = true, hint = "وصف المال وحدوده"),
                DocField("purpose", "جهة الوقف أو مصرفه", required = true, multiline = true),
                DocField("nazir", "الناظر على الوقف", required = false),
                DocField("conditions", "شروط الواقف", required = false, multiline = true),
                DocField("place", "مكان التحرير", required = false),
                DocField("date", "التاريخ", required = true)
            ),
            clauses = listOf(
                "الوقف حبس الأصل وتسبيل المنفعة على الجهة المذكورة أعلاه.",
                "الناظر يلتزم بالمحافظة على الأصل، وصرف المنفعة فيما ذُكر.",
                "أي تعديل في المصرف أو الشروط يُكتب ويُلحق بهذه الورقة."
            ),
            signatures = "توقيع الواقف: ..............        توقيع الناظر: .............."
        ),
        DocTemplate(
            id = "wasiyya",
            title = "وصية",
            summary = "وصية بشيء معين أو بنسبة، وتحديد المنفذ.",
            fields = listOf(
                DocField("testator", "اسم الموصي", required = true),
                DocField("beneficiary", "الموصى له", required = true),
                DocField("bequest", "الموصى به", required = true, multiline = true),
                DocField("share", "نصيب الوصية", required = false, hint = "مبلغ أو نسبة"),
                DocField("executor", "الوصي المنفذ", required = false),
                DocField("date", "التاريخ", required = true),
                DocField("w1", "شاهد أول", required = false),
                DocField("w2", "شاهد ثانٍ", required = false)
            ),
            clauses = listOf(
                "الوصية تُنفَّذ بعد سداد الديون من التركة.",
                "الموصى به ونصيبه هما المذكوران أعلاه، وما لم يُذكر يرجع للاتفاق المكتوب بين الطرفين.",
                "حدود الوصية والمواريث تُراجع مع أهل العلم أو الجهة المختصة قبل التنفيذ."
            ),
            signatures = "توقيع الموصي: ..............        توقيع الشاهدين: .............."
        )
    )

    fun byId(id: String): DocTemplate? = all.firstOrNull { it.id == id }

    /** الحقول الناقصة من الحقول المطلوبة. القايمة الفاضية معناها الورقة جاهزة. */
    fun missing(t: DocTemplate, values: Map<String, String>): List<DocField> =
        t.fields.filter { it.required && values[it.key].isNullOrBlank() }

    /** المراجع مطلوب بس لما الورقة تبقى معتمدة، والمسودة بتتحفظ بلا مراجع. */
    fun missingFor(t: DocTemplate, values: Map<String, String>, meta: DocMeta): List<String> {
        val out = missing(t, values).map { it.label }.toMutableList()
        if (meta.approved && meta.reviewer.isBlank()) out.add("اسم المراجع")
        return out
    }

    /**
     * سطور الورقة بالترتيب اللي بتتطبع بيه. الحقل اللي مش مطلوب وفاضي بيتشال من الورقة
     * (مش بيتطبع «اختياري» جوه مستند رسمي)، لكن علامته بتفضل على الشاشة.
     */
    fun lines(t: DocTemplate, values: Map<String, String>, meta: DocMeta): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        if (meta.date.isNotBlank()) out.add("التاريخ" to meta.date)
        if (meta.place.isNotBlank()) out.add("المكان" to meta.place)
        out.add("الحالة" to meta.statusLabel)
        if (meta.approved && meta.reviewer.isNotBlank()) out.add("المراجع" to meta.reviewer)
        t.fields.forEach { f ->
            val v = values[f.key]?.trim().orEmpty()
            if (v.isNotEmpty()) out.add(f.label to v)
            else if (f.required) out.add(f.label to "..........")
        }
        return out
    }

    /** هل الحقل باين إنه مش مطلوب على الشاشة: اللافتة نفسها، مش لون بس. */
    fun fieldLabel(f: DocField): String = if (f.required) f.label + " *" else f.label + " (اختياري)"

    fun legend(): String = "* مطلوب. اللي مكتوب جنبه «اختياري» مش شرط، ولو سبته فاضي مش هيظهر في الورقة."
}
