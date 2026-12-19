package com.daftari.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.security.MessageDigest

/**
 * نصوص الرخص المشحونة: بتتقري من الأصول زي ما هي بالبايت — مفيش trim ولا normalize.
 * بصمة كل ملف بتتقارن بالبصمة اللي جه بيها، عشان أي لمس لحرف أو لنهاية سطر يبان.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-w320dp-h760dp-xxhdpi")
class LicenceAssetsTest {

    private fun sha(ctx: android.content.Context, name: String): String {
        val bytes = ctx.assets.open("licenses/" + name).use { it.readBytes() }
        return MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }.substring(0, 16)
    }

    @Test
    fun licenceTextsShipByteForByte() {
        val ctx = RuntimeEnvironment.getApplication()
        println("LICENCE_FILES=" + (ctx.assets.list("licenses")?.joinToString(",") ?: ""))
        assertEquals("بصمة Cairo-OFL.txt اتغيّرت", "a4554e1799d42e14", sha(ctx, "Cairo-OFL.txt"))
        assertEquals("بصمة Amiri اتغيّرت", "72de68e5954f4fdd", sha(ctx, "Amiri-OFL-1.002.txt"))
        val amiri = ctx.assets.open("licenses/Amiri-OFL-1.002.txt")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertEquals(true, amiri.contains("Copyright 2010-2022 The Amiri Project Authors"))
        assertEquals(true, amiri.contains("SIL OPEN FONT LICENSE Version 1.1"))
        val cairo = ctx.assets.open("licenses/Cairo-OFL.txt")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertEquals(true, cairo.contains("PREAMBLE"))
        assertEquals(true, cairo.contains("PERMISSION & CONDITIONS"))
    }
}
