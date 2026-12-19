package com.daftari.app

import com.daftari.app.quran.TextPageCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المسار النصي (كثافة ١×) بيستخدم رياضيات PageTurn نفسها اللي محرك المصحف بيدير بها التقليب.
 *
 * الاختبار بيثبت تلات حاجات: الجار في اتجاه القراءة بيتجهّز، الصفحة المتجهّزة مش بتتبني تاني
 * (وده اللي بيمنع الفلاشة الفاضية عند التقليب)، والصفحة البعيدة بتتشال فالذاكرة بتفضل ثابتة.
 */
class TextPageCacheTest {

    private var built = ArrayList<Int>()

    private fun cache(radius: Int = 1) = TextPageCache(604, radius) { p -> built.add(p); "صفحة $p" }

    @Test
    fun prefetchBuildsTheNeighbourInTheReadingDirection() {
        val c = cache()
        c.prefetch(10, 1)
        assertEquals("الصفحة والجارين حوالينها", listOf(10, 11, 9), c.cached())
        assertEquals("الصفحة الحالية وجاراها", 3, c.builds)
        assertTrue(11 in built)
    }

    @Test
    fun aPageAlreadyBuiltIsNotBuiltAgain() {
        val c = cache()
        c.get(10)
        val first = c.builds
        c.get(10)
        assertEquals("مفيش بناء تاني لنفس الصفحة", first, c.builds)
        c.prefetch(10, 1)
        assertEquals("الصفحة نفسها ما اتبنتش تاني، والجارين بس هما الجديد", first + 2, c.builds)
        assertEquals("صفحة ١٠ اتبنت مرة واحدة", 1, built.count { it == 10 })
    }

    @Test
    fun movingAwayDropsThePagesOutOfRange() {
        val c = cache()
        c.prefetch(10, 1)
        c.prefetch(20, 1)
        assertEquals("نطاق ٢٠ بس", listOf(20, 21, 19), c.cached())
    }

    @Test
    fun theEdgesDoNotEscapeTheMushaf() {
        val c = cache()
        c.prefetch(1, -1)
        assertEquals("مفيش صفحة صفر", listOf(1, 2), c.cached())
        val e = cache()
        e.prefetch(604, 1)
        assertEquals("مفيش صفحة ٦٠٥", listOf(604, 603), e.cached())
    }
}
