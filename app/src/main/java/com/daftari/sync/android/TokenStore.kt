package com.daftari.sync.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Where the Google tokens live: encrypted with a key that never leaves the AndroidKeyStore.
 *
 * Not in plain SharedPreferences, and never inside anything that syncs. Losing the phone means
 * losing the tokens (the key is non-exportable); the user signs in again on the new device, which
 * is the correct behaviour for a refresh token.
 *
 * NOT COMPILED in this folder: needs android.jar. One compile pass in the app tree is required.
 */
class TokenStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("daftari_sync_auth", Context.MODE_PRIVATE)

    /**
     * [accountId] هو `sub` من id_token — ده مفتاح التشفير بتاع الملف اللي بيروح جوجل،
     * والإيميل للعرض بس (الإيميل بيتغير، الـsub ثابت).
     * بيتحسب بـ`GoogleAuth.accountIdFromIdToken(idToken)` وقت الدخول.
     */
    data class Tokens(
        val accessToken: String,
        val refreshToken: String?,
        val expiresAtMs: Long,
        val email: String?,
        val accountId: String? = null
    )

    fun save(tokens: Tokens) {
        val e = prefs.edit()
        e.putString(KEY_ACCESS, encrypt(tokens.accessToken))
        if (tokens.refreshToken != null) e.putString(KEY_REFRESH, encrypt(tokens.refreshToken))
        e.putLong(KEY_EXPIRES, tokens.expiresAtMs)
        if (tokens.email != null) e.putString(KEY_EMAIL, tokens.email)
        if (tokens.accountId != null) e.putString(KEY_ACCOUNT, encrypt(tokens.accountId))
        e.apply()
    }

    fun load(): Tokens? {
        val access = prefs.getString(KEY_ACCESS, null)?.let { decrypt(it) } ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null)?.let { decrypt(it) }
        val account = prefs.getString(KEY_ACCOUNT, null)?.let { decrypt(it) }
        return Tokens(access, refresh, prefs.getLong(KEY_EXPIRES, 0L), prefs.getString(KEY_EMAIL, null), account)
    }

    fun email(): String? = prefs.getString(KEY_EMAIL, null)

    /** `sub` بتاع الحساب المسجّل — منه بيتولّد مفتاح تشفير الملف. */
    fun accountId(): String? = prefs.getString(KEY_ACCOUNT, null)?.let { decrypt(it) }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val out = ByteArray(1 + iv.size + body.size)
        out[0] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(body, 0, out, 1 + iv.size, body.size)
        return Base64.getEncoder().encodeToString(out)
    }

    private fun decrypt(stored: String): String? = try {
        val raw = Base64.getDecoder().decode(stored)
        val ivSize = raw[0].toInt()
        val iv = raw.copyOfRange(1, 1 + ivSize)
        val body = raw.copyOfRange(1 + ivSize, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(body), Charsets.UTF_8)
    } catch (e: Exception) {
        null   // a key that was invalidated (factory reset, lock change) just means: sign in again
    }

    private companion object {
        const val ALIAS = "daftari_sync_tokens"
        const val KEY_ACCESS = "access"
        const val KEY_REFRESH = "refresh"
        const val KEY_EXPIRES = "expires"
        const val KEY_EMAIL = "email"
        const val KEY_ACCOUNT = "account"
    }
}
