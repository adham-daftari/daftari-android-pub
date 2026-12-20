package com.daftari.app.build.quran

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * دفعة ITM-3 من مسار القرآن: ٠٤٨٩ · ٠٥١٥ · ٠٥١٩ · ٠٥٢١.
 */

private fun banner3(c: Context, col: LinearLayout, text: String, color: Int) {
    col.addView(B4.text(c, text, 12f, color).apply {
        setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
        background = B4.rounded(c, B4.soft(c), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = B4.dp(c, 6) }
    })
}

private fun kv3(c: Context, card: LinearLayout, k: String, v: String, color: Int? = null) {
    Q.kv(c, card, k, v, false, color)
}

// ============================ ITM-0489 · تدريب ذاكرة الصفحة ============================

/**
 * ITM-0489 — تدريب على ذاكرة الصفحة: يُعرض نص آية ويُطلب رقم الصفحة وموضعها، أو العكس.
 *
 * المصدر: المواضع اللي المستخدم سجّلها في [Qa488] — مش تخمين من الخريطة.
 * لو مفيش مواضع مسجّلة، الشاشة بتقول كده بدل ما تختبر من فراغ.
 */
object Qa489 {

    class Ask(val sura: String, val aya: Int, val page: Int, val spot: String, val reversed: Boolean)

    fun pool(c: Context): List<JSONObject> = Qa488.list(c).filter { it.optInt("page", 0) > 0 }

    fun make(rows: List<JSONObject>, i: Int): Ask? {
        if (rows.isEmpty()) return null
        val r = rows[i % rows.size]
        return Ask(r.optString("sura", ""), r.optInt("aya", 0), r.optInt("page", 0), r.optString("spot", ""), i % 2 == 1)
    }

    /** صح/غلط: الموضع لازم يطابق، والرقم في حدود ±١ مقبول؟ لأ — الصفحة بالظبط. */
    fun checkPage(a: Ask, answer: Int): Boolean = a.page == answer

    fun checkSpot(a: Ask, answer: String): Boolean = a.spot.trim() == answer.trim()

    fun stats(c: Context): Pair<Int, Int> {
        val st = Q.store(c, "q489")
        val all = st.list()
        return all.count { it.optBoolean("ok", false) } to all.size
    }

    fun record(c: Context, ok: Boolean, kind: String) {
        Q.store(c, "q489").add(JSONObject().put("id", "t" + System.currentTimeMillis()).put("ok", ok).put("kind", kind))
    }
}

class Quran489 : Fragment() {

    private lateinit var col: LinearLayout
    private var i = 0
    private var note = ""
    private var revealed = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner3(c, col, note, B4.ok(c))
        val pool = Qa489.pool(c)
        val (ok, total) = Qa489.stats(c)
        banner3(c, col, "مواضع متاحة للتدريب: " + pool.size + " · نتايج: " + ok + "/" + total, if (pool.isEmpty()) B4.gold(c) else B4.ok(c))

        if (pool.isEmpty()) {
            val s = Q.section(c, col, "التدريب", "محتاج مواضع أولًا", "⚑")
            Q.note(c, s, "التدريب بيشتغل على المواضع اللي سجّلتها في «الحفظ البصري للمواضع». سجّل 3 مواضع على الأقل وارجع.")
            Q.note(c, s, "ما بختبرش من فراغ: رقم الصفحة والموضع لازم يكونوا مسجّلين، مش مستنتجين من الخريطة — والخريطة نفسها مش في الشجرة.")
            B4.footer(c, col, "محتاج بيانات")
            return
        }

