package com.daftari.app

import com.daftari.app.build.sys.Shamir
import java.security.SecureRandom
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * محرك شامير التاني في الشجرة (`build/sys/Shamir.kt`) — اللي بيستخدمه «قفل الورثة»
 * (`Quran52Heirs`). كان **بلا أي تست**، والقاعدة من دلوقتي: أي وحدة بتقسّم أو بتحوّل
 * لازم يكون فيها تست رجوع — تحوّل، ترجّع، تقارن بالأصل.
 *
 * ده محرك مختلف عن `Qa521Shamir`: ده بيضرب في GF(256) مباشرة (بدون جداول لوغاريتم)،
 * فما اتأثرش بعيب المولّد. التست هنا بيثبت إن ده صح فعلًا.
 */
class ShamirRoundTripTest {

    /** مولّد عشوائي حتمي: نفس البذرة = نفس الأجزاء، فالفحص بيتكرر. */
    private fun seeded(seed: Long): SecureRandom = object : SecureRandom() {
        private val r = Random(seed)
        override fun nextInt(bound: Int): Int = r.nextInt(bound)
    }

    private val secret = "كلمة فك القفل — 2026".toByteArray(Charsets.UTF_8)

    @Test fun anyKOfNRebuildsTheSecretByteForByte() {
        val shares = Shamir.split(secret, 5, 3, seeded(42))
        assertEquals(5, shares.size)
        val combos = listOf(listOf(0, 1, 2), listOf(0, 2, 4), listOf(1, 3, 4), listOf(2, 3, 4))
        for (c in combos) {
            val got = Shamir.combine(c.map { shares[it] })
            assertEquals("combo=$c", secret.toList(), got.toList())
        }
    }

    @Test fun fewerThanKSharesDoNotRebuildTheSecret() {
        val shares = Shamir.split(secret, 5, 3, seeded(7))
        val got = Shamir.combine(listOf(shares[0], shares[1]))
        assertFalse("جزئين من ٣ ما بيفتحوش القفل", secret.toList() == got.toList())
    }

    @Test fun everyShareCarriesADistinctSerial() {
        val shares = Shamir.split(secret, 6, 2, seeded(1))
        assertEquals(6, shares.map { it[0].toInt() }.distinct().size)
        assertEquals(secret.size + 1, shares[0].size)
    }

    @Test fun encodeDecodeIsALosslessRoundTrip() {
        val shares = Shamir.split(secret, 3, 2, seeded(9))
        for (s in shares) {
            val text = Shamir.encode(s)
            val back = Shamir.decode(text)
            assertEquals("الجزء لازم يرجع بنفس البايتات", s.toList(), back!!.toList())
        }
    }

    @Test fun decodeRefusesBrokenText() {
        assertNull(Shamir.decode("ABC"))
        assertNull(Shamir.decode("ZZ"))
        assertNull(Shamir.decode(""))
        assertEquals(2, Shamir.decode("0A-0B".replace("-", ""))!!.size)
    }

    @Test fun splitRefusesImpossibleParameters() {
        assertTrue(runCatching { Shamir.split(secret, 2, 3, seeded(1)) }.isFailure)
        assertTrue(runCatching { Shamir.split(ByteArray(0), 3, 2, seeded(1)) }.isFailure)
    }
}
