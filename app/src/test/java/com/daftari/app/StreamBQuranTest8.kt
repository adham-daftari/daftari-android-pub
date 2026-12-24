package com.daftari.app

import com.daftari.app.build.quran.Qa177Timer
import com.daftari.app.build.quran.Qa521Shamir
import com.daftari.app.build.quran.Qa531Braille
import com.daftari.app.build.quran.Qa532Nav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة السابعة: ٠٥٢١ قفل الورثة · ٠٥٣١ برايل · ٠٥٣٢ تنقل صوتي · ٠١٧٧ مؤقت الخطبة. */
class StreamBQuranTest8 {

    // ------------------------------------------------ 0521 · شامير

    private fun rng(seed: Int): () -> Int {
        var x = seed
        return { x = (x * 1103515245 + 12345) and 0x7fffffff; (x ushr 16) and 0xff }
    }

    @Test fun gf256MultiplicationAndDivisionAreInverse() {
        assertEquals(1, Qa521Shamir.mul(1, 1))
        assertEquals(0, Qa521Shamir.mul(0, 200))
        for (a in intArrayOf(1, 2, 3, 17, 128, 255)) {
            for (b in intArrayOf(1, 5, 9, 200)) {
                val p = Qa521Shamir.mul(a, b)
                assertEquals("a=$a b=$b", a, Qa521Shamir.div(p, b))
            }
        }
    }

    @Test fun anyKOfNSharesRebuildTheSecret() {
        val secret = "بسم الله".toByteArray(Charsets.UTF_8)
        val shares = Qa521Shamir.split(secret, n = 5, k = 3, nextByte = rng(7))
        assertEquals(5, shares.size)
        // كل تلاتة بتشتغل
        val combos = listOf(listOf(0, 1, 2), listOf(0, 2, 4), listOf(2, 3, 4))
        for (c in combos) {
            val got = Qa521Shamir.combine(c.map { shares[it] })
            assertNotNull(got)
            assertEquals("combo=$c", String(secret), String(got!!))
        }
    }

    @Test fun fewerThanKSharesDoNotRebuildTheSecret() {
        val secret = "سرّ".toByteArray(Charsets.UTF_8)
        val shares = Qa521Shamir.split(secret, n = 5, k = 3, nextByte = rng(11))
        val two = Qa521Shamir.combine(listOf(shares[0], shares[1]))
        assertNotNull(two)
        assertFalse("جزئين من ٣ ما يفتحوش القفل", String(two!!) == String(secret))
    }

    @Test fun sameSeedGivesSameSharesAndBadSharesAreRejected() {
        val secret = byteArrayOf(1, 2, 3, 4)
        val a = Qa521Shamir.split(secret, 3, 2, rng(99))
        val b = Qa521Shamir.split(secret, 3, 2, rng(99))
        assertEquals(a[1].second.toList(), b[1].second.toList())
        assertNull(Qa521Shamir.combine(emptyList()))
        assertNull("أجزاء بأطوال مختلفة", Qa521Shamir.combine(listOf(1 to byteArrayOf(1), 2 to byteArrayOf(1, 2))))
    }

    @Test fun hexRoundTrip() {
        val b = byteArrayOf(0, 1, 15, 16, -1)
        assertEquals("00010f10ff", Qa521Shamir.hex(b))
        assertEquals(b.toList(), Qa521Shamir.unhex("00010f10ff")!!.toList())
        assertNull(Qa521Shamir.unhex("abc"))
        assertNull(Qa521Shamir.unhex(""))
    }

    // ------------------------------------------------ 0531 · برايل

    @Test fun dotsMapToUnicodeCells() {
        assertEquals("⠁", Qa531Braille.cell("1"))
        assertEquals("⠃", Qa531Braille.cell("12"))
        assertEquals("⠿", Qa531Braille.cell("123456"))
        assertEquals("⠃", Qa531Braille.cell("121"), )
    }

    @Test fun badDotsAreRefused() {
        assertEquals("", Qa531Braille.cell("17"))
        assertNull(Qa531Braille.cellOrNull("0"))
        assertNull(Qa531Braille.cellOrNull(""))
    }

    @Test fun tableLookupOnly() {
        val table = mapOf("ب" to "12")
        assertEquals("⠃", Qa531Braille.of(table, "ب"))
        assertNull(Qa531Braille.of(table, "ز"))
    }

    // ------------------------------------------------ 0532 · تنقل صوتي

    @Test fun descriptionCarriesStepSuraAyaAndState() {
        val d = Qa532Nav.describe(3, 5, "البقرة", 255, true)
        assertTrue(d.contains("3"))
        assertTrue(d.contains("5"))
        assertTrue(d.contains("البقرة"))
        assertTrue(d.contains("255"))
        assertTrue(d.contains("شغالة"))
        assertTrue(Qa532Nav.describe(1, 2, "يس", 5, false).contains("واقفة"))
    }

    // ٢٤ ديسمبر ٢٠٢٦ — التست ده كان بيتأكد إن في نسخة من الوصف بأرقام هندية
    // (`describeArabic`). النسخة دي اتشالت مع `Qa446A11y.digits` لأنها بتولّد أرقام
    // ممنوعة ومش بتتنادى من أي شاشة. اللي بيفضل: الوصف اللاتيني، والتست اللي فوقه بيقيسه.

    @Test fun stepIsClampedToTheTotal() {
        assertTrue(Qa532Nav.describe(9, 5, "يس", 1, false).contains("5 من 5"))
        assertTrue(Qa532Nav.describe(-2, 5, "يس", 1, false).contains("0 من 5"))
    }

    // ------------------------------------------------ 0177 · مؤقت الخطبة

    @Test fun clockIsZeroPadded() {
        assertEquals("00:00", Qa177Timer.clock(0))
        assertEquals("05:30", Qa177Timer.clock(330_000))
        assertEquals("01:05", Qa177Timer.clock(65_000))
        assertEquals("00:00", Qa177Timer.clock(-500))
    }

    @Test fun remainingNeverGoesNegative() {
        assertEquals(60_000L, Qa177Timer.remaining(60_000, 0))
        assertEquals(30_000L, Qa177Timer.remaining(60_000, 30_000))
        assertEquals(0L, Qa177Timer.remaining(60_000, 90_000))
        assertTrue(Qa177Timer.finished(60_000, 60_000))
        assertFalse(Qa177Timer.finished(60_000, 59_000))
    }

    @Test fun durationIsClampedToTheScreenRange() {
        assertEquals(1, Qa177Timer.minutes(0))
        assertEquals(180, Qa177Timer.minutes(999))
        assertEquals(15, Qa177Timer.minutes("خمسة"))
        assertEquals(20, Qa177Timer.minutes("20"))
    }
}