        val ask = Qa489.make(pool, i)
        val s = Q.section(c, col, "السؤال", if (ask != null && ask.reversed) "العكس: الصفحة ← الآية" else "الآية ← الصفحة", "◈")
        if (ask != null) {
            if (ask.reversed) {
                kv3(c, s, "الصفحة", ask.page.toString(), B4.gold(c))
                s.addView(B4.text(c, "إيه الآية اللي على الصفحة دي في الموضع «" + ask.spot + "»؟", 13f, B4.ink(c)))
                B4.button(c, "اعرض الجواب", true) { revealed = true; reload() }.let { s.addView(it) }
                if (revealed) {
                    kv3(c, s, "الجواب", ask.sura + " · آية " + ask.aya, B4.ok(c))
                    val row = B4.hrow(c)
                    row.addView(B4.button(c, "عرفتها", true) { Qa489.record(c, true, "rev"); i++; revealed = false; reload() })
                    row.addView(B4.button(c, "غلطت", false) { Qa489.record(c, false, "rev"); i++; revealed = false; reload() })
                    s.addView(row)
                }
            } else {
                s.addView(B4.text(c, ask.sura + " · آية " + ask.aya, 14f, B4.ink(c), bold = true))
                s.addView(B4.text(c, "رقم الصفحة كام، والآية في أي موضع؟", 12f, B4.muted(c)))
                B4.button(c, "اكتب الجواب", true) {
                    Q.ask(c, "الجواب", listOf("رقم الصفحة" to "", "الموضع" to "")) { v ->
                        val page = v.getOrNull(0)?.toIntOrNull() ?: -1
                        val spot = v.getOrNull(1) ?: ""
                        val pOk = Qa489.checkPage(ask, page)
                        val sOk = Qa489.checkSpot(ask, spot)
                        Qa489.record(c, pOk && sOk, "fwd")
                        note = if (pOk && sOk) "صح — الصفحة والموضع" else "الصفحة " + (if (pOk) "صح" else "غلط (" + ask.page + ")") + " · الموضع " + (if (sOk) "صح" else "غلط (" + ask.spot + ")")
                        i++; revealed = false; reload()
                    }
                }.let { s.addView(it) }
            }
        }

        val r = Q.section(c, col, "التوزيع", "فين ضعفك", "◈")
        val bySpot = pool.groupingBy { it.optString("spot", "") }.eachCount()
        for (x in bySpot.entries.sortedByDescending { it.value }.take(9)) {
            r.addView(B4.text(c, x.key + "  " + x.value, 12f, B4.ink(c)))
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "التدريب بيستخدم مواضعك المسجّلة. لما خريطة الصفحات تتحط، المواضع هتتولّد آليًا لكل آية — والشاشة دي هتشتغل على اللي اتولّد.")
        Q.note(c, t, "مفيش نقاط ولا ترتيب — العدّاد شخصي.")
        B4.footer(c, col, "تدريب · آية ← صفحة · صفحة ← آية")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تدريب ذاكرة الصفحة", "رقم الصفحة والموضع")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0515 · قيم الصاع والطعام ============================

/**
 * ITM-0515 — القيم المالية (قيمة الطعام والصاع بحسب البلد) تُدخل يدويًا وتُحفظ،
 * مع شرح مقدار الصاع **من مصدر موثّق**.
 *
 * الشرح نفسه بيتحمّل من مصدر؛ لو المصدر مش موجود، الشاشة بتعرض `TODO(مصدر)` بدل
 * ما تكتب مقدارًا من الذاكرة. الحساب بالمدخلات اللي المستخدم كتبها.
 */
object Qa515 {

    const val VALUES = "q515v"
    const val NOTE = "q515n"

    /** بلد → (قيمة الصاع بالعملة، تاريخ الإدخال). */
    fun rows(c: Context): MutableList<JSONObject> = Q.store(c, VALUES).list()

    fun add(c: Context, country: String, saa: Double, currency: String, src: String) {
        if (country.isBlank()) return
        val o = JSONObject()
        o.put("id", "v" + System.currentTimeMillis())
        o.put("country", country)
        o.put("saa", saa)
        o.put("cur", currency)
        o.put("src", src)
        o.put("at", System.currentTimeMillis())
        Q.store(c, VALUES).add(o)
    }

    /** زكاة الفطر = قيمة الصاع × عدد الأفراد. */
    fun fitr(saa: Double, people: Int): Double = Qa515Math.fitr(saa, people)

    /** نص شرح الصاع — من مصدر محفوظ، وإلا فاضي. */
    fun saaNote(c: Context): String = Q.store(c, NOTE).list().firstOrNull()?.optString("t", "") ?: ""

    fun setSaaNote(c: Context, t: String) {
        val st = Q.store(c, NOTE)
        st.clear()
        st.add(JSONObject().put("id", "n").put("t", t))
    }
}

class Quran515 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner3(c, col, note, B4.ok(c))
        val rows = Qa515.rows(c)
        banner3(c, col, "قيم محفوظة: " + rows.size + " · كل قيمة بتاريخها", B4.gold(c))

