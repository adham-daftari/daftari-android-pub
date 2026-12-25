package com.daftari.app.library

import org.json.JSONObject

/**
 * صفحات تفسير ابن كثير: تحويل ملف السورة إلى صفوف، وحالة «مش محمّل» برسالة.
 *
 * **١٤ ديسمبر ٢٠٢٦:** لما الملف مش موجود كانت الشاشة بتعرض فقرة ترخيص ويكي مصدر وبس —
 * صفحة فاضية من غير رسالة، والمستخدم بيفتكر التطبيق بايظ. الصفحة الفاضية أسوأ من
 * رسالة «مش موجود»: دي بتقول «مفيش حاجة هنا» والتانية بتقول «حصل عطل».
 */
object TafsirPages {

    const val MISSING_TITLE = "تعذّر فتح تفسير هذه السورة"

    const val MISSING_BODY =
        "ملف تفسير السورة موجود في النسخة لكن ما اتقريش — ده عطل قراءة مش تفسير ناقص. " +
            "جرّب تفتح السورة تاني، ولو فضلت المشكلة سجّلها من «سجل التصحيحات». " +
            "الآيات نفسها كاملة، وتقدر تقرا التفسير الميسر من قائمة التفاسير."

    /** الصفوف اللي تتعرض لما السورة مش موجودة: عنوان صريح + سبب + طريق رجوع. */
    fun missing(onBack: () -> Unit): List<LibRow> = listOf(
        LibRow(3, MISSING_TITLE),
        LibRow(4, MISSING_BODY),
        LibRow(2, "رجوع إلى قائمة السور", "التفاسير المتاحة") { onBack() }
    )

    /** الملف نفسه مش في الحزمة: رسالة تقول الحقيقة، مش «موجود وما اتقريش». */
    fun notInPackage(path: String, onBack: () -> Unit): List<LibRow> = listOf(
        LibRow(3, "تفسير السورة مش في النسخة"),
        LibRow(4, "الملف " + path + " مش موجود في حزمة التطبيق، فمفيش تفسير لهذه السورة هنا. " +
            "الآيات نفسها كاملة، وتقدر تقرا التفسير الميسر من قائمة التفاسير."),
        LibRow(2, "رجوع إلى قائمة السور", "التفاسير المتاحة") { onBack() }
    )

    /** بيرجّع null لو الملف مش مقروء أو مش صالح — والقرار بعدها لمين نادى. */
    fun parse(text: String): List<LibRow>? = try {
        val js = JSONObject(text)
        val secs = js.getJSONArray("sections")
        val out = ArrayList<LibRow>(secs.length() * 2 + 1)
        out.add(LibRow(1, LibNote.TAFSIR))
        for (k in 0 until secs.length()) {
            val o = secs.getJSONObject(k)
            val n = o.optInt("n", 0)
            val h = o.optString("h", "")
            if (h.isNotBlank()) out.add(LibRow(3, h, if (n > 0) "الآية " + com.daftari.app.U.digits("$n") else ""))
            val b = o.optString("b", "")
            if (b.isNotBlank()) out.add(LibRow(4, b))
        }
        if (out.size <= 1) null else out
    } catch (e: Throwable) {
        com.daftari.app.CrashGuard.log(e); null
    }
}
