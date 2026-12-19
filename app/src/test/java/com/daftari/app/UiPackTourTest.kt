package com.daftari.app

import com.daftari.app.ui.design.UiPacks
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ITM-0625: جولة «ما الجديد» تظهر مرة واحدة بعد تبديل الحزمة، وبعدها لأ. */
class UiPackTourTest {

    @Test fun showsAfterASwitchWhenNeverSeen() {
        assertTrue(UiPacks.tourDueAfterSwitch(switched = true, tourSeen = false))
    }

    @Test fun neverShowsWhenNoSwitchHappened() {
        assertFalse(UiPacks.tourDueAfterSwitch(switched = false, tourSeen = false))
    }

    @Test fun neverShowsTwice() {
        assertFalse(UiPacks.tourDueAfterSwitch(switched = true, tourSeen = true))
        assertFalse(UiPacks.tourDueAfterSwitch(switched = false, tourSeen = true))
    }
}