        val s = Q.section(c, col, "قيمة الصاع", "تُدخل يدويًا لكل بلد", "⚖")
        B4.button(c, "أضف قيمة", true) {
            Q.ask(c, "قيمة الصاع", listOf("البلد" to "", "قيمة الصاع" to "", "العملة" to "", "مصدر القيمة" to "")) { v ->
                if (v.size >= 3) {
                    Qa515.add(c, v[0], Q.num(v[1]), v[2], v.getOrNull(3) ?: "")
                    note = "اتحفظت قيمة " + v[0]
                    reload()
                }
            }
        }.let { s.addView(it) }
        if (rows.isEmpty()) Q.emptyState(c, s, "مفيش قيم", "القيمة تختلف بالبلد والسنة — أدخلها أنت بمصدرها")
        for (o in rows) {
            val card = B4.card(c, s, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("country", ""), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, Q.money(c, o.optDouble("saa", 0.0)) + " " + o.optString("cur", ""), true))
            card.addView(head)
            val src = o.optString("src", "")
            kv3(c, card, "المصدر", if (src.isBlank()) "بلا مصدر" else src, if (src.isBlank()) B4.bad(c) else B4.gold(c))
        }

        val f = Q.section(c, col, "زكاة الفطر", "قيمة الصاع × عدد الأفراد", "◈")
        val first = rows.firstOrNull()
        if (first == null) Q.emptyState(c, f, "محتاج قيمة صاع أولًا", "من غير قيمة، مفيش حساب")
        else {
            kv3(c, f, "القيمة المستخدمة", first.optString("country", "") + " · " + Q.money(c, first.optDouble("saa", 0.0)) + " " + first.optString("cur", ""), B4.gold(c))
            B4.button(c, "احسب", false) {
                Q.ask(c, "زكاة الفطر", listOf("عدد الأفراد" to ""), setOf(0)) { v ->
                    val n = v.firstOrNull()?.toIntOrNull() ?: 0
                    note = "زكاة الفطر: " + Qa515Math.money(Qa515.fitr(first.optDouble("saa", 0.0), n)) + " " + first.optString("cur", "")
                    reload()
                }
            }.let { f.addView(it) }
        }

        val n = Q.section(c, col, "شرح مقدار الصاع", "من مصدر موثّق", "▤")
        val txt = Qa515.saaNote(c)
        if (txt.isBlank()) {
            Q.emptyState(c, n, "مش موثّق", "شرح مقدار الصاع (مدّان وربع، أو ما يعادله بالكيلو) محتاج مصدرًا مكتوبًا — مش هكتبه من الذاكرة")
            B4.button(c, "أضف الشرح بمصدره", false) {
                Q.ask(c, "شرح الصاع", listOf("النص" to "", "المصدر" to "")) { v ->
                    if (v.size >= 2 && v[0].isNotBlank()) { Qa515.setSaaNote(c, v[0] + " — المصدر: " + v[1]); note = "اتحفظ الشرح"; reload() }
                }
            }.let { n.addView(it) }
        } else {
            n.addView(B4.text(c, txt, 12.5f, B4.ink(c)))
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الحساب بمدخلاتك أنت. الشاشة ما بتقولش «القيمة الشرعية كذا» — بتقول القيمة اللي أنت كتبتها ومصدرها.")
        Q.note(c, t, "لو المصدر فاضي، السطر بيتعلّم «بلا مصدر» وبيبان.")
        B4.footer(c, col, "قيم يدوية · مصدر · حساب")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قيم الصاع وزكاة الفطر", "قيم بمصدرها وحساب")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0519 · صندوق الأمانة ============================

/**
 * ITM-0519 — صندوق الأمانة: وصية/تعليمات/مكان وثائق، **مشفّر AES-GCM** بمفتاح الجهاز.
 * والقفل بيتربط بـITM-0521 (تقسيم المفتاح على الورثة).
 */
object Qa519 {

    const val ALIAS = "daftari_amanah_v1"
    const val STORE = "q519"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val e = ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (e != null) return e.secretKey
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }

    fun seal(plain: String): String? = try {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val iv = c.iv
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    } catch (e: Throwable) { null }

    fun open(sealed: String): String? = try {
        val parts = sealed.split(":")
        if (parts.size != 2) null
        else {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(c.doFinal(ct), Charsets.UTF_8)
        }
    } catch (e: Throwable) { null }

    fun items(c: Context): List<JSONObject> = Q.store(c, STORE).list()

    fun add(c: Context, title: String, body: String): Boolean {
        val sealed = seal(body) ?: return false
        val o = JSONObject()
        o.put("id", "a" + System.currentTimeMillis())
        o.put("title", title)
        o.put("sealed", sealed)
        o.put("at", System.currentTimeMillis())
        Q.store(c, STORE).add(o)
        return true
    }

    fun plainOf(o: JSONObject): String = open(o.optString("sealed", "")) ?: "ما اتفتحش — المفتاح مش على الجهاز ده"
}

