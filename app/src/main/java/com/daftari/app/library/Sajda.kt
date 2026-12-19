package com.daftari.app.library

import android.content.Context

/**
 * مواضع السجدة الخمسة عشر من نفس طبعة المصحف (المدينة 1441هـ).
 *
 * السجدة **مش عمود في سجلات المكتبة**؛ بتتربط بالـ(سورة، آية). البيانات من ملف مستقل
 * متحقق، والموضع بيُعرض بعد آخر كلمة في الآية زي المطبوع — من غير أي نص من عندنا.
 */
object Sajda {

    data class At(val surah: Int, val ayah: Int, val page: Int)

    fun all(ctx: Context): List<At> {
      try {
        val txt = ctx.assets.open("khatma/sajda.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = com.daftari.app.mushaf.core.JsonParser.parse(txt).asObj("مواضع السجدة")
        val arr = root["sajdas"] as? com.daftari.app.mushaf.core.Json.Arr ?: return emptyList()
        return arr.items.mapNotNull { e ->
            val o = e as? com.daftari.app.mushaf.core.Json.Obj ?: return@mapNotNull null
            fun n(k: String) = (o[k] as? com.daftari.app.mushaf.core.Json.Num)?.value?.toInt()
            val s = n("s") ?: return@mapNotNull null
            val a = n("a") ?: return@mapNotNull null
            val p = n("p") ?: return@mapNotNull null
            At(s, a, p)
        }
      } catch (e: Throwable) { return emptyList() }
    }

    /** هل الآية دي موضع سجدة؟ */
    fun isSajda(list: List<At>, surah: Int, ayah: Int): Boolean = list.any { it.surah == surah && it.ayah == ayah }

    /** مواضع السجدة في صفحة معيّنة. */
    fun onPage(list: List<At>, page: Int): List<At> = list.filter { it.page == page }
}
