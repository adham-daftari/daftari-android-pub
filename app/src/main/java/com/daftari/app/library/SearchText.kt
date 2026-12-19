package com.daftari.app.library

/**
 * تطبيع نص البحث. لا يعتمد على أندرويد، فيُختبر على الـJVM مباشرة.
 *
 * علامات الترضي والتصلية في كتب المكتبة مكتوبة برموز ليجاتور واحدة (U+FD40–U+FD4A، U+FD5B…)
 * مش بالعبارة الكاملة. من غير توسيعها، الباحث عن «صلى الله عليه وسلم» ما بيلاقيش الصفحات
 * اللي فيها الرمز، والباحث عن الرمز ما بيلاقيش المكتوب — فالنص بيضيع في الاتجاهين.
 *
 * التوسيعات مأخوذة من أسماء المحارف الرسمية في Unicode (UnicodeData.txt، النسخة الحالية):
 *   FD40 ARABIC LIGATURE RAHIMAHU ALLAAH              → رحمه الله
 *   FD41 ARABIC LIGATURE RADI ALLAAHU ANH             → رضي الله عنه
 *   FD42 ARABIC LIGATURE RADI ALLAAHU ANHAA           → رضي الله عنها
 *   FD43 ARABIC LIGATURE RADI ALLAAHU ANHUM           → رضي الله عنهم
 *   FD44 ARABIC LIGATURE RADI ALLAAHU ANHUMAA         → رضي الله عنهما
 *   FD45 ARABIC LIGATURE RADI ALLAAHU ANHUNNA         → رضي الله عنهن
 *   FD46 ARABIC LIGATURE SALLALLAAHU ALAYHI WA-AALIH  → صلى الله عليه وآله
 *   FD47 ARABIC LIGATURE ALAYHI AS-SALAAM             → عليه السلام
 *   FD48 ARABIC LIGATURE ALAYHIM AS-SALAAM            → عليهم السلام
 *   FD49 ARABIC LIGATURE ALAYHIMAA AS-SALAAM          → عليهما السلام
 *   FD4A ARABIC LIGATURE ALAYHI AS-SALAATU WAS-SALAAM → عليه الصلاة والسلام
 *   FDFA ARABIC LIGATURE SALLALLAHOU ALAYHE WASALLAM  → صلى الله عليه وسلم
 *   FDFB ARABIC LIGATURE JALLAJALALOUHOU              → جل جلاله
 *
 * التطبيع بعد التوسيع يحذف التشكيل والتطويل ويوحّد الألف والياء والتاء المربوطة،
 * فالبحث يشتغل في الاتجاهين بالعبارة الكاملة أو بالرمز.
 */
object SearchText {

    val HONORIFICS: Map<Char, String> = mapOf(
        '\uFD40' to "رحمه الله",
        '\uFD41' to "رضي الله عنه",
        '\uFD42' to "رضي الله عنها",
        '\uFD43' to "رضي الله عنهم",
        '\uFD44' to "رضي الله عنهما",
        '\uFD45' to "رضي الله عنهن",
        '\uFD46' to "صلى الله عليه وآله",
        '\uFD47' to "عليه السلام",
        '\uFD48' to "عليهم السلام",
        '\uFD49' to "عليهما السلام",
        '\uFD4A' to "عليه الصلاة والسلام",
        '\uFDFA' to "صلى الله عليه وسلم",
        '\uFDFB' to "جل جلاله"
    )

    private val HARAKAT by lazy { Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u0640]") }
    private val HARAKAT_CHARS: Set<Char> = buildSet {
        for (c in 0x0610..0x061A) add(c.toChar())
        for (c in 0x064B..0x065F) add(c.toChar())
        add('\u0670')
    }
    private val ALEF by lazy { Regex("[أإآٱ]") }
    private val SPACES by lazy { Regex("\\s+") }

