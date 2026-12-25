package com.daftari.app.build.sys

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * ITM-0350 — نسخة احتياطية مشفّرة على الجهاز، بلا خادم.
 *
 * اللي شغال دلوقتي: تصدير إعدادات التطبيق كـJSON مشفّر بكلمة سر المستخدم
 * (PBKDF2 + AES-GCM، مفتاح مش بيتخزّن في أي مكان)، عرضه كـQR أو مشاركته كنص،
 * واستيراده تاني بكلمة السر. وسجل بكل عملية.
 *
 * **بين الأجهزة: مؤجل** — قرار إن التطبيق شخصي على جهاز واحد، ومفيش مكتبة مزامنة.
 * الملف ده بيغطي النسخة اليدوية (QR/نص) اللي بتشتغل على جهاز واحد ومن غير إنترنت.
 */
class Sys350 : Fragment() {
    private lateinit var col: LinearLayout
    private var lastPayload = ""
    private var lastQr = ""

    private fun kvJson(): JSONObject {
        val sp = requireContext().getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)
        val o = JSONObject()
        for ((k, v) in sp.all) {
            if (k.startsWith("s350_")) continue
            o.put(k, v.toString())
        }
        return o
    }

    private fun payload(): String {
        val o = JSONObject()
        o.put("app", "daftari")
        o.put("ts", System.currentTimeMillis())
        o.put("kv", kvJson())
        return o.toString()
    }

    private fun derive(pass: String, salt: ByteArray): SecretKey {
        val f = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256") }
        catch (e: Throwable) { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1") }
        val spec = PBEKeySpec(pass.toCharArray(), salt, 120000, 256)
        return SecretKeySpec(f.generateSecret(spec).encoded, "AES")
    }

    private fun enc(pass: String, plain: String): String {
        val salt = ByteArray(16); SecureRandom().nextBytes(salt)
        val iv = ByteArray(12); SecureRandom().nextBytes(iv)
        val ci = Cipher.getInstance("AES/GCM/NoPadding")
        ci.init(Cipher.ENCRYPT_MODE, derive(pass, salt), GCMParameterSpec(128, iv))
        val ct = ci.doFinal(plain.toByteArray(Charsets.UTF_8))
        val out = ByteArrayOutputStream()
        out.write(salt); out.write(iv); out.write(ct)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun dec(pass: String, b64: String): String? = try {
        val all = Base64.decode(b64.trim(), Base64.NO_WRAP)
        if (all.size < 30) null else {
            val salt = all.copyOfRange(0, 16)
            val iv = all.copyOfRange(16, 28)
            val ct = all.copyOfRange(28, all.size)
            val ci = Cipher.getInstance("AES/GCM/NoPadding")
            ci.init(Cipher.DECRYPT_MODE, derive(pass, salt), GCMParameterSpec(128, iv))
            String(ci.doFinal(ct), Charsets.UTF_8)
        }
    } catch (e: Throwable) { null }

    private fun log(kind: String, bytes: Int) {
        val o = JSONObject()
        o.put("kind", kind)
        o.put("bytes", bytes)
        o.put("d", java.time.LocalDate.now().toString() + " " + java.time.LocalTime.now().withNano(0).toString())
        S.store(requireContext(), "s350_log").add(o)
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "نسخة احتياطية مشفّرة", "بلا خادم · بلا إنترنت · كلمة سر منك", "◈")
        S.kv(c, s, "مفاتيح جاهزة للنسخ", S2.n(kvJson().length()), bold = true)
        S.kv(c, s, "الطريقة", "PBKDF2-SHA256 + AES-GCM 256", bold = true)
        S.kv(c, s, "بين الأجهزة", "مؤجل — التطبيق شخصي على جهاز واحد", color = B4.emeraldInk(c), bold = true)
        S.note(c, s, "المفتاح مش بيتخزّن في أي مكان: بيتولّد من كلمة السر كل مرة. نسيت كلمة السر = النسخة ما بتتفتحش.")

        val mk = B4.card(c, col)
        B4.cardHead(c, mk, "تصدير", "ينتج نص مشفّر تشيله معاك", "◇")
        mk.addView(B4.button(c, "اعمل نسخة مشفّرة") {
            S.ask(requireContext(), "كلمة سر النسخة (8 حروف على الأقل)", listOf("كلمة السر" to "")) { v ->
                if (v[0].length < 8) S.info(requireContext(), "قصيرة", "8 حروف على الأقل.")
                else {
                    lastPayload = enc(v[0], payload())
                    lastQr = lastPayload
                    log("تصدير", lastPayload.length)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2))

        if (lastPayload.isNotBlank()) {
            S.kv(c, mk, "حجم النسخة", S2.n(lastPayload.length) + " حرف", bold = true)
            if (lastPayload.length <= 1500) {
                val img = ImageView(c)
                // ١٩ ديسمبر ٢٠٢٦: وصف وصول — كان صورة بلا وصف.
                img.contentDescription = "رمز QR لنسخة النقل"
                try {
                    img.setImageBitmap(com.daftari.app.tools.Qr.make(lastQr, 720))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                mk.addView(img, LinearLayout.LayoutParams(B4.dp(c, 200), B4.dp(c, 200)).apply { topMargin = B4.dp(c, 8) })
                S.note(c, mk, "الـQR مقروء من جهاز تاني بكاميرا — النسخة نفسها مشفّرة.")
            } else {
                S.note(c, mk, "النسخة أكبر من الـQR. استخدم «شارك النص».")
            }
            mk.addView(B4.button(c, "شارك النص المشفّر", filled = false) {
                try {
                    val i = Intent(Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(Intent.EXTRA_TEXT, lastPayload)
                    startActivity(Intent.createChooser(i, "مشاركة النسخة"))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        }

        val imp = B4.card(c, col)
        B4.cardHead(c, imp, "استيراد", "لزق النص المشفّر + كلمة السر", "◇")
        imp.addView(B4.button(c, "استورد نسخة") {
            S.ask(requireContext(), "النص المشفّر", listOf("النص" to "")) { a ->
                S.ask(requireContext(), "كلمة السر", listOf("كلمة السر" to "")) { b ->
                    val plain = dec(b[0], a[0])
                    if (plain == null) S.info(requireContext(), "ما اتفتحتش", "كلمة السر غلط أو النص ناقص.")
                    else {
                        var n = 0
                        try {
                            val o = JSONObject(plain)
                            val kv = o.optJSONObject("kv")
                            if (kv != null) {
                                val sp = requireContext().getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)
                                val ed = sp.edit()
                                val it = kv.keys()
                                while (it.hasNext()) {
                                    val k = it.next()
                                    if (k.startsWith("s350_")) continue
                                    ed.putString(k, kv.optString(k))
                                    n++
                                }
                                ed.apply()
                            }
                        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                        log("استيراد", n)
                        S.info(requireContext(), "تم", "اتقرأ " + S2.n(n) + " مفتاح.")
                        reload()
                    }
                }
            }
        }, LinearLayout.LayoutParams(-1, -2))

        val lg = B4.card(c, col)
        B4.cardHead(c, lg, "سجل النسخ", "كل عملية بتاريخها", "◇")
        val rows = S.store(c, "s350_log").list()
        if (rows.isEmpty()) S.empty(c, lg, "مفيش نسخ بعد")
        for (o in rows) {
            S.kv(c, lg, o.optString("kind"), o.optString("d") + " · " + S2.n(o.optInt("bytes", 0)))
        }
        if (rows.isNotEmpty()) lg.addView(B4.button(c, "امسح السجل", filled = false) {
            S.store(requireContext(), "s350_log").clear(); reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        B4.footer(c, col, "تشفير محلي · مفتاح من كلمة سرك وحدك")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "نسخة احتياطية", "ITM-0350 · مشفّرة بلا خادم")
        col = c0
        reload()
        return sv
    }
}
