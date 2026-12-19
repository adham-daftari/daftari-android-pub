package com.daftari.app.build.sys

import android.content.Context

/**
 * SYS-55 + ITM-0351 — لغات الواجهة والاتجاه.
 *
 * اللي كان: عربي وRTL بس؛ إنجليزي لأ. اللي هنا: محرك لغة واحد — رمز اللغة،
 * اتجاهها، ومفاتيح ترجمة لكل لغة. **الترجمة نفسها مش بتتخترع**: العربي والإنجليزي
 * مكتوبين، والستة الباقية معلَّمة `TODO(ترجمة)` لحد ما مترجم يكتبها.
 *
 * الأرقام: النظامان موجودين في التطبيق فعلًا (`Prefs.arabicDigits`) — غربية 123
 * وهندية ٠١٢٣ — والشاشة بتعرض الفرق على نفس النص.
 */
object SysBLang {

    class Loc(val code: String, val name: String, val rtl: Boolean, val status: String)

    /** اللغات الثمانية المطلوبة بالبند، بترتيبها. */
    val locales: List<Loc> = listOf(
        Loc("ar", "العربية", true, "معتمد"),
        Loc("en", "English", false, "جزئي — مفاتيح الواجهة بس"),
        Loc("tr", "Türkçe", false, "الترجمة لسه مش موجودة"),
        Loc("ur", "اردو", true, "الترجمة لسه مش موجودة"),
        Loc("id", "Bahasa Indonesia", false, "الترجمة لسه مش موجودة"),
        Loc("fr", "Français", false, "الترجمة لسه مش موجودة"),
        Loc("bn", "বাংলা", false, "الترجمة لسه مش موجودة"),
        Loc("ms", "Bahasa Melayu", false, "الترجمة لسه مش موجودة")
    )

    const val KEY = "s351_locale"

    fun code(c: Context): String = S.prefs(c).get(KEY, "ar")
    fun setCode(c: Context, code: String) { S.prefs(c).put(KEY, code) }
    fun rtl(c: Context): Boolean = locales.firstOrNull { it.code == code(c) }?.rtl ?: true
    fun dir(c: Context): String = if (rtl(c)) "RTL" else "LTR"

    /** مفاتيح الواجهة اللي المحرك بيعرفها — العربي والإنجليزي مكتوبين. */
    private val ar = mapOf(
        "ok" to "تمام",
        "cancel" to "إلغاء",
        "save" to "حفظ",
        "retry" to "جرّب تاني",
        "search" to "بحث",
        "settings" to "الإعدادات",
        "empty" to "مفيش حاجة هنا لسه",
        "error" to "حصلت مشكلة",
        "loading" to "بيحمّل…",
        "offline" to "بلا شبكة"
    )

    private val en = mapOf(
        "ok" to "OK",
        "cancel" to "Cancel",
        "save" to "Save",
        "retry" to "Try again",
        "search" to "Search",
        "settings" to "Settings",
        "empty" to "Nothing here yet",
        "error" to "Something went wrong",
        "loading" to "Loading…",
        "offline" to "Offline"
    )

    fun keys(): List<String> = ar.keys.toList()

    /** قيمة المفتاح بالعربي / بالإنجليزي — للعرض جنب بعضه. */
    fun arOf(key: String): String = ar[key] ?: ""
    fun enOf(key: String): String = en[key] ?: ""

    /** الترجمة: اللغة الحالية، وإلا العربي (مش الإنجليزي — العربي هو الأصل). */
    fun t(c: Context, key: String): String {
        val code = code(c)
        if (code == "en") return en[key] ?: ar[key] ?: key
        return ar[key] ?: key
    }

    /** كم مفتاح مترجم فعلًا لكل لغة. */
    fun coverage(code: String): Int = when (code) {
        "ar" -> ar.size
        "en" -> en.size
        else -> 0
    }

    fun totalKeys(): Int = ar.size
}
