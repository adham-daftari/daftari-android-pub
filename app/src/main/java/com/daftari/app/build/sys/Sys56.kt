package com.daftari.app.build.sys

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * SYS-56 — تشفير البيانات الحساسة وحماية النسخ والجلسات.
 *
 * اللي كان: قفل التطبيق (بصمة/نمط) في `MainActivity`، وتشفير قاعدة البيانات لأ.
 * اللي هنا: تشفير **حقيقي** بـAES-GCM ٢٥٦ بمفتاح في Android Keystore (المفتاح ما
 * بيخرجش من الجهاز)، والـIV بيتحفظ مع النص، والـGCM بيرفض أي عبث.
 *
 * الشاشة بتجرّب دورة كاملة (تشفير ← فك ← عبث) قدام المستخدم، مش بتقول «متشفّر».
 */
object SysBSecure {

    const val ALIAS = "daftari_secret_v1"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val e = ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (e != null) return e.secretKey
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

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val all = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, all, 0, iv.size)
        System.arraycopy(ct, 0, all, iv.size, ct.size)
        return Base64.encodeToString(all, Base64.NO_WRAP)
    }

    fun decrypt(packed: String): String {
        val all = Base64.decode(packed, Base64.NO_WRAP)
        if (all.size <= 12) throw IllegalArgumentException("النص المشفّر أقصر من إنه يكون سليم")
        val iv = all.copyOfRange(0, 12)
        val ct = all.copyOfRange(12, all.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    /** عبث مقصود: نغيّر بايت في النص المشفّر — GCM لازم يرفض. */
    fun tamper(packed: String): String {
        val all = Base64.decode(packed, Base64.NO_WRAP)
        if (all.isEmpty()) return packed
        all[all.size - 1] = (all[all.size - 1].toInt() xor 0x01).toByte()
        return Base64.encodeToString(all, Base64.NO_WRAP)
    }

    fun aliasExists(): Boolean = try {
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(ALIAS)
    } catch (e: Throwable) { false }
}

class Sys56 : Fragment() {

    private lateinit var col: LinearLayout
    private var last = ""
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val sample = "سجل أمانة: 1500 جنيه عند أحمد — وثيقة في الدرج"

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val s = S.section(c, col, "تجربة حقيقية", "AES-GCM 256 · مفتاح في Keystore", "🔒")
        SB.kv(c, s, "مفتاح الجهاز", if (SysBSecure.aliasExists()) "موجود" else "هيتولّد عند أول تشفير", B4.emeraldInk(c))
        SB.action(c, s, "شفّر نص تجريبي", true) {
            try {
                last = SysBSecure.encrypt(sample)
                note = "اتشفّر: " + SB.n(c, last.length.toLong()) + " حرف Base64"
            } catch (e: Throwable) {
                note = SysBErrors.line(e)
            }
            reload()
        }
        if (last.isNotBlank()) {
            SB.kv(c, s, "النص المشفّر", last.take(40) + "…")
            SB.kv(c, s, "طوله", SB.n(c, last.length.toLong()) + " حرف", B4.emeraldInk(c))
            SB.action(c, s, "فك التشفير", false) {
                try {
                    val back = SysBSecure.decrypt(last)
                    note = if (back == sample) "فك التشفير رجّع النص الأصلي بالحرف" else "رجع نص مختلف — غلط"
                } catch (e: Throwable) {
                    note = SysBErrors.line(e)
                }
                reload()
            }
            SB.action(c, s, "اعبط بايت وحاول تفك", false) {
                try {
                    val bad = SysBSecure.tamper(last)
                    SysBSecure.decrypt(bad)
                    note = "فك النص المعبوط — ده خطأ أمني"
                } catch (e: Throwable) {
                    note = "العبث اترفض زي المتوقع: " + e.javaClass.simpleName
                }
                reload()
            }
        }

        val w = S.section(c, col, "اللي بيغطيه واللي لأ", "بصراحة", "⚑")
        S.note(c, w, "المفتاح في Android Keystore — ما بيخرجش من الجهاز، ومربوط بالجهاز (لو الملف اتنسخ لجهاز تاني ما بيفكش).")
        S.note(c, w, "الـIV بيتحفظ مع النص، وGCM بيفحص السلامة: أي تغيير في بايت = رفض، مش نص مشوّه.")
        S.note(c, w, "**اللي لسه:** كل مخزن (الديون · الحقوق · الخلوة) لازم يتحوّل لـSysBSecure.encrypt قبل الكتابة. الشاشة دي بتثبت المحرك، مش بتقول إن كل حاجة متشفّرة.")

        val p = S.section(c, col, "الجلسة", "قفل التطبيق موجود", "⌂")
        S.note(c, p, "قفل التطبيق بالبصمة/النمط موجود في MainActivity. تشفير المخزونات هو اللي ناقص، وده اللي الشاشة دي بتجهّزه.")
        B4.footer(c, col, "تشفير حقيقي + اختبار عبث")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تشفير البيانات الحساسة", "AES-GCM · مفتاح Keystore · رفض العبث")
        col = c0; reload(); return sv
    }
}
