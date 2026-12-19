package com.daftari.app.quran

import com.daftari.app.mushaf.core.PageTurn

/**
 * كاش نص الصفحات للمسار النصي (كثافة ١×) — يستخدم رياضيات [PageTurn] نفسها اللي بيدير بها
 * محرك المصحف التقليب، بدل ما يبقى للمسارين قاعدتين مختلفتين.
 *
 * المشكلة اللي بيحلها: `buildPage` بتتندَه وقت ربط الصفحة بالشاشة، فالصفحة الجديدة بتوصل
 * فاضية لحظة وبعدها يظهر النص. الكاش بيجهّز الجارين في اتجاه القراءة قبل ما توصلهما العين.
 *
 * القاعدة: مفيش بناء إلا لصفحة داخلة في نطاق [PageTurn.preloadPages] حول الصفحة الحالية،
 * فالذاكرة بتفضل ثابتة مهما قرأ المستخدم.
 */
class TextPageCache(
    private val lastPage: Int = 604,
    private val radius: Int = 1,
    private val build: (Int) -> CharSequence
) {

    private val pages = LinkedHashMap<Int, CharSequence>()

    /** عدد مرات البناء الفعلي — الاختبار بيقيسه، والشاشة مش بتستخدمه. */
    var builds: Int = 0
        private set

    /** نص الصفحة: من الكاش لو موجود، وإلا بيتبني مرة واحدة. */
    fun get(page: Int): CharSequence {
        pages[page]?.let { return it }
        val fresh = build(page)
        builds++
        pages[page] = fresh
        trim(page)
        return fresh
    }

    /**
     * يجهّز الجيران حول الصفحة الحالية. [towards] اتجاه القراءة (+1 للأمام، -1 للخلف)
     * زي ما [PageTurn.preloadPages] بتفهمه، فالجار اللي جاي هو اللي بيتبني الأول.
     */
    fun prefetch(current: Int, towards: Int = 0) {
        for (p in PageTurn.preloadPages(current, lastPage, radius, towards)) {
            if (!pages.containsKey(p)) {
                pages[p] = build(p)
                builds++
            }
        }
        trim(current)
    }

    /** الصفحات المحفوظة دلوقتي — للاختبار. */
    fun cached(): List<Int> = pages.keys.toList()

    fun size(): Int = pages.size

    /** تفريغ الكاش — ألوان التجويد بتتبني مع النص وبتعتمد على الحجم، فتغيير الحجم بيلغيها. */
    fun clear() { pages.clear() }

    /** بيسيب نطاق [PageTurn.preloadPages] بس، فأي صفحة بعيدة بتتشال. */
    private fun trim(current: Int) {
        val keep = PageTurn.preloadPages(current, lastPage, radius, 0).toSet()
        val it = pages.keys.iterator()
        while (it.hasNext()) if (it.next() !in keep) it.remove()
    }
}
