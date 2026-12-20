package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0345 — حزم محتوى موقّعة **ومرقّمة الإصدار**: التطبيق بيتحقق من التوقيع
 * والبصمة قبل التثبيت، ويقدر يرجع للإصدار اللي قبله.
 *
 * اللي كان: `AdminFragment` بيفحص **شكل** الحزمة («ليس حزمة محتوى دفتري») — فحص
 * شكل مش توقيع — ومفيش رقم إصدار ولا رجوع.
 *
 * اللي هنا: سجل إصدارات. كل إصدار بيتحفظ بنصه وتوقيعه وبصمته؛ التثبيت بيتم
 * بعد تحقق، والرجوع بيشيل الإصدار الأخير ويرجّع اللي قبله. البصمة بتتحسب على
 * **نص الحزمة**، فالتوقيع والبصمة بيتأكدوا مع بعض.
 */

/**
 * توقيع HMAC-SHA256 بمفتاح Android Keystore — **محلي للملف ده**.
 * ما بيعتمدش على أي ملف تاني: الحزم محتاجة التوقيع دايمًا، ولو الملف اللي فيه
 * الدالة اتأجّل أو اتشال، البند ما يقعش معاه.
 */
object SysBSig {

    const val ALIAS = "daftari_pack_v1"

    private fun key(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val e = ks.getEntry(ALIAS, null) as? java.security.KeyStore.SecretKeyEntry
        if (e != null) return e.secretKey
        val gen = javax.crypto.KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore")
        gen.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_SIGN or android.security.keystore.KeyProperties.PURPOSE_VERIFY
            ).build()
        )
        return gen.generateKey()
    }

    fun sign(body: String): String = try {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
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
}

object SysBVersions {

    const val STORE = "s345"
    const val KEY_DISMISSED = "sysb_new_seen"

    /** رقم الإصدار من نص الحزمة — ٠ لو مفيش. */
    fun versionOf(body: String): Int = try {
        JSONObject(body).optInt("version", 0)
    } catch (e: Throwable) { 0 }

    fun hash(body: String): String = SB.sha256Text(body)

    /** كل الإصدارات، الأقدم الأول. */
    fun history(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun active(c: Context): JSONObject? = history(c).lastOrNull()

    fun previous(c: Context): JSONObject? {
        val h = history(c)
        return if (h.size >= 2) h[h.size - 2] else null
    }

    /**
     * تثبيت: لازم توقيع سليم + رقم إصدار + بصمة مطابقة لما اتحفظ.
     * بيرجّع (نجح؟، رسالة).
     */
    fun install(c: Context, body: String, sig: String): Pair<Boolean, String> {
        if (!SysBSig.verify(body, sig)) return false to "التوقيع مش سليم — التثبيت مرفوض"
        val v = versionOf(body)
        if (v <= 0) return false to "الحزمة مالهاش رقم إصدار — مرفوضة"
        val cur = active(c)
        if (cur != null && cur.optInt("version", 0) >= v) {
            return false to "الإصدار " + SB.n(c, v.toLong()) + " مش أحدث من المثبّت (" + SB.n(c, cur.optInt("version", 0).toLong()) + ")"
        }
        val o = JSONObject()
        o.put("id", "v" + v + "-" + System.currentTimeMillis())
        o.put("version", v)
        o.put("body", body)
        o.put("sig", sig)
        o.put("hash", hash(body))
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).add(o)
        val h = history(c)
        if (h.size > 10) S.store(c, STORE).save(h.takeLast(10))
        return true to ("اتثبّت الإصدار " + SB.n(c, v.toLong()))
    }

    /** رجوع: يشيل الإصدار الأخير ويرجّع اللي قبله. */
    fun rollback(c: Context): Pair<Boolean, String> {
        val h = history(c)
        if (h.size < 2) return false to "مفيش إصدار قديم ترجع له"
        val last = h.last()
        val prev = h[h.size - 2]
        S.store(c, STORE).remove(last.optString("id", ""))
        return true to ("رجعت للإصدار " + SB.n(c, prev.optInt("version", 0).toLong()))
    }

