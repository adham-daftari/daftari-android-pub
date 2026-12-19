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
class KhatmaStoreTest {

    @Test fun rangesRoundTrip() {
        assertEquals("نطاقات", "1-5,7,9-12", KhatmaStore.encode(setOf(1, 2, 3, 4, 5, 7, 9, 10, 11, 12)))
        assertEquals("نطاقات", setOf(1, 2, 3, 4, 5, 7, 9, 10, 11, 12), KhatmaStore.decode("1-5,7,9-12"))
        assertEquals("فاضي", "", KhatmaStore.encode(emptySet()))
        assertEquals("فاضي", emptySet<Int>(), KhatmaStore.decode(""))
        assertEquals("صفحة واحدة", "604", KhatmaStore.encode(setOf(604)))
        assertEquals("مبعتر", "3,5,600-604", KhatmaStore.encode(setOf(600, 601, 602, 603, 604, 5, 3)))
    }

    @Test fun markingPagesChangesDerivedUnits() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pages = Khatma.pages(ctx)
        val store = KhatmaStore(ctx)
        store.reset()
        assertTrue("البداية فاضية", store.donePages().isEmpty())

        // الربع 1 صفحاته معروفة — نعلّمه كله بضغطة واحدة
        val rub1Pages = pages.filter { 1 in it.rubs }.map { it.page }
        store.setDone(rub1Pages, true)
        assertEquals("صفحات الربع 1 اتعلّمت", rub1Pages.toSet(), store.donePages())
        assertTrue("والربع 1 بقى خالص", 1 in Khatma.doneRubs(pages, store.donePages()))
        assertFalse("والجزء 1 لسه مش خالص", 1 in Khatma.doneJuz(pages, store.donePages()))

        // نشيل صفحة واحدة: الربع يرجع مش خالص
        store.setDone(rub1Pages.first(), false)
        assertFalse("ناقص صفحة = الربع مش خالص", 1 in Khatma.doneRubs(pages, store.donePages()))
        println("STORE rub1Pages=${rub1Pages.size} done=${store.donePages().size}")
        store.reset()
    }
}
