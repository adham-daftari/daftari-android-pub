package com.daftari.app

import com.daftari.app.ui.design.StateView
import com.daftari.app.ui.design.StateView.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** الحالة اللي الشاشة بتقولها للمستخدم: فاضي · خطأ · تحميل · بلا اتصال. */
class StateViewTest {

    @Test fun emptyListShowsEmptyStateNotBlankScreen() {
        assertEquals(Kind.EMPTY, StateView.kindFor(total = 0))
    }

    @Test fun loadingWinsOverEverything() {
        assertEquals(Kind.LOADING, StateView.kindFor(total = 0, loading = true))
        assertEquals(Kind.LOADING, StateView.kindFor(total = 5, loading = true, offline = true, error = "x"))
    }

    @Test fun offlineWinsOverErrorAndEmpty() {
        assertEquals(Kind.OFFLINE, StateView.kindFor(total = 0, offline = true))
        assertEquals(Kind.OFFLINE, StateView.kindFor(total = 0, offline = true, error = "تعذّر"))
    }

    @Test fun errorWinsOverEmpty() {
        assertEquals(Kind.ERROR, StateView.kindFor(total = 0, error = "تعذّر التحميل"))
        assertNull(StateView.kindFor(total = 3, error = ""))
        assertNull(StateView.kindFor(total = 3, error = "   "))
    }

    @Test fun contentDrawsNothingExtra() {
        assertNull(StateView.kindFor(total = 1))
        assertNull(StateView.kindFor(total = 1797))
    }

    @Test fun defaultCopyMatchesSpecVerbatim() {
        assertEquals("لسه مفيش بودكاست مضاف", StateView.defaultTitle(Kind.EMPTY, "بودكاست مضاف"))
        assertEquals("حصلت مشكلة", StateView.defaultTitle(Kind.ERROR, "x"))
        assertEquals("لا يوجد اتصال بالإنترنت", StateView.defaultTitle(Kind.OFFLINE, "x"))
        assertEquals("بيتم تحميل الفهرس", StateView.defaultTitle(Kind.LOADING, "الفهرس"))
        assertEquals("حاول تاني بعد شوية. لو المشكلة كملت، ابعتلنا سجل الأعطال من الإعدادات.", StateView.defaultBody(Kind.ERROR, "x"))
        assertEquals("الأذكار محتاج اتصال في أول مرة. بعد كده بيشتغل بلا إنترنت.", StateView.defaultBody(Kind.OFFLINE, "الأذكار"))
        assertEquals("حاول تاني", StateView.defaultAction(Kind.ERROR))
        assertNull(StateView.defaultAction(Kind.LOADING))
        assertNull(StateView.defaultAction(Kind.EMPTY))
    }
}
