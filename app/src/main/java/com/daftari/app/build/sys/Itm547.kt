package com.daftari.app.build.sys

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * ITM-0547 — حزمة موقّعة، وشاشة مراجعة قبل التثبيت، وزر إيقاف وإزالة فوري،
 * وقالب مشروع وتوثيق وأمثلة.
 *
 * التوقيع **HMAC-SHA256** بمفتاح في Android Keystore: التوقيع بيتحسب على نص الحزمة
 * نفسه، وأي تغيير في بايت بيكسر التحقق. البصمة بتتعرض قبل التثبيت، والتثبيت
 * ما بيحصلش غير بعد تحقق ناجح.
 *
 * **الحد:** التوقيع هنا متماثل (نفس المفتاح بيوقّع ويتحقق) — ده كافٍ لحماية
 * التطبيق من حزمة معدّلة، ومش كافٍ لتوقيع ناشر خارجي (ده محتاج توقيع بمفتاح
 * عام/خاص). مكتوب في الشاشة.
 */
object SysBPacks {

    const val ALIAS = "daftari_pack_v1"
    const val STORE = "s547"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val e = ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (e != null) return e.secretKey
        val gen = KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build())
        return gen.generateKey()
    }

    fun sign(body: String): String = try {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key())
        val d = mac.doFinal(body.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder()
        for (x in d) {
            val h = x.toInt() and 0xff
            if (h < 16) sb.append('0')
            sb.append(Integer.toHexString(h))
        }
        sb.toString()
    } catch (e: Throwable) { "" }

    fun verify(body: String, sig: String): Boolean {
        if (sig.isBlank()) return false
        val mine = sign(body)
        return mine.isNotEmpty() && mine.equals(sig, ignoreCase = true)
    }

    /** فحص الشكل: حزمة دفتري ولا لأ. */
    fun shape(body: String): JSONObject? = try {
        val o = JSONObject(body)
        if (o.optString("format", "").startsWith("daftari-")) o else null
    } catch (e: Throwable) { null }

    fun install(c: Context, body: String, sig: String): Boolean {
        if (!verify(body, sig)) return false
        val o = JSONObject()
        o.put("body", body)
        o.put("sig", sig)
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).clear()
        S.store(c, STORE).add(o)
        return true
    }

    fun installed(c: Context): JSONObject? = S.store(c, STORE).list().firstOrNull()

    fun uninstall(c: Context) { S.store(c, STORE).clear() }

    /** قالب مشروع — يوضع في مجلد ويوقّع. */
    fun template(): String {
        val o = JSONObject()
        o.put("format", "daftari-pack/1")
        o.put("id", "my-pack")
        o.put("title", "حزمة تجريبية")
        o.put("source", "اكتب مصدر المحتوى ورخصته هنا")
        o.put("items", org.json.JSONArray())
        return o.toString(2)
    }
}

class Itm547 : Fragment() {

    private lateinit var col: LinearLayout
    private var body = ""
    private var sig = ""
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val inst = SysBPacks.installed(c)
        SB.banner(
            c, col,
            if (inst == null) "مفيش حزمة مثبّتة" else "حزمة مثبّتة من " + SB.stamp(inst.optLong("at", 0L)),
            if (inst == null) B4.muted(c, B4.Pal.NEW) else B4.ok(c)
        )

        val s = S.section(c, col, "الحزمة", "الصق نص الحزمة وتوقيعها", "▤")
        if (body.isBlank()) body = SysBPacks.template()
        val ed = EditText(c).apply {
            setText(body)
            textSize = 11f
            minLines = 4
            setPadding(B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        s.addView(ed)
        SB.action(c, s, "وقّع الحزمة", true) {
            body = ed.text.toString()
            sig = SysBPacks.sign(body)
            note = if (sig.isBlank()) "التوقيع فشل — المفتاح مش متاح" else "اتوقّعت · البصمة " + sig.take(16) + "…"
            reload()
        }
        SB.kv(c, s, "التوقيع", if (sig.isBlank()) "مفيش" else sig.take(24) + "…", if (sig.isBlank()) B4.muted(c, B4.Pal.NEW) else B4.gold(c))
        SB.action(c, s, "تحقق من التوقيع", false) {
            body = ed.text.toString()
            val ok = SysBPacks.verify(body, sig)
            note = if (ok) "التوقيع سليم — الحزمة ما اتغيّرتش" else "التوقيع مش مطابق — الحزمة اتغيّرت أو التوقيع غلط"
            reload()
        }

        val r = S.section(c, col, "المراجعة قبل التثبيت", "شوف المحتوى قبل ما توافق", "◉")
        val sh = SysBPacks.shape(body)
        if (sh == null) {
            S.empty(c, r, "الحزمة مش بصيغة دفتري — ما ينفعش تتثبت.")
        } else {
            SB.kv(c, r, "الصيغة", sh.optString("format", ""))
            SB.kv(c, r, "المعرّف", sh.optString("id", ""))
            SB.kv(c, r, "العنوان", sh.optString("title", ""))
            SB.kv(c, r, "المصدر", sh.optString("source", ""), B4.gold(c))
            val items = sh.optJSONArray("items")
            SB.kv(c, r, "عدد العناصر", SB.n(c, (if (items == null) 0 else items.length()).toLong()))
            val okSig = SysBPacks.verify(body, sig)
            SB.kv(c, r, "التوقيع", if (okSig) "سليم" else "غير سليم — التثبيت ممنوع", if (okSig) B4.ok(c) else B4.bad(c))
            if (sh.optString("source", "").isBlank()) {
                r.addView(B4.text(c, "مفيش مصدر للحزمة — التثبيت مسموح بس التحذير مسجّل.", 11f, B4.gold(c)))
            }
            SB.action(c, r, "ثبّت الحزمة", true) {
                val done = SysBPacks.install(c, body, sig)
                note = if (done) "اتثبتت الحزمة" else "التثبيت اترفض — التوقيع مش سليم"
                reload()
            }
        }

        val u = S.section(c, col, "إزالة", "بتشيل الحزمة فورًا", "⛔")
        SB.action(c, u, "أزل الحزمة المثبّتة", false) {
            SysBPacks.uninstall(c)
            note = "اتشالت الحزمة"
            reload()
        }

        val t = S.section(c, col, "القالب والتوثيق", "إيه اللي في الحزمة", "⌘")
        S.note(c, t, "format = daftari-pack/1 · id · title · source · items[]. التوقيع HMAC-SHA256 على نص الحزمة بمفتاح الجهاز.")
        S.note(c, t, "الحد: التوقيع متماثل — بيحمي من حزمة معدّلة على نفس الجهاز، مش بيوقّع ناشر خارجي. ده محتاج توقيع بمفتاح عام/خاص (Ed25519) وهو شغل تاني.")
        B4.footer(c, col, "توقيع · مراجعة · تثبيت · إزالة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حزم المحتوى الموقّعة", "توقيع · مراجعة · تثبيت · إزالة")
        col = c0; reload(); return sv
    }
}
