package com.daftari.app.build.sys

import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * ITM-0519 — صندوق الأمانة وقفل الورثة.
 *
 * الملاحظة بتتخزّن **مشفّرة** (AES-GCM) بمفتاح مشتق من كلمة القفل. كلمة القفل نفسها
 * **مش بتتحفظ**: بتتقسم بأجزاء شامير (ITM-0521)، ولازم k أجزاء لإعادة بنائها وفتح الصندوق.
 * مفيش خادم ولا حساب ولا مفتاح مخزّن في التطبيق.
 */
class Quran51Trust : Fragment() {
    private lateinit var col: LinearLayout

    private fun key(secret: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(secret.toByteArray(Charsets.UTF_8))

    private fun encrypt(plain: String, secret: String): String {
        val k = key(secret)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"))
        val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "|" + Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String, secret: String): String? = try {
        val parts = blob.split("|")
        if (parts.size != 2) null else {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key(secret), "AES"), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }
    } catch (e: Throwable) { null }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = SA.p(c)
        val blob = p.get("s519_blob", "")
        val shares = p.get("s519_shares", "")
        val locked = blob.isNotBlank()

        val s = S.section(c, col, "الصندوق", if (locked) "مقفول" else "فاضي", "🔒")
        S.kv(c, s, "الحالة", if (locked) "فيه أمانة مشفّرة" else "مفيش أمانة", bold = true,
            color = if (locked) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        if (locked) {
            S.kv(c, s, "عدد الأجزاء", SA.d(c, shares.split("\n").count { it.isNotBlank() }.toString()), bold = true)
            S.kv(c, s, "التشفير", "AES-GCM · مفتاح SHA-256 من كلمة القفل", bold = true)
        }

        if (!locked) {
            val w = S.section(c, col, "اكتب الأمانة", "هتتشفر قبل ما تتخزن", "✎")
            val box = EditText(c).apply {
                hint = "النص اللي عايز يفضل مقفول"; textSize = 13f; minLines = 3
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            w.addView(box)
            w.addView(B4.button(c, "اقفل الصندوق") {
                val text = box.text.toString().trim()
                if (text.length < 5) { S.info(c, "قصير", "اكتب أمانة 5 حروف على الأقل."); return@button }
                S.ask(c, "كلمة القفل", listOf("كلمة أو عبارة" to "", "عدد الأجزاء" to "5", "الحد الأدنى" to "3"), setOf(1, 2)) { v ->
                    val secret = v.getOrElse(0) { "" }.trim()
                    val n = S.num(v.getOrElse(1) { "5" }).toInt().coerceIn(2, 10)
                    val k = S.num(v.getOrElse(2) { "3" }).toInt().coerceIn(2, n)
                    if (secret.length < 4) { S.info(c, "قصيرة", "كلمة القفل 4 حروف على الأقل."); return@ask }
                    try {
                        val enc = encrypt(text, secret)
                        val parts = Shamir.split(secret.toByteArray(Charsets.UTF_8), n, k).map { Shamir.encode(it) }
                        p.put("s519_blob", enc)
                        p.put("s519_shares", parts.joinToString("\n"))
                        S.info(c, "اتقفل", "الأمانة اتشفرت. الأجزاء تحت — ادّي كل جزء لفرد، والتطبيق مش بيحفظ كلمة القفل.")
                        reload()
                    } catch (e: Throwable) { S.info(c, "مش قادر", "التشفير فشل: " + e.message) }
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })
            S.note(c, w, "مفيش كلمة قفل محفوظة في التطبيق. لو ضاعت الأجزاء، الأمانة ما بتتفتحش — وده المقصود.")
        } else {
            val o = S.section(c, col, "افتح الصندوق", "حط k أجزاء", "◉")
            val box = EditText(c).apply {
                hint = "كل جزء في سطر"; textSize = 10.5f; minLines = 3
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            o.addView(box)
            o.addView(B4.button(c, "افتح", false) {
                val parts = box.text.toString().split("\n").map { it.trim() }.filter { it.isNotBlank() }
                    .mapNotNull { Shamir.decode(it) }
                if (parts.size < 2) { S.info(c, "ناقص", "محتاج جزئين على الأقل."); return@button }
                try {
                    val secret = String(Shamir.combine(parts), Charsets.UTF_8)
                    val plain = decrypt(blob, secret)
                    if (plain == null) S.info(c, "مقفول", "الأجزاء دي مش بتفتح الصندوق. راجع الأجزاء والعدد الأدنى.")
                    else S.info(c, "الأمانة", plain)
                } catch (e: Throwable) { S.info(c, "مش قادر", "الفتح فشل: " + e.message) }
            })
            val sh = S.section(c, col, "الأجزاء المحفوظة", "النسخة اللي في الجهاز", "▤")
            shares.split("\n").filter { it.isNotBlank() }.forEachIndexed { i, part ->
                S.kv(c, sh, "جزء " + SA.d(c, (i + 1).toString()), part.take(24) + "…", color = B4.muted(c, B4.Pal.NEW))
            }
            sh.addView(B4.button(c, "امسح الصندوق والأجزاء", false) {
                S.confirm(c, "ده هيمسح الأمانة المشفّرة والأجزاء من الجهاز نهائيًا. متأكد؟") {
                    p.put("s519_blob", ""); p.put("s519_shares", ""); reload()
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })
            S.note(c, sh, "الأجزاء دي نسخة الجهاز. اللي يتوزّع على الورثة لازم يبقى برّه التطبيق كمان — ولو الجهاز ضاع، الأجزاء اللي معاهم هي الأمل.")
        }
        B4.footer(c, col, "تشفير AES-GCM بمفتاح مشتق من كلمة القفل — بلا خادم")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "صندوق الأمانة", "ITM-0519 · مشفّر ومقفول بالأجزاء")
        col = c0; reload(); return sv
    }
}