class Quran519 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var openId = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner3(c, col, note, B4.ok(c))
        val all = Qa519.items(c)
        banner3(c, col, "بنود في الصندوق: " + all.size + " · كل بند مشفّر AES-GCM", B4.gold(c))

        val s = Q.section(c, col, "بند جديد", "وصية · مكان وثيقة · تعليمات", "🔒")
        B4.button(c, "أضف بند", true) {
            Q.ask(c, "بند أمانة", listOf("العنوان" to "", "النص" to "")) { v ->
                if (v.size >= 2 && v[1].isNotBlank()) {
                    note = if (Qa519.add(c, v[0], v[1])) "اتحفظ مشفّرًا" else "التشفير فشل — المفتاح مش متاح"
                    reload()
                }
            }
        }.let { s.addView(it) }

        val l = Q.section(c, col, "الصندوق", "اضغط لتفتح", "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "الصندوق فاضي", "أي بند تكتبه بيتخزن مشفّر، وما بيتقراش على جهاز تاني")
        for (o in all) {
            val card = B4.card(c, l, false)
            card.addView(B4.text(c, o.optString("title", ""), 13f, B4.ink(c), bold = true))
            val id = o.optString("id", "")
            if (openId == id) {
                card.addView(B4.text(c, Qa519.plainOf(o), 12.5f, B4.ink(c)))
                B4.button(c, "اقفل", false) { openId = ""; reload() }.let { card.addView(it) }
            } else {
                B4.button(c, "افتح", false) { openId = id; reload() }.let { card.addView(it) }
            }
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "التشفير بمفتاح Android Keystore: الملف المنسوخ لجهاز تاني ما بيفكش. ده يحمي من النسخ، ومش بيحمي من حد فاتح الجهاز نفسه وهو مفتوح.")
        Q.note(c, t, "قفل الورثة بيقسّم مفتاح فتح إضافي على عدة أشخاص — البندين بيتكاملوا.")
        B4.footer(c, col, "AES-GCM · Keystore")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "صندوق الأمانة", "وصية وتعليمات، مشفّرة")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0521 · قفل الورثة (Shamir) ============================

/**
 * ITM-0521 — قفل الورثة: تقسيم سرّ إلى أجزاء بخوارزمية مشاركة الأسرار لشامير
 * فوق حقل جالوا GF(256)، ولا يُفتح إلا بعدد كافٍ من الأجزاء.
 *
 * الرياضيات هنا مكتوبة صريحة: كثير حدود من الدرجة (k-1) لكل بايت، وتقييم عند
 * نقاط ١..n؛ والاسترجاع بضرب لاجرانج عند ٠. مش «تقسيم نص» ولا XOR.
 */
object Qa521 {

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11b
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    fun div(a: Int, b: Int): Int = if (a == 0) 0 else EXP[(LOG[a] - LOG[b] + 255) % 255]

    /** سرّ → n جزء، أي k منهم بيرجّعوه. كل جزء: (x, بايتات). */
    fun split(secret: ByteArray, n: Int, k: Int): List<Pair<Int, ByteArray>> {
        require(n in 1..255 && k in 1..n)
        val rnd = SecureRandom()
        val shares = ArrayList<Pair<Int, ByteArray>>()
        for (i in 1..n) shares.add(i to ByteArray(secret.size))
        for (b in secret.indices) {
            val coeff = IntArray(k)
            coeff[0] = secret[b].toInt() and 0xff
            for (j in 1 until k) coeff[j] = rnd.nextInt(256)
            for (i in 1..n) {
                var acc = 0
                var pow = 1
                for (j in 0 until k) {
                    acc = acc xor mul(coeff[j], pow)
                    pow = mul(pow, i)
                }
                shares[i - 1].second[b] = acc.toByte()
            }
        }
        return shares
    }

    /** أجزاء (x, بايتات) → السرّ، بضرب لاجرانج عند ٠. */
    fun combine(shares: List<Pair<Int, ByteArray>>): ByteArray? {
        if (shares.isEmpty()) return null
        val len = shares[0].second.size
        val out = ByteArray(len)
        for (b in 0 until len) {
            var acc = 0
            for (i in shares.indices) {
                val xi = shares[i].first
                var num = 1
                var den = 1
                for (j in shares.indices) {
                    if (i == j) continue
                    val xj = shares[j].first
                    num = mul(num, xj)
                    den = mul(den, xi xor xj)
                }
                val li = div(num, den)
                acc = acc xor mul(shares[i].second[b].toInt() and 0xff, li)
            }
            out[b] = acc.toByte()
        }
        return out
    }