    fun expand(s: String): String {
        if (s.isEmpty()) return s
        var needs = false
        for (ch in s) if (HONORIFICS.containsKey(ch)) { needs = true; break }
        if (!needs) return s
        val sb = StringBuilder(s.length + 32)
        for (ch in s) {
            val rep = HONORIFICS[ch]
            if (rep != null) sb.append(rep) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * تطبيع مع خريطة مواضع: بترجّع النص المطبَّع، ولكل حرف فيه موضعه في النص الأصلي.
     * محتاجة عشان نلاقي موضع المطابقة في النص الأصلي بدقة بعد ما التشكيل اتشال
     * والرموز اتوسّعت — من غيرها المقتطف بيقع في مكان غلط.
     */
    fun normWithMap(s: String): Pair<String, IntArray> {
        val out = StringBuilder(s.length + 64)
        var map = IntArray(s.length * 2 + 64)
        var n = 0
        fun push(ch: Char, from: Int) {
            if (n == map.size) map = map.copyOf(map.size * 2)
            out.append(ch); map[n++] = from
        }
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            val rep = HONORIFICS[ch]
            if (rep != null) {
                for (c in rep) push(c, i)
                i++
                continue
            }
            when {
                HARAKAT_CHARS.contains(ch) -> { /* يتشال، وموضعه ما بيدخلش */ i++ }
                ch == '\u0640' -> i++
                ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> { push('ا', i); i++ }
                ch == 'ى' -> { push('ي', i); i++ }
                ch == 'ة' -> { push('ه', i); i++ }
                else -> { push(ch, i); i++ }
            }
        }
        // مسافات متعددة تتضاغط: نعيد بناء الناتج النهائي بنفس الخريطة
        val sb = StringBuilder(out.length)
        val m2 = IntArray(out.length)
        var k = 0
        var lastSpace = false
        for (j in 0 until out.length) {
            val c = out[j]
            val isSp = c == ' ' || c == '\n' || c == '\t' || c == '\r'
            if (isSp && lastSpace) continue
            if (isSp) { sb.append(' '); m2[k++] = map[j]; lastSpace = true }
            else { sb.append(c); m2[k++] = map[j]; lastSpace = false }
        }
        var a = 0; var b = k - 1
        while (a <= b && sb[a] == ' ') a++
        while (b >= a && sb[b] == ' ') b--
        return if (a > b) "" to IntArray(0) else sb.substring(a, b + 1) to m2.copyOfRange(a, b + 1)
    }

    /**
     * موضع أول كلمة من [terms] في النص الأصلي، أو -1.
     * بيمشي على أجزاء 2000 حرف بتداخل 200: التطبيع بالـregex على نص طويل جدًا
     * بيرمي StackOverflowError (حصل فعلًا على سجل ضخم واحد).
     */
    fun indexOfTerm(body: String, terms: List<String>): Int {
        if (terms.isEmpty() || body.isEmpty()) return -1
        if (body.length <= 4000) {
            val (n, m) = normWithMap(body)
            for (t in terms) { val i = n.indexOf(t); if (i >= 0) return if (i < m.size) m[i] else -1 }
            return -1
        }
        var i = 0
        while (i < body.length) {
            val end = minOf(body.length, i + 2000)
            val (n, m) = normWithMap(body.substring(i, end))
            for (t in terms) { val k = n.indexOf(t); if (k >= 0) return i + (if (k < m.size) m[k] else 0) }
            if (end >= body.length) break
            i = end - 200
        }
        return -1
    }

    /**
     * تطبيع بدون أي regex. النسخة القديمة كانت بتستعمل `replace(Regex("\\s+"), " ")`
     * و`HARAKAT.replace` على النص الكامل، والـregex بيرمي StackOverflowError على سجلات
     * ضخمة (الـPattern بيعمل recursion لكل حرف في التكرار). الحلقة على المحارف أسرع
     * وأأمن ومش بتفجّر.
     */
    private val SPLIT by lazy { Regex("[^\\p{L}\\p{N}]+") }

    /** كلمات البحث: تطبيع ثم تقطيع، وأي كلمة أقل من حرفين بتتشال. */
    fun tokenize(s: String): List<String> = norm(s)
        .split(SPLIT)
        .filter { it.length >= 2 }
        .distinct()

    fun norm(s: String): String = normImpl(s, mapYa = true)

    /**
     * تطبيع الاستعلام لمطابقة فهرس `fts.db` المبني في الحزمة، بلا توحيد «ى» بـ«ي».
     *
     * الفهرس مخزّن الصيغتين منفصلتين: قِسنا «الى» = 3250 نتيجة و«الي» = 3479 نتيجة.
     * توحيد «ى→ي» على ناحية الاستعلام لوحده بيخصر الـ3250 المخزّنة بـ«ى»،
     * فبنسيب «ى» زي ما هي لحد ما الفهرس يتبنى من جديد بالقاعدة الموحّدة.
     * الهمزات والتاء المربوطة والتشكيل بتتطبّع لأن القياس على 12 كلمة شائعة ورّى إن
     * التطبيع ده بيزود النتائج أو يسيبها زي ما هي، ما بينقصهاش.
     */
    fun queryNorm(s: String): String = normImpl(s, mapYa = false)

    private fun normImpl(s: String, mapYa: Boolean): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length + 32)
        var lastSpace = false
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            val rep = HONORIFICS[ch]
            if (rep != null) {
                // نص الترضي بيتطبّع زي باقي النص (ة→ه، الهمزات→ا) — من غير كده الرمز
                // والعبارة المكتوبة بيطلعوا شكلين مختلفين والبحث يفشل في الاتجاهين.
                for (rc in rep) {
                    val rc2 = when (rc) {
                        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                        'ى' -> if (mapYa) 'ي' else 'ى'
                        'ة' -> 'ه'
                        else -> rc
                    }
                    sb.append(rc2); lastSpace = rc2 == ' '
                }
                i++
                continue
            }
            if (HARAKAT_CHARS.contains(ch) || ch == '\u0640') { i++; continue }
            val c = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> if (mapYa) 'ي' else 'ى'
                'ة' -> 'ه'
                else -> ch
            }
            val isSp = c == ' ' || c == '\n' || c == '\t' || c == '\r'
            if (isSp) { if (!lastSpace) { sb.append(' '); lastSpace = true } } else { sb.append(c); lastSpace = false }
            i++
        }
        var a = 0; var b = sb.length - 1
        while (a <= b && sb[a] == ' ') a++
        while (b >= a && sb[b] == ' ') b--
        return if (a > b) "" else sb.substring(a, b + 1)
    }

    /** ضغط المسافات بدون regex (نفس سبب [norm]). */
    fun collapseSpaces(s: String): String {
        val sb = StringBuilder(s.length)
        var lastSpace = false
        for (ch in s) {
            val isSp = ch == ' ' || ch == '\n' || ch == '\t' || ch == '\r'
            if (isSp) { if (!lastSpace) { sb.append(' '); lastSpace = true } } else { sb.append(ch); lastSpace = false }
        }
        return sb.toString().trim()
    }

    // ───────── مطابقة البحث الموحّدة (١٩ ديسمبر ٢٠٢٦) ─────────

    /**
     * تطبيع خاص بالمقارنة في الذاكرة. بيفرق عن [norm] في حاجتين، وكل واحدة ليها سبب:
     *
     *  ١. **الألف الخنجرية (U+0670) بتفضل حرفًا** بدل ما تتشال. في رسم المصحف «الْكِتَٰبُ»
     *     الألف مكتوبة خنجرية، فلو شيلناها بقى «الكتب» والبحث عن «الكتاب» ما يلاقيهاش.
     *     [norm] بتشيلها لأنها بتُستخدم في بناء استعلام `fts.db`، وتغييرها بيغيّر نتيجة الفهرس المخزّن.
     *  ٢. **علامات الضبط القرآنية (U+06D6–U+06ED) وعلامات الاتجاه والوصل بتتشال.** [norm] مش بتشيلها،
     *     وهي مش حروف فمش المفروض تمنع المطابقة.
     */
    private fun matchNorm(s: String): String {
        val e = expand(s)
        val sb = StringBuilder(e.length)
        var lastSpace = false
        for (ch in e) {
            val c = ch.code
            if (c == 0x0670) { sb.append(ch); lastSpace = false; continue }
            if ((c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0640) continue
            if (c in 0x06D6..0x06ED || c in 0x200C..0x200F || c == 0xFEFF) continue
            val m = when (ch) { 'أ', 'إ', 'آ', 'ٱ' -> 'ا'; 'ى' -> 'ي'; 'ة' -> 'ه'; else -> ch }
            val sp = m == ' ' || m == '\n' || m == '\t' || m == '\r'
            if (sp) { if (!lastSpace) { sb.append(' '); lastSpace = true } } else { sb.append(m); lastSpace = false }
        }
        var a = 0; var b = sb.length - 1
        while (a <= b && sb[a] == ' ') a++
        while (b >= a && sb[b] == ' ') b--
        return if (a > b) "" else sb.substring(a, b + 1)
    }

    private val WORD by lazy { Regex("[^\\p{L}\\p{N}\\u0670]+") }

    /** كلمات النص بعد التطبيع. */
    fun words(s: String): List<String> = matchNorm(s).split(WORD).filter { it.isNotEmpty() }

    /**
     * سوابق الكلمة العربية اللي بتتشال قبل المقارنة. القاعدة مكتوبة هنا صريحة:
     *
     *  - «ال» التعريف: المدينة ← مدينة.
     *  - حرف واحد من (و ف ب ك ل) قبلها: بالمدينة ← مدينة · للمدينة ← مدينة (لام + ال مدغمة).
     *  - السوابق بتتشال من الطرفين، فالباحث بـ«بالمدينة» يلاقي «المدينة» والعكس.
     *  - الباقي بعد الشيل لازم ٣ حروف على الأقل، عشان «الله» ما تبقاش «له».
     *  - أقصى عمق سابقتين («وبالمدينة» = و + بال + مدينة).
     *
     * النتيجة: «مد» ما تلاقيش «المدينة» (مش سابقة ليها، والمقارنة بين كلمات كاملة)،
     * و«بالمد» ما تلاقيش «بالمدينة»، و«يتوضا» تلاقي «يتوضأ».
     */
    fun forms(w: String): Set<String> {
        val out = LinkedHashSet<String>(6)
        fun strip(s: String, depth: Int) {
            out.add(s)
            if (depth == 0) return
            if (s.length >= 5 && CONJUNCTION.indexOf(s[0]) >= 0) strip(s.substring(1), depth - 1)
            if (s.length >= 5 && s.startsWith("ال") && s.length - 2 >= 3) strip(s.substring(2), depth - 1)
            if (s.length >= 6 && s.startsWith("لل") && s.length - 2 >= 3) strip(s.substring(2), depth - 1)
        }
        strip(w, 2)
        return out
    }

    private const val CONJUNCTION = "وفبكل"

    /** الألف الخنجرية ممكن تكون ألف مكتوبة وممكن تكون زيادة — فالكلمة بتتقارن بالشكلين. */
    private fun wordVariants(w: String): Set<String> =
        if (w.indexOf('\u0670') < 0) setOf(w) else setOf(w.replace("\u0670", ""), w.replace("\u0670", "ا"))

    /** أشكال الكلمة اللي بتتقارن فعلًا: أشكال الألف الخنجرية × سوابق التعريف. */
    private fun matchSet(w: String): Set<String> {
        val out = LinkedHashSet<String>(8)
        for (v in wordVariants(w)) out.addAll(forms(v))
        return out
    }

    /**
     * كلمة واحدة تقابل كلمة بحث.
     * [prefix] = false: تطابق تام (بعد السوابق) — ده سلوك كل الخانات.
     * [prefix] = true: تطابق تام أو **بداية كلمة** — ده سلوك بحث الآيات بس، عشان
     * «الرحم» تلاقي «الرحمن»، مع إن «مد» ما تلاقيش «المدينة».
     */
    private fun wordHit(h: String, w: String, prefix: Boolean): Boolean {
        val hs = matchSet(h)
        val ws = matchSet(w)
        if (hs.any { it in ws }) return true
        if (!prefix) return false
        // بداية كلمة على الكلمة كما هي بعد التطبيع: «الرحم» ← «الرحمن».
        for (hv in wordVariants(h)) for (wv in wordVariants(w)) if (hv.startsWith(wv)) return true
        // ونفسها بعد شيل سابقة التعريف، بشرط إن أقصر شكل لإبرة البحث ٣ حروف على الأقل.
        // الشرط ده هو اللي بيمنع «مد» من إنها تلاقي «المدينة» عن طريق «مدينة».
        val wMin = ws.minByOrNull { it.length } ?: w
        if (wMin.length < 3) return false
        return hs.any { it.startsWith(wMin) }
    }

    private fun matchWords(have: List<String>, want: List<String>, prefix: Boolean): Boolean {
        if (want.isEmpty() || have.isEmpty()) return false
        val probe = matchSet(want[0]).minByOrNull { it.length } ?: want[0]
        if (have.none { h -> wordVariants(h).any { v -> v.contains(probe) || (prefix && v.startsWith(probe)) } }) return false
        if (want.size == 1) {
            for (h in have) if (wordHit(h, want[0], prefix)) return true
            return false
        }
        outer@ for (i in 0..have.size - want.size) {
            for (j in want.indices) if (!wordHit(have[i + j], want[j], prefix)) continue@outer
            return true
        }
        return false
    }

    /**
     * المطابقة الموحّدة لكل خانة بحث في التطبيق: تطبيع الطرفين، وكلمات كاملة.
     *
     * بدل `body.contains(needle)` اللي كانت بترجّع «بالمدينة» للبحث عن «بالمد»
     * وبترجّع صفر للبحث عن «يتوضا» والحديث فيه «يتوضأ».
     */
    fun matches(haystack: String, needle: String): Boolean {
        if (needle.isBlank()) return true
        if (haystack.isEmpty()) return false
        val want = words(needle)
        if (want.isEmpty()) return true
        val have = words(haystack)
        if (have.isEmpty()) return false
        return matchWords(have, want, prefix = false)
    }

    /** [matches] على أي نص من عدة نصوص — للبحث في أكتر من حقل (عنوان + متن + مؤلف). */
    fun matchesAny(needle: String, vararg fields: String?): Boolean {
        for (f in fields) if (f != null && matches(f, needle)) return true
        return false
    }


    /**
     * نفس [matches] لكن **بداية كلمة** كمان، مش تطابق تام — لبحث آيات المصحف بس.
     * اللي بيدوّر في القرآن غالبًا فاكر جزء من الكلمة: «الرحم» ← «الرحمن»، «استغف» ← «استغفر».
     * و«مد» ما تلاقيش «المدينة» لأن المطابقة لازم تبدأ من أول الكلمة.
     */
    fun matchesPrefix(haystack: String, needle: String): Boolean {
        if (needle.isBlank()) return true
        if (haystack.isEmpty()) return false
        val want = words(needle)
        if (want.isEmpty()) return true
        val have = words(haystack)
        if (have.isEmpty()) return false
        return matchWords(have, want, prefix = true)
    }

}
