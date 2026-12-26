package com.daftari.app.library

/**
 * أعداد الأذكار: **بيانات**، مش منطق. المصدر `dhikr-counts-v3.csv` (المدقق، ١٧ ديسمبر
 * ٢٠٢٦): ٦٨ سطر + سطرين قاعدة بيبدأوا بـ`#`. مفيش رقم هنا مستخرج من نص، ومفيش رقم
 * مخترع: `cap = null` = بلا عدد موثّق → عدّاد مفتوح.
 *
 * `kind`: session (بيتصفّر بعد الإتمام) · daily (بيتراكم طول اليوم) · open · banned.
 *
 * **المشتقات** (`<id>#1/#2/#3`): المدخل الأصلي بيتقسم كروت بعدد مشتقاته، والأصلي
 * نفسه **ما بيعرضش كارت** — وإلا المستخدم يشوف ٤ كروت لنفس الذكر.
 */
object DhikrCounts {

    /** صف واحد من الجدول. `note` بيظهر تحت الكارت لو الجدول وفّر سببًا (مثل «فعل النبي ﷺ»). */
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **`documented` اتضاف كحقل صريح.** قبل كده كان «مفيش عدّ» و«العدّ ١»
     * بيتخلطوا في نفس القيمة (`null` مقابل `1`)، فورد اليوم ما كانش يقدر يفرّق بين ذكر
     * موثّق مرة واحدة وذكر بلا عدّ أصلًا. القيمة الافتراضية `cap != null`، واللي عدّاده
     * منصوص في المصدر بيتحط له صف صريح.
     */
    data class Row(val cap: Int?, val kind: String, val note: String = "", val documented: Boolean = cap != null)

