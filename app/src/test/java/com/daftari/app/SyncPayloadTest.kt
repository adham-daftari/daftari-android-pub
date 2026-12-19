package com.daftari.app

import com.daftari.sync.Payload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * التشفير اللي بيحمي الملف اللي بيروح مجلد جوجل.
 * البادئة `DAFTARI-ENC-1:` بتفرّق الملف المشفّر عن ملف قديم غير مشفّر،
 * والمفتاح بيتولّد من `sub` بتاع الحساب — فحساب تاني ما يفتحش.
 */
class SyncPayloadTest {

    private val acc = "117733120044556677889"
    private val other = "110022003300440055006"

    @Test fun sealThenOpenSameAccountReturnsSameText() {
        val plain = """{"v":1,"days":[{"date":"2026-12-13","stars":4}]}"""
        val sealed = Payload.seal(plain, acc)
        assertTrue(sealed.startsWith(Payload.PREFIX))
        assertTrue(Payload.isEncrypted(sealed))
        assertEquals(plain, Payload.open(sealed, acc))
    }

    @Test fun plaintextDoesNotAppearInTheSealedFile() {
        val plain = "السرّ في الدفتر: يوم الجمعة"
        val sealed = Payload.seal(plain, acc)
        assertFalse(sealed.contains("السرّ"))
        assertFalse(sealed.contains("دفتر"))
    }

    @Test fun anotherAccountCannotOpen() {
        val sealed = Payload.seal("{}", acc)
        val failed = try { Payload.open(sealed, other); null } catch (e: Payload.PayloadException) { e.code }
        assertEquals("wrong_account", failed)
    }

    @Test fun oneChangedByteIsRejected() {
        val sealed = Payload.seal("""{"a":1}""", acc)
        val body = sealed.removePrefix(Payload.PREFIX)
        val cut = body.length / 2
        val flipped = if (body[cut] == 'A') 'B' else 'A'
        val tampered = Payload.PREFIX + body.substring(0, cut) + flipped + body.substring(cut + 1)
        val failed = try { Payload.open(tampered, acc); null } catch (e: Payload.PayloadException) { e.code }
        assertEquals("wrong_account", failed)
    }

    @Test fun sealingTwiceGivesDifferentFiles() {
        val a = Payload.seal("{}", acc)
        val b = Payload.seal("{}", acc)
        assertNotEquals(a, b)   // iv عشوائي لكل حفظ
    }

    @Test fun noAccountIsRefused() {
        val failed = try { Payload.seal("{}", ""); null } catch (e: Payload.PayloadException) { e.code }
        assertEquals("no_account", failed)
    }

    /** متجه الاختبار الرسمي في RFC 5869 (test case 1) — أساس توليد المفتاح. */
    @Test fun hkdfMatchesTheOfficialRfc5869Vector() {
        val expected = "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865"
        val got = com.daftari.sync.Hkdf.rfc5869Case1().joinToString("") { String.format("%02x", it) }
        assertEquals(expected, got)
    }

    @Test fun oldPlainFileIsRecognisedAsNotEncrypted() {
        assertFalse(Payload.isEncrypted("""{"v":1}"""))
    }
}