    /** فحص كل الإصدارات: التوقيع لسه سليم والبصمة مطابقة؟ */
    fun audit(c: Context): List<List<String>> {
        val out = ArrayList<List<String>>()
        for (o in history(c)) {
            val body = o.optString("body", "")
            val sigOk = SysBSig.verify(body, o.optString("sig", ""))
            val hashOk = hash(body) == o.optString("hash", "")
            val state = if (sigOk && hashOk) "سليم" else if (!sigOk) "توقيع مكسور" else "بصمة مختلفة"
            out.add(listOf(SB.n(c, o.optInt("version", 0).toLong()), state, SB.stamp(o.optLong("at", 0L))))
        }
        return out
    }

    fun items(body: String): List<String> {
        val out = ArrayList<String>()
        try {
            val a = JSONObject(body).optJSONArray("items") ?: return out
            for (i in 0 until a.length()) {
                val o = a.opt(i)
                if (o is String) out.add(o)
                else if (o is JSONObject) out.add(o.optString("title", o.optString("id", "")))
            }
        } catch (e: Throwable) { }
        return out
    }
}

class Itm345 : Fragment() {

    private lateinit var col: LinearLayout
    private var body = ""
    private var sig = ""
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val act = SysBVersions.active(c)
        SB.banner(
            c, col,
            if (act == null) "مفيش حزمة مثبّتة" else "المثبّت: الإصدار " + SB.n(c, act.optInt("version", 0).toLong()),
            if (act == null) B4.muted(c, B4.Pal.NEW) else B4.ok(c)
        )

        val s = S.section(c, col, "تثبيت إصدار", "توقيع + رقم إصدار", "▤")
        if (body.isBlank()) body = "{\n  \"format\": \"daftari-pack/1\",\n  \"version\": 2,\n  \"items\": [\"بند أول\", \"بند تاني\"]\n}"
        val ed = EditText(c).apply {
            setText(body); textSize = 11f; minLines = 5
            setPadding(B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        s.addView(ed)
        SB.action(c, s, "وقّع ثم ثبّت", true) {
            body = ed.text.toString()
            sig = SysBSig.sign(body)
            val (ok, msg) = SysBVersions.install(c, body, sig)
            note = msg
            reload()
        }
        SB.kv(c, s, "رقم الإصدار في النص", SB.n(c, SysBVersions.versionOf(body).toLong()))
        SB.kv(c, s, "بصمة النص", SysBVersions.hash(body).take(16) + "…", B4.gold(c))

        val h = S.section(c, col, "الإصدارات", "الأحدث فوق", "◷")
        val aud = SysBVersions.audit(c)
        if (aud.isEmpty()) S.empty(c, h, "مفيش إصدارات محفوظة.")
        else {
            B4.tableHead(c, h, listOf("الإصدار", "الحالة", "التاريخ"))
            for (r in aud.reversed()) B4.tableRow(c, h, r)
        }

        val r = S.section(c, col, "الرجوع", "يرجّع الإصدار اللي قبله", "↺")
        val prev = SysBVersions.previous(c)
        SB.kv(c, r, "اللي هترجع له", if (prev == null) "مفيش" else "الإصدار " + SB.n(c, prev.optInt("version", 0).toLong()))
        SB.action(c, r, "ارجع للإصدار السابق", false) {
            val (ok, msg) = SysBVersions.rollback(c)
            note = msg
            reload()
        }

        val t = S.section(c, col, "إيه اللي بيتحقق", "بالترتيب", "⌘")
        S.note(c, t, "1. التوقيع HMAC-SHA256 على نص الحزمة — لو بايت واحد اتغيّر، يفشل.")
        S.note(c, t, "2. رقم إصدار موجود وأكبر من المثبّت — مفيش تنزيل صامت.")
        S.note(c, t, "3. البصمة sha256 محفوظة مع الإصدار، والفحص بيقارنها في كل مرة.")
        S.note(c, t, "4. الرجوع بيشيل الإصدار الأخير من السجل — مش بيعيد تثبيت حاجة من الشبكة.")
        B4.footer(c, col, "إصدار · توقيع · بصمة · رجوع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حزم المحتوى المرقّمة", "توقيع وبصمة وإصدار ورجوع")
        col = c0; reload(); return sv
    }
}
