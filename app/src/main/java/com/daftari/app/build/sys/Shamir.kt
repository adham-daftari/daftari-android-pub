package com.daftari.app.build.sys

import java.security.SecureRandom

/**
 * مشاركة الأسرار لشامير على GF(256) — محرك نقي، بلا أندرويد ولا تخزين.
 *
 * الفكرة: السر بيتقسم لـ[n] جزء، وأي [k] جزء بيعيد بناء السر، وأي عدد أقل ما بيعرفش
 * عنه حاجة. كل بايت في السر بيبقى معامل ثابت في كثيرة حدود من درجة k−1، والأجزاء
 * بتتحسب عند نقاط مختلفة.
 *
 * **مفيش خادم ومفيش مفتاح محفوظ:** الأجزاء هي الطريقة الوحيدة لاسترجاع السر.
 */
object Shamir {

    // حقل GF(2^8) بكثيرة الحدود x^8 + x^4 + x^3 + x + 1 (نفس اللي AES بيستخدمها)
    private fun mul(a0: Int, b0: Int): Int {
        var a = a0 and 0xFF; var b = b0 and 0xFF; var r = 0
        while (b > 0) {
            if (b and 1 == 1) r = r xor a
            val hi = a and 0x80
            a = (a shl 1) and 0xFF
            if (hi != 0) a = a xor 0x1B
            b = b shr 1
        }
        return r and 0xFF
    }

    private fun pow(a0: Int, e0: Int): Int {
        var a = a0 and 0xFF; var e = e0; var r = 1
        while (e > 0) {
            if (e and 1 == 1) r = mul(r, a)
            a = mul(a, a); e = e shr 1
        }
        return r
    }

    private fun inv(a: Int): Int = if (a == 0) 0 else pow(a, 254)

    private fun div(a: Int, b: Int): Int = mul(a, inv(b))

    /**
     * تقسيم [secret] إلى [n] جزء، وأي [k] منهم يكفي.
     * كل جزء = بايت واحد للرقم التسلسلي (1..n) + بايت لكل بايت من السر.
     */
    fun split(secret: ByteArray, n: Int, k: Int, rand: SecureRandom = SecureRandom()): List<ByteArray> {
        require(secret.isNotEmpty()) { "secret empty" }
        require(k in 2..n) { "k must be 2..n" }
        require(n in 2..255) { "n must be 2..255" }
        val shares = ArrayList<ByteArray>(n)
        // لكل بايت من السر: معاملات عشوائية من الدرجة k−1
        val coeffs = Array(secret.size) { IntArray(k) }
        for (i in secret.indices) {
            coeffs[i][0] = secret[i].toInt() and 0xFF
            for (j in 1 until k) coeffs[i][j] = rand.nextInt(256)
        }
        for (x in 1..n) {
            val out = ByteArray(secret.size + 1)
            out[0] = x.toByte()
            for (i in secret.indices) {
                var y = 0
                var xp = 1
                for (j in 0 until k) {
                    y = y xor mul(coeffs[i][j], xp)
                    xp = mul(xp, x)
                }
                out[i + 1] = y.toByte()
            }
            shares.add(out)
        }
        return shares
    }

    /** استرجاع السر من أي [k] جزء أو أكتر. */
    fun combine(shares: List<ByteArray>): ByteArray {
        require(shares.isNotEmpty()) { "no shares" }
        val len = shares[0].size - 1
        require(shares.all { it.size - 1 == len }) { "share length mismatch" }
        val out = ByteArray(len)
        for (i in 0 until len) {
            var acc = 0
            for (a in shares.indices) {
                val xa = shares[a][0].toInt() and 0xFF
                var num = 1
                var den = 1
                for (b in shares.indices) {
                    if (a == b) continue
                    val xb = shares[b][0].toInt() and 0xFF
                    num = mul(num, xb)          // (0 − xb)
                    den = mul(den, xa xor xb)   // (xa − xb)
                }
                acc = acc xor mul(shares[a][i + 1].toInt() and 0xFF, div(num, den))
            }
            out[i] = acc.toByte()
        }
        return out
    }

    /** جزء كنص: الرقم التسلسلي ثم البيانات بترميز hex — عشان ينكتب أو يتصوّر. */
    fun encode(share: ByteArray): String {
        val sb = StringBuilder()
        share.forEach { b -> sb.append(String.format(java.util.Locale.US, "%02X", b.toInt() and 0xFF)) }
        return sb.toString()
    }

    fun decode(text: String): ByteArray? = try {
        val t = text.trim().replace(" ", "").replace("-", "")
        if (t.length < 4 || t.length % 2 != 0) null
        else ByteArray(t.length / 2) { i -> t.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    } catch (e: Throwable) { null }
}