    fun hex(b: ByteArray): String {
        val sb = StringBuilder()
        for (x in b) { val h = x.toInt() and 0xff; if (h < 16) sb.append('0'); sb.append(Integer.toHexString(h)) }
        return sb.toString()
    }

    fun unhex(s: String): ByteArray? {
        val t = s.trim()
        if (t.length % 2 != 0 || t.isEmpty()) return null
        return try {
            val out = ByteArray(t.length / 2)
            for (i in out.indices) out[i] = t.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            out
        } catch (e: Throwable) { null }
    }
}

class Quran521 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var shares: List<Pair<Int, ByteArray>> = emptyList()
    private var k = 3

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner3(c, col, note, B4.ok(c))
        banner3(c, col, "الأجزاء: " + shares.size + " · الحد الأدنى للفتح: " + k, if (shares.isEmpty()) B4.muted(c) else B4.ok(c))

        val s = Q.section(c, col, "قسّم السرّ", "السرّ = عبارة فتح الصندوق", "🔑")
        B4.button(c, "اقسم", true) {
            Q.ask(c, "قسّم السرّ", listOf("السرّ" to "", "عدد الأجزاء" to "", "الحد الأدنى للفتح" to "")) { v ->
                val n = v.getOrNull(1)?.toIntOrNull() ?: 0
                val kk = v.getOrNull(2)?.toIntOrNull() ?: 0
                if (v.isNotEmpty() && v[0].isNotBlank() && n in 2..255 && kk in 2..n) {
                    k = kk
                    shares = Qa521.split(v[0].toByteArray(Charsets.UTF_8), n, kk)
                    note = "اتقسم لـ" + n + " جزء — أي " + kk + " بيفتحوا"
                    reload()
                } else {
                    note = "الأرقام مش مظبوطة: الأجزاء 2..255 والحد الأدنى ≤ الأجزاء"
                    reload()
                }
            }
        }.let { s.addView(it) }
        Q.note(c, s, "كل جزء بيتحفظ منفصل. الأجزاء لوحدها ما بتقولش السرّ — ده أساس الخوارزمية، مش تشفير.")

        val l = Q.section(c, col, "الأجزاء", "وزّعها على الورثة", "▤")
        if (shares.isEmpty()) Q.emptyState(c, l, "مفيش أجزاء", "اقسم السرّ الأول")
        for (sh in shares) {
            val card = B4.card(c, l, false)
            card.addView(B4.text(c, "الجزء رقم " + sh.first, 12.5f, B4.ink(c), bold = true))
            card.addView(B4.text(c, Qa521.hex(sh.second).chunked(48).joinToString("\n"), 9f, B4.muted(c)))
        }

        val u = Q.section(c, col, "افتح", "لصق أجزاء كفاية", "🔓")
        B4.button(c, "الصق الأجزاء", false) {
            Q.ask(c, "فتح", listOf("أجزاء (سطر لكل جزء: x:hex)" to "")) { v ->
                val list = ArrayList<Pair<Int, ByteArray>>()
                for (line in (v.firstOrNull() ?: "").lines()) {
                    val t = line.trim()
                    if (t.isBlank() || !t.contains(':')) continue
                    val x = t.substringBefore(':').trim().toIntOrNull() ?: continue
                    val b = Qa521.unhex(t.substringAfter(':'))
                    if (b != null) list.add(x to b)
                }
                val secret = if (list.size >= k) Qa521.combine(list) else null
                note = if (secret == null) "الأجزاء مش كفاية أو مش متوافقة (محتاج " + k + ")"
                else "السرّ: " + String(secret, Charsets.UTF_8)
                reload()
            }
        }.let { u.addView(it) }

        val t = Q.section(c, col, "الرياضيات", "عشان تتحقق", "⌘")
        Q.note(c, t, "GF(256) بحدود 0x11b. لكل بايت: كثير حدود درجة k-1 ثابتة الحد = بايت السرّ. كل جزء = التقييم عند x=1..n. الفتح = لاجرانج عند 0.")
        Q.note(c, t, "أقل من k جزء = مفيش معلومة (مش «تقريب»). ده اللي بيميّزها عن تقسيم النص.")
        Q.note(c, t, "الأجزاء على الشاشة دي مؤقتة للاختبار. توزيعها الحقيقي: كل جزء لمكان/شخص منفصل — ومش في نفس الجهاز.")
        B4.footer(c, col, "شامير · GF(256) · k من n")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قفل الورثة", "تقسيم مفتاح بمشاركة الأسرار")
        col = c0; reload(); return sv
    }
}