    val ROWS: Map<String, Row> = mapOf(
        // ٢٦ ديسمبر ٢٠٢٦ — عدّادات منصوصة في `count_note` جوّه الحزمة نفسها (مش مخترعة):
        // «ثلاث مرات» · «عشر مرات» · «أربع مرات» · «سبع مرات» · «مائة مرة».
        "hisn-033" to Row(3, "session", "ثلاث مرات — نصّ المصدر"),
        "hisn-041" to Row(3, "session", "ثلاث مرات — نصّ المصدر"),
        "hisn-072" to Row(10, "session", "عشر مرات بعد المغرب والصبح — نصّ المصدر"),
        "hisn-080" to Row(4, "session", "أربع مرات — نصّ المصدر"),
        "hisn-130" to Row(3, "session", "ثلاث مرات — نصّ المصدر"),
        "hisn-148" to Row(7, "session", "سبع مرات — نصّ المصدر"),
        "hisn-195" to Row(100, "session", "مائة مرة في المجلس — نصّ المصدر"),
        // آية الكرسي (v46 من الحزمة): «مرة واحدة» منصوصة في count_note.
        "dhikr-305" to Row(1, "daily", "مرة واحدة — نصّ المصدر"),
        "hisn-077" to Row(null, "open", ""),
        "hisn-078" to Row(null, "open", ""),
        "hisn-080" to Row(null, "open", ""),
        "hisn-081" to Row(null, "open", ""),
        "hisn-082" to Row(3, "session", ""),
        "hisn-083" to Row(7, "session", ""),
        "hisn-084" to Row(null, "open", ""),
        "hisn-085" to Row(null, "open", ""),
        "hisn-086" to Row(3, "session", ""),
        "hisn-087" to Row(3, "session", ""),
        "hisn-088" to Row(null, "open", ""),
        "hisn-089" to Row(null, "open", ""),
        "hisn-090" to Row(null, "open", ""),
        "hisn-091" to Row(100, "session", ""),
        "hisn-094" to Row(3, "session", ""),
        "hisn-095" to Row(null, "open", ""),
        "hisn-096" to Row(100, "daily", ""),
        "hisn-097" to Row(null, "open", ""),
        "hisn-098" to Row(10, "session", ""),
        "hisn-075" to Row(null, "open", ""),
        "hisn-076" to Row(null, "open", ""),
        "hisn-079" to Row(null, "open", ""),
        "hisn-092" to Row(null, "open", ""),
        "hisn-093" to Row(null, "open", ""),
        "hisn-101" to Row(null, "open", ""),
        "hisn-102" to Row(null, "open", ""),
        "hisn-103" to Row(null, "open", ""),
        "hisn-104" to Row(null, "open", ""),
        "hisn-105" to Row(null, "open", ""),
        "hisn-106" to Row(null, "open", "مرجع — بيتعرض كـ3 كروت من المشتقات"),
        "hisn-106#1" to Row(33, "session", "مشتق — المقطع 1 من 3"),
        "hisn-106#2" to Row(33, "session", "مشتق — المقطع 2 من 3"),
        "hisn-106#3" to Row(34, "session", "مشتق — المقطع 3 من 3"),
        "hisn-107" to Row(null, "open", ""),
        "hisn-108" to Row(null, "open", ""),
        "hisn-110" to Row(null, "open", ""),
        "hisn-099" to Row(null, "open", ""),
        "hisn-100" to Row(null, "open", ""),
        "hisn-109" to Row(null, "open", ""),
        "hisn-111" to Row(null, "open", ""),
        "hisn-066" to Row(3, "session", ""),
        "hisn-068" to Row(null, "open", ""),
        "hisn-069" to Row(100, "session", "33+33+33 ثم تمام المائة"),
        "hisn-070" to Row(null, "open", ""),
        "hisn-071" to Row(null, "open", ""),
        "hisn-072" to Row(10, "session", ""),
        "hisn-073" to Row(null, "open", ""),
        "hisn-067" to Row(3, "session", ""),
        "hisn-254" to Row(100, "daily", ""),
        "hisn-255" to Row(100, "daily", ""),
        "hisn-256" to Row(null, "open", ""),
        "hisn-257" to Row(null, "open", ""),
        "hisn-258" to Row(null, "open", ""),
        "hisn-259" to Row(null, "open", ""),
        "hisn-260" to Row(null, "open", ""),
        "hisn-261" to Row(null, "open", ""),
        "hisn-262" to Row(null, "open", ""),
        "hisn-263" to Row(null, "open", ""),
        "hisn-264" to Row(null, "open", ""),
        "hisn-265" to Row(null, "open", ""),
        "dhikr-055" to Row(100, "session", "الرقم يحتاج تثبيت على الترقيم القياسي"),
        "dhikr-056" to Row(100, "daily", "الرقم يحتاج تثبيت على الترقيم القياسي"),
        "dhikr-057" to Row(null, "open", ""),
        "dhikr-061" to Row(100, "session", "الرقم يحتاج تثبيت على الترقيم القياسي"),
        "hisn-249" to Row(null, "banned", "— (فعل النبي ﷺ: «أتوب إليه في اليوم مائة مرة»)"),
        "hisn-253" to Row(null, "banned", "— (فعل النبي ﷺ: «أستغفر الله في اليوم مائة مرة»)"),
        "hisn-195" to Row(null, "banned", "— (فعل النبي ﷺ: «كان يُعَدّ له في المجلس مائة»)"),
        "hisn-130" to Row(3, "session", "الرقم يحتاج تثبيت على الترقيم القياسي — الإسناد في الحزمة: الأدب المفرد 708، وصحيح الأدب المفرد للألباني 546"),
    )

    /** الذكر مش في الجدول = بلا عدد (مش «صفر» ولا «١»). */
    fun of(id: String): Row = ROWS[id] ?: Row(null, "open", "")

    /** مشتقات المدخل بالترتيب (`#1`, `#2`, …). فاضية لو مفيش مشتقات. */
    fun derived(id: String): List<Row> = (1..9).mapNotNull { ROWS["$id#$it"] }

    /** المدخل له مشتقات؟ لو أه، الأصلي ما بيعرضش كارت. */
    fun hasDerived(id: String): Boolean = ROWS.containsKey("$id#1")
}
