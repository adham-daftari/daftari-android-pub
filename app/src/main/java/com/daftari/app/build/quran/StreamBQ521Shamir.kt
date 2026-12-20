package com.daftari.app.build.quran

/**
 * ITM-0521 — مشاركة الأسرار لشامير فوق GF(256)، بلا أندرويد.
 *
 * ليه الملف ده موجود: قفل الورثة بيعتمد على إن **k جزء من n** بيرجّعوا السرّ فعلًا،
 * وإن **أقل من k** ما بيرجّعوهوش. الكود كان جوّه الشاشة بلا قياس، والمولّد العشوائي
 * SecureRandom جوه الحساب فمينفعش يتكرر. هنا المولّد بيتحقن، فالاختبار حتمي:
 * نفس السرّ + نفس البذرة = نفس الأجزاء.
 */
object Qa521Shamir {

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    /**
     * جداول GF(2^8) بالمولّد **3** (x+1) وسياسة 0x11b.
     *
     * **عيب كان في الشجرة:** الجدول كان مبني على المولّد 2 (x)، وده **مش** مولّد أولي
     * في 0x11b — مداره ٥١ عنصر بس، فـLOG مغطّي ٥١ قيمة من ٢٥٥، والضرب/القسمة بيرجعوا
     * أرقام غلط لمعظم القيم. النتيجة: `combine` ما كانش بيرجّع السرّ أبدًا — القفل
     * ما بيتفتحش. الجدول هنا مبني على 3، وده مولّد أولي (دورة ٢٥٥).
     */
    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = xtime(x) xor x // x × 3
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    /** ضرب في x (2) جوه GF(2^8) بسياسة 0x11b. */
    private fun xtime(a: Int): Int {
        var v = (a shl 1) and 0xFF
        if (a and 0x80 != 0) v = v xor 0x1b
        return v
    }

    fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    fun div(a: Int, b: Int): Int = if (a == 0) 0 else EXP[(LOG[a] - LOG[b] + 255) % 255]

    /** سرّ → n جزء، أي k منهم بيرجّعوه. [nextByte] بترجّع بايت عشوائي ٠–٢٥٥. */
    fun split(secret: ByteArray, n: Int, k: Int, nextByte: () -> Int): List<Pair<Int, ByteArray>> {
        require(n in 1..255 && k in 1..n) { "n و k لازم يكونوا 1..255 و k<=n" }
        val shares = ArrayList<Pair<Int, ByteArray>>(n)
        for (i in 1..n) shares.add(i to ByteArray(secret.size))
        for (b in secret.indices) {
            val coeff = IntArray(k)
            coeff[0] = secret[b].toInt() and 0xff
            for (j in 1 until k) coeff[j] = nextByte() and 0xff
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
        if (shares.any { it.second.size != len }) return null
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
        for (x in b) {
            val h = x.toInt() and 0xff
            if (h < 16) sb.append('0')
            sb.append(Integer.toHexString(h))
        }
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
