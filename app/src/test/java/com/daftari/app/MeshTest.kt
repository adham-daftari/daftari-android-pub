package com.daftari.app

import com.daftari.app.ui.design.MeshLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** نسيج «المشربية الحية» (البند ٣ من ضياء): الوحدة الهندسية، الحركة المحدودة، وحارس الإطارات. */
class MeshTest {

    @Test
    fun unitIsGeometricAndInsideTheCell() {
        val u = MeshLogic.unit
        assertTrue("الوحدة نجمة ثمانية من مربعين", u.size == 8)
        for (s in u) {
            assertTrue("إحداثي خارج الخلية: $s", s.x1 in -0.01f..1.01f && s.y1 in -0.01f..1.01f)
            assertTrue("إحداثي خارج الخلية: $s", s.x2 in -0.01f..1.01f && s.y2 in -0.01f..1.01f)
            assertTrue("قطعة خط فارغة", s.x1 != s.x2 || s.y1 != s.y2)
        }
    }

    @Test
    fun unitIsSymmetricAboutTheCentre() {
        // تماثل الوحدة حوالين مركز الخلية: لكل نقطة فيه نقطة مقابلة
        val pts = MeshLogic.unit.flatMap { listOf(it.x1 to it.y1, it.x2 to it.y2) }
        for ((x, y) in pts) {
            val mx = 1f - x
            val my = 1f - y
            val found = pts.any { (px, py) -> kotlin.math.abs(px - mx) < 0.002f && kotlin.math.abs(py - my) < 0.002f }
            assertTrue("مفيش نقطة مقابلة للنقطة ($x,$y)", found)
        }
    }

    @Test
    fun latticeRepeatsTheUnitWithoutOverflow() {
        val cell = 100f
        val segs = MeshLogic.lattice(3, 2, cell, 5f, 7f)
        assertEquals(MeshLogic.unit.size * 6, segs.size)
        for (s in segs) {
            assertTrue("خارج الشبكة: $s", s.x1 >= -1f && s.y1 >= -1f)
            assertTrue("خارج الشبكة: $s", s.x2 <= 3 * cell + 1f && s.y2 <= 2 * cell + 1f)
        }
        assertEquals("شبكة صفرية لازم ترجع فاضي", 0, MeshLogic.lattice(0, 5, cell, 0f, 0f).size)
    }

    @Test
    fun offsetIsCappedAndGrowsWithScroll() {
        val cell = 96f
        val (small, _) = MeshLogic.offset(10f, 0f, 0f, cell)
        val (big, _) = MeshLogic.offset(400f, 0f, 0f, cell)
        assertTrue("الإزاحة لازم تزيد مع التمرير", big > small)
        val (huge, hugeY) = MeshLogic.offset(100_000f, 1f, -1f, cell)
        val cap = cell * 0.32f
        assertTrue("الإزاحة لازم تكون محدودة", kotlin.math.abs(huge) <= cap + 0.01f)
        assertTrue("الإزاحة لازم تكون محدودة", kotlin.math.abs(hugeY) <= cap + 0.01f)
    }

    @Test
    fun stillModeCoversReduceMotionAndPowerSaving() {
        assertFalse(MeshLogic.still(false, false))
        assertTrue(MeshLogic.still(true, false))
        assertTrue(MeshLogic.still(false, true))
        assertTrue(MeshLogic.still(true, true))
    }

    @Test
    fun strokeAlphaIsTheSameInBothModes() {
        // تباين النص ما بيتغيرش بين الوضع المتحرك والساكن
        val a = MeshLogic.strokeAlpha()
        assertTrue("الشفافية لازم تكون خفيفة جدًا", a in 1..60)
        assertEquals(a, MeshLogic.strokeAlpha())
    }

    @Test
    fun frameGuardIgnoresWarmupThenStopsOnRegression() {
        val g = MeshLogic.FrameGuard(budgetMs = 20.0, warmup = 5, window = 10)
        // فترة تسخين بطيئة: ما توقفش
        repeat(5) { assertFalse(g.sample(120.0)) }
        assertFalse(g.stopped)
        // إطارات سليمة بعد التسخين
        repeat(12) { assertFalse(g.sample(16.0)) }
        assertFalse(g.stopped)
        // تراجع مستمر: لازم توقف
        var stopped = false
        repeat(10) { if (g.sample(40.0)) stopped = true }
        assertTrue("لازم الحركة تقف عند التراجع", stopped)
        assertTrue(g.stopped)
        assertTrue("لازم يكون فيه سبب مكتوب", g.reason.isNotBlank())
        // التوقف ثابت
        assertTrue(g.sample(16.0))
    }

    @Test
    fun frameGuardStopsOnASingleLongFrame() {
        val g = MeshLogic.FrameGuard(budgetMs = 20.0, warmup = 3, window = 10)
        repeat(4) { g.sample(16.0) }
        assertTrue("إطار طويل جدًا لازم يوقف الحركة", g.sample(200.0))
        assertTrue(g.stopped)
    }

    @Test
    fun frameGuardResetGivesAFreshStart() {
        val g = MeshLogic.FrameGuard(budgetMs = 20.0, warmup = 2, window = 5)
        repeat(4) { g.sample(16.0) }
        g.sample(300.0)
        assertTrue(g.stopped)
        g.reset()
        assertFalse(g.stopped)
        assertEquals("", g.reason)
        assertFalse(g.sample(16.0))
    }
}
