package com.daftari.app.library

import android.content.Context

/**
 * خطة الختمة. وحدة التقدّم **الصفحة** (1..604) — هي اللي المستخدم شايفها وبيعلّمها.
 * الجزء والحزب والربع **مشتقين** من خريطة الطبعة ومعروضين، مش مخزّنين ومش وحدات تقدّم:
 * الصفحة بتقطع الربع (168 صفحة من 604 بتلمس ربعين)، فلو خزّنّا الأرباع كنا هنخمّن.
 *
 * البيانات من `assets/khatma/pages.json` المستخرجة من `quran-6236-juz-hizb-werd-v2`
 * (sha256 26206fe932894b0a49d02b8de32a1933c06f50975c2e19e37781042da0dc0184).
 */
object Khatma {

    const val TOTAL_PAGES = 604
    const val TOTAL_RUBS = 240
    const val TOTAL_JUZ = 30

    /**
     * [juzs] قائمة مش رقم واحد: الصفحة ممكن تلمس جزئين (قِسناها: 4 صفحات من 604 — 62، 121،
     * 201، 502). لو خزّنّا جزء واحد للصفحة، الجزء اللي بيقطع على صفحة مش هيخلص أبدًا.
     */
    data class PageInfo(val page: Int, val juzs: List<Int>, val rubs: List<Int>) {
        val juz: Int get() = juzs.firstOrNull() ?: 0
    }

    /** خريطة الصفحات من الأصل. */
    fun pages(ctx: Context): List<PageInfo> {
      try {
        val txt = ctx.assets.open("khatma/pages.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = com.daftari.app.mushaf.core.JsonParser.parse(txt).asObj("خريطة الصفحات")
        val arr = root["pages"] as? com.daftari.app.mushaf.core.Json.Arr ?: return emptyList()
        return arr.items.mapNotNull { e ->
            val o = e as? com.daftari.app.mushaf.core.Json.Obj ?: return@mapNotNull null
            val p = (o["p"] as? com.daftari.app.mushaf.core.Json.Num)?.value?.toInt() ?: return@mapNotNull null
            val js = (o["j"] as? com.daftari.app.mushaf.core.Json.Arr)?.items?.mapNotNull { (it as? com.daftari.app.mushaf.core.Json.Num)?.value?.toInt() } ?: emptyList()
            val rs = (o["r"] as? com.daftari.app.mushaf.core.Json.Arr)?.items?.mapNotNull { (it as? com.daftari.app.mushaf.core.Json.Num)?.value?.toInt() } ?: emptyList()
            PageInfo(p, js, rs)
        }
      } catch (e: Throwable) { return emptyList() }
    }

    /**
     * توزيع الأرباع على الأيام. القسمة مش دايمًا نضيفة (240 ÷ 90 = 2.67)، فبنوزّع بالباقي
     * الأكبر: أيام كاملة + يوم زيادة على أول (الباقي) يوم. **مينفعش نقرّب لـ3 كل يوم** لأن
     * الختمة هتخلص قبل الميعاد.
     */
    fun plan(days: Int): List<Int> {
        if (days <= 0) return emptyList()
        val base = TOTAL_RUBS / days
        val extra = TOTAL_RUBS % days
        return (0 until days).map { if (it < extra) base + 1 else base }
    }

    /** صفحات اليوم رقم [dayIndex] (0-based) في خطة أيامها [days]. */
    fun pagesOfDay(pages: List<PageInfo>, days: Int, dayIndex: Int): Int {
        if (pages.isEmpty()) return 0
        return (TOTAL_PAGES.toLong() * (dayIndex + 1) / days - TOTAL_PAGES.toLong() * dayIndex / days).toInt()
    }

    /** الأرباع اللي خلصت: الربع بيخلص لما كل صفحاته تخلص. */
    fun doneRubs(pages: List<PageInfo>, donePages: Set<Int>): Set<Int> {
        val need = HashMap<Int, MutableList<Int>>()
        for (p in pages) for (r in p.rubs) need.getOrPut(r) { ArrayList() }.add(p.page)
        return need.filterValues { ps -> ps.all { it in donePages } }.keys
    }

    /** الأجزاء اللي خلصت: الجزء بيخلص لما كل صفحاته تخلص (بما فيها الصفحات المشتركة). */
    fun doneJuz(pages: List<PageInfo>, donePages: Set<Int>): Set<Int> =
        pagesForJuz(pages, null).filterValues { ps -> ps.all { it in donePages } }.keys

    /** صفحات كل جزء (أو جزء واحد لو [juz] مش null). */
    fun pagesForJuz(pages: List<PageInfo>, juz: Int?): Map<Int, List<Int>> {
        val need = HashMap<Int, MutableList<Int>>()
        for (p in pages) for (j in p.juzs) {
            if (juz == null || j == juz) need.getOrPut(j) { ArrayList() }.add(p.page)
        }
        return need
    }

    fun pagesForRub(pages: List<PageInfo>, rub: Int): List<Int> = pages.filter { rub in it.rubs }.map { it.page }

    fun pagesForHezb(pages: List<PageInfo>, hezb: Int): List<Int> =
        pages.filter { it.rubs.any { r -> (r + 3) / 4 == hezb } }.map { it.page }

    /** صفحات مجموعة أرباع (نطاق متصل) — دي اللي بتتحسب لهدف اليوم. */
    fun pagesForRubs(pages: List<PageInfo>, firstRub: Int, count: Int): List<Int> {
        val last = firstRub + count - 1
        return pages.filter { p -> p.rubs.any { it in firstRub..last } }.map { it.page }
    }
}
