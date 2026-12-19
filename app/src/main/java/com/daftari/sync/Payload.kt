package com.daftari.sync

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypting what goes into the user's Drive.
 *
 * The user's choice was Google sign-in with the app-data folder, so the diary leaves the device.
 * This makes the file that lands there unreadable to anyone who gets hold of it: another app on a
 * shared phone, a leaked access token, someone scrolling through the account. The key is derived
 * from the signed-in Google account id, so the second device opens the same file by signing into
 * the same account, with no password to remember and no key to lose.
 *
 * **What this does not do, stated plainly:** Google itself holds the account, so this is not
 * end-to-end secrecy against Google. It stops everyone else. A passphrase mode could be added
 * later, at the cost of a password the user can forget (and a backup he can no longer open).
 *
 * Format: `DAFTARI-ENC-1:` + base64url(iv[12] || ciphertext || tag[16]).
 * A file without the prefix is an older plain file and is still readable, so the upgrade path does
 * not break.
 */
object Payload {

    const val PREFIX = "DAFTARI-ENC-1:"
    private const val KEY_INFO = "daftari-sync-payload-v1"
    private const val KEY_SALT = "daftari-sync"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    class PayloadException(val code: String, message: String) : Exception(message)

    fun isEncrypted(text: String): Boolean = text.startsWith(PREFIX)

    fun seal(plaintext: String, accountId: String): String {
        if (accountId.isBlank()) throw PayloadException("no_account", "مفيش حساب مسجّل دخول، فمفيش مفتاح تشفير.")
        val key = keyFor(accountId)
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(AAD)
        val body = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + body.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(body, 0, out, iv.size, body.size)
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out)
    }

    fun open(blob: String, accountId: String): String {
        if (!isEncrypted(blob)) throw PayloadException("not_encrypted", "الملف مش مشفّر.")
        if (accountId.isBlank()) throw PayloadException("no_account", "مفيش حساب مسجّل دخول.")
        val raw = try {
            Base64.getUrlDecoder().decode(blob.removePrefix(PREFIX).trim())
        } catch (e: Exception) {
            throw PayloadException("corrupt", "الملف تالف. مفيش أي حاجة اتغيرت على جهازك.")
        }
        if (raw.size <= IV_BYTES) throw PayloadException("corrupt", "الملف تالف. مفيش أي حاجة اتغيرت على جهازك.")
        val iv = raw.copyOfRange(0, IV_BYTES)
        val body = raw.copyOfRange(IV_BYTES, raw.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyFor(accountId), "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(AAD)
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            // A wrong account and a tampered file are indistinguishable by design (the tag fails
            // either way). Both mean: do not touch local data, tell the user which account the file
            // belongs to.
            throw PayloadException(
                "wrong_account",
                "الملف مشفّر بحساب جوجل تاني. سجّل الدخول بالحساب اللي عمل الملف، أو امسح الملف من الجهاز."
            )
        }
    }

    private fun keyFor(accountId: String): ByteArray =
        Hkdf.derive(accountId.toByteArray(Charsets.UTF_8), KEY_SALT.toByteArray(Charsets.UTF_8), KEY_INFO.toByteArray(Charsets.UTF_8), 32)

    private val AAD = "daftari-sync-v1".toByteArray(Charsets.UTF_8)
}

/** HKDF-SHA256 (RFC 5869), the standard way to turn one secret into a purpose-specific key. */
object Hkdf {

    fun derive(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        require(length in 1..255 * 32) { "length out of range" }
        val mac = Mac.getInstance("HmacSHA256")
        val prk = if (salt.isEmpty()) {
            mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
            mac.doFinal(ikm)
        } else {
            mac.init(SecretKeySpec(salt, "HmacSHA256"))
            mac.doFinal(ikm)
        }
        val out = ByteArray(length)
        var previous = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(previous)
            mac.update(info)
            mac.update(counter.toByte())
            previous = mac.doFinal()
            val take = minOf(previous.size, length - offset)
            System.arraycopy(previous, 0, out, offset, take)
            offset += take
            counter++
        }
        return out
    }

    /** Kept for tests: the RFC 5869 sample output for test case 1. */
    fun rfc5869Case1(): ByteArray {
        val ikm = ByteArray(22) { 0x0b }
        val salt = ByteArray(13) { it.toByte() }
        val info = ByteArray(10) { (0xf0 + it).toByte() }
        return derive(ikm, salt, info, 42)
    }

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}
