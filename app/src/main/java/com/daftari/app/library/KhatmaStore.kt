package com.daftari.app.library

import android.content.Context

/**
 * تخزين صفحات الختمة اللي المستخدم علّمها. الصفحة هي وحدة التقدّم، فالمخزَّن **مجموعة صفحات**
 * بس (1..604) في SharedPreferences كنطاقات مضغوطة ("1-5,7,9-12") — 604 صفحة بحد أقصى،
 * فالحجم صغير ومقروء، ومفيش قاعدة بيانات جديدة.
 *
 * الجزء والحزب والربع ما بيتخزنوش: بيتحسبوا من الصفحات المكتملة وقت العرض.
 */
class KhatmaStore(ctx: Context) {

    private val sp = ctx.applicationContext.getSharedPreferences("daftari_khatma", Context.MODE_PRIVATE)

    /** أيام الخطة (0 = مفيش خطة). */
    var planDays: Int
        get() = sp.getInt("plan_days", 0)
        set(v) { sp.edit().putInt("plan_days", v).apply() }

    /** يوم بداية الخطة (epochDay) عشان نعرف إحنا في يوم كام. */
    var startEpochDay: Long
        get() = sp.getLong("start_epoch_day", 0L)
        set(v) { sp.edit().putLong("start_epoch_day", v).apply() }

    fun donePages(): Set<Int> = decode(sp.getString("done_pages", "") ?: "")

    fun setDone(page: Int, done: Boolean) {
        val s = donePages().toMutableSet()
        if (done) s.add(page) else s.remove(page)
        save(s)
    }

    fun setDone(pages: Collection<Int>, done: Boolean) = save(applyMark(donePages(), pages, done))

    fun reset() = sp.edit().remove("done_pages").apply()

    /** كتابة المجموعة كاملة (الترحيل والتوحيد). */
    fun setAll(pages: Collection<Int>) = save(pages.filter { it in 1..Khatma.TOTAL_PAGES }.toSet())

    /** علامة الترحيل: توحيد المخزنين بيتعمل مرة واحدة بس. */
    var migrated: Boolean
        get() = sp.getBoolean("migrated_union_v1", false)
        set(v) { sp.edit().putBoolean("migrated_union_v1", v).apply() }

    /**
     * عدد الختمات اللي أُتمّت **بالصفحات** (٦٠٤ صفحة معلّمة).
     * ⚠ ده مش `Prefs.khatmaCount` — داك عدّاد **آيات** لميزة «ختمة عند فتح القفل»، وبيتعرض
     * باسم «الختمات المكتملة». الاتنين مالهمش علاقة، وكل واحد له اسمه.
     */
    var pagesDone: Int
        get() = sp.getInt("pages_done", 0)
        set(v) { sp.edit().putInt("pages_done", v.coerceAtLeast(0)).apply() }

    private fun save(s: Set<Int>) {
        sp.edit().putString("done_pages", encode(s)).apply()
    }

    companion object {
        /** المنطق النقي: تعليم/فك تعليم مجموعة صفحات على مجموعة حالية. الكتابة برّه. */
        fun applyMark(done: Set<Int>, pages: Collection<Int>, mark: Boolean): Set<Int> {
            val s = done.toMutableSet()
            if (mark) s.addAll(pages) else s.removeAll(pages.toSet())
            return s
        }

        /** "1-5,7,9-12" ← مجموعة صفحات. */
        fun encode(pages: Set<Int>): String {
            if (pages.isEmpty()) return ""
            val sorted = pages.filter { it >= 1 }.sorted()
            val sb = StringBuilder()
            var i = 0
            while (i < sorted.size) {
                var j = i
                while (j + 1 < sorted.size && sorted[j + 1] == sorted[j] + 1) j++
                if (sb.isNotEmpty()) sb.append(',')
                sb.append(sorted[i])
                if (j > i) sb.append('-').append(sorted[j])
                i = j + 1
            }
            return sb.toString()
        }

        /**
         * أطول بادئة معلّمة: أكبر n بحيث كل الصفحات من 1 لـn معلّمة (0 لو مفيش).
         * **مش مخزّنة** — بتتحسب من المجموعة كل مرة، عشان ميبقاش فيه رقم تاني ممكن يختلف.
         */
        fun prefix(pages: Set<Int>): Int {
            var n = 0
            while (pages.contains(n + 1)) n++
            return n
        }

        fun decode(s: String): Set<Int> {
            if (s.isBlank()) return emptySet()
            val out = HashSet<Int>()
            for (part in s.split(',')) {
                if (part.isBlank()) continue
                val dash = part.indexOf('-')
                if (dash < 0) part.trim().toIntOrNull()?.let { out.add(it) }
                else {
                    val a = part.substring(0, dash).trim().toIntOrNull() ?: continue
                    val b = part.substring(dash + 1).trim().toIntOrNull() ?: continue
                    for (p in a..b) out.add(p)
                }
            }
            return out
        }
    }
}
