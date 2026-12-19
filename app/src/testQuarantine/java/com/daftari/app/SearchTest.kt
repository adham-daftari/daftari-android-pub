package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.doors.Placement
import com.daftari.app.ui.doors.Routes
import com.daftari.app.ui.doors.SearchFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** البحث العام (v8): يلاقي الشاشة بالاسم العربي ويقول بابها */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class SearchTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun findsByArabicName() {
        val items = Placement.items(ctx)
        val hits = SearchFragment.filter(items, "القبلة")
        assertTrue("مفيش نتيجة للقبلة", hits.isNotEmpty())
        assertTrue("القبلة مش في أول نتيجة", Routes.label(hits[0].id).contains("القبلة"))
    }

    @Test fun findsMultipleAndSorted() {
        val hits = SearchFragment.filter(Placement.items(ctx), "أذكار")
        assertTrue("مفيش نتائج للأذكار", hits.size >= 2)
        val lens = hits.map { Routes.label(it.id).length }
        assertEquals("النتائج مش مرتبة بالأقصر", lens.sorted(), lens)
    }

    @Test fun shortQueryReturnsNothing() {
        assertTrue(SearchFragment.filter(Placement.items(ctx), "ا").isEmpty())
    }

    @Test fun everyHitHasDoorAndLabel() {
        val items = Placement.items(ctx)
        val doors = Placement.doors(ctx).map { it.id }.toSet()
        items.forEach { assertTrue("باب غير معروف: ${it.door}", it.door in doors) }
        assertTrue("في شاشة بلا اسم عربي", items.all { Routes.label(it.id) != it.id || it.id.startsWith("Lib:") })
    }
}
