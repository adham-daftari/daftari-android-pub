package com.daftari.app.sysb

import com.daftari.app.build.sys.SysBPatterns
import com.daftari.app.build.sys.SysBVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ITM-0615 — اختبارات عقد الحالات + منطق الإصدارات.
 * **مكتوبة وما اتشغّلتش** في بيئة التأليف (مفيش gradle/SDK).
 */
class SysBStatesTest {

    @Test
    fun versionParsedFromBody() {
        val body = "{\"format\":\"daftari-pack/1\",\"version\":7,\"items\":[\"أ\"]}"
        assertEquals(7, SysBVersions.versionOf(body))
        assertEquals(0, SysBVersions.versionOf("{}"))
        assertEquals(0, SysBVersions.versionOf("مش JSON"))
    }

    @Test
    fun itemsReadFromBothShapes() {
        val body = "{\"items\":[\"نص\",{\"title\":\"بند\"},{\"id\":\"x\"}]}"
        assertEquals(listOf("نص", "بند", "x"), SysBVersions.items(body))
        assertTrue(SysBVersions.items("{}").isEmpty())
    }

    @Test
    fun patternAlphaIsBoundedAndKnown() {
        assertEquals(0, SysBPatterns.alphaOf(0))
        assertEquals(24, SysBPatterns.alphaOf(1))
        assertEquals(46, SysBPatterns.alphaOf(2))
        assertFalse(SysBPatterns.alphaOf(9) > 255)
    }
}
