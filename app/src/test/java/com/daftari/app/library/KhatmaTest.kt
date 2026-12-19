package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class KhatmaTest {

    @Test fun planDistributesExactly() {
        for (d in listOf(30, 60, 90, 7, 45, 100)) {
            val p = Khatma.plan(d)
            assertEquals("عدد أيام الخطة $d", d, p.size)
            assertEquals("مجموع الأرباع لازم 240 للخطة $d", 240, p.sum())
            assertTrue("مفيش يوم بصفر ربع في $d", p.all { it > 0 })
            assertTrue("الفرق بين أطول وأقصر يوم ما يزيدش عن ربع في $d", (p.max() - p.min()) <= 1)
        }
        assertEquals("30 يوم = 8 أرباع كل يوم", List(30) { 8 }, Khatma.plan(30))
        assertEquals("60 يوم = 4 أرباع كل يوم", List(60) { 4 }, Khatma.plan(60))
        val p90 = Khatma.plan(90)
        assertEquals("90 يوم: 60 يوم بثلاثة", 60, p90.count { it == 3 })
        assertEquals("90 يوم: 30 يوم باتنين", 30, p90.count { it == 2 })
        println("PLAN90 first10=${p90.take(10)} last5=${p90.takeLast(5)} sum=${p90.sum()}")
    }

    @Test fun mapMatchesTheVerifiedData() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pages = Khatma.pages(ctx)
        assertEquals("عدد الصفحات", 604, pages.size)
        assertEquals("أول صفحة", 1, pages.first().page)
        assertEquals("آخر صفحة", 604, pages.last().page)
        assertEquals("أجزاء", 30, pages.flatMap { it.juzs }.distinct().size)
        assertEquals("صفحات بتلمس جزئين", 4, pages.count { it.juzs.size > 1 })
        val allRubs = pages.flatMap { it.rubs }.distinct()
        assertEquals("كل الأرباع من 1 لـ240 موجودة", 240, allRubs.size)
        assertEquals("أصغر ربع", 1, allRubs.min())
        assertEquals("أكبر ربع", 240, allRubs.max())
        assertEquals("صفحات بتلمس ربعين", 168, pages.count { it.rubs.size > 1 })
        println("MAP pages=${pages.size} multiRub=${pages.count { it.rubs.size > 1 }}")
    }

    /**
     * سؤال «دوس الزر وشوف»: صفحات الجزء 1 = 21، ولو علّمتهم كلهم الجزء يبقى خالص.
     * ولو ظهر جزء بيقطع على صفحة (4 صفحات بتلمس جزئين)، الصفحة محسوبة على الجزئين.
     */
    @Test fun markingAJuzReallyCompletesIt() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pages = Khatma.pages(ctx)
        val j1 = Khatma.pagesForJuz(pages, 1)[1] ?: emptyList()
        assertEquals("صفحات الجزء 1", 21, j1.size)
        val done = Khatma.doneJuz(pages, j1.toSet())
        assertTrue("الجزء 1 بيخلص لما صفحاته الـ21 تتعلّم", 1 in done)
        assertFalse("والجزء 2 لسه", 2 in done)

        // صفحة مشتركة بين جزئين: لو الجزء 1 فيه صفحة مشتركة ما بيتحسبش خالص
        val shared = pages.filter { it.juzs.size > 1 }
        assertTrue("فيه صفحات مشتركة", shared.isNotEmpty())
        val sp = shared.first()
        val owner = sp.juzs
        assertTrue("الصفحة المشتركة محسوبة على الجزئين", owner.all { j -> (Khatma.pagesForJuz(pages, j)[j] ?: emptyList()).contains(sp.page) })
        println("JUZ j1=${j1.size} sharedPage=${sp.page} juzs=$owner")
    }

    @Test fun dailyPagesComeFromTheDaysRubs() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pages = Khatma.pages(ctx)
        val plan = Khatma.plan(90)
        val three = Khatma.pagesForRubs(pages, 1, plan[0]).size
        val four = Khatma.pagesForRubs(pages, 1, 4).size
        val eight = Khatma.pagesForRubs(pages, 1, 8).size
        println("DAY pages for ${plan[0]} rubs=$three, 4 rubs=$four, 8 rubs=$eight (avg 3.22/page)")
        assertTrue("3 أرباع بتدّي بين 8 و13 صفحة مش 6", three in 8..13)
        assertTrue("8 أرباع (خطة 30 يوم) بتدّي حوالي 20 صفحة (604÷30)", eight in 18..23)
    }

    @Test fun completionIsPerPageAndRubsNeedAllTheirPages() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pages = Khatma.pages(ctx)
        val rub1Pages = pages.filter { 1 in it.rubs }.map { it.page }
        assertTrue("الربع 1 له أكتر من صفحة", rub1Pages.size > 1)

        // ناقص صفحة واحدة = الربع مش خالص
        val almost = rub1Pages.dropLast(1).toSet()
        assertTrue("الربع ما بيخلصش ناقص صفحة", 1 !in Khatma.doneRubs(pages, almost))

        // كل صفحاته = خالص
        assertEquals("الربع 1 خالص", setOf(1), Khatma.doneRubs(pages, rub1Pages.toSet()).filter { it == 1 }.toSet())

        // صفحة بتلمس ربعين: لو خلصت لوحدها ما بتخلّصش أي ربع
        val shared = pages.first { it.rubs.size > 1 }
        val onlyShared = Khatma.doneRubs(pages, setOf(shared.page))
        assertTrue("صفحة واحدة مش بتخلّص ربع", onlyShared.isEmpty())
        println("DONE rub1Pages=${rub1Pages.size} sharedPage=${shared.page} rubs=${shared.rubs}")
    }
}
