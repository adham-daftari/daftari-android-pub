package com.daftari.app.tasmee

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **وضع «الإخفاء» في التسميع: الكلمة اللي اتقالت تسقط من النص.**
 *
 * المطلوب كان من صاحب المشروع (٢٠ ديسمبر، ٨:٠١ م): «وضع الإخفاء زي ترتيل» و«الكلمة تسقط
 * من القارئ». اللي كان في التطبيق حاجة تانية خالص: `TasmeeScreen.hideText` بيحوّل **كل**
 * كلمة لـ«•» — إخفاء النص كله، مش إسقاط اللي اتقال. الشاشة دي (`TasmeeVoiceScreen`) هي
 * اللي عندها محاذاة، فهي المكان الصح للإسقاط.
 *
 * **ده مش محرك جديد.** ده طبقة عرض فوق المحاذاة اللي موجودة (`SurahPosition`/`ReciteAlign`):
 * المدخل كلمات الآية زي ما هي في القاعدة (بالتشكيل) + نص اللي المحرك سمعه، والمخرج لكل كلمة
 * «اتقالت؟» وعلامة الموضع.
 *
 * **القواعد المسجّلة اللي الكود ده مبني عليها:**
 *  ١. **لو مش متأكد، ما تسقطش.** الكلمة اللي قطعة اللي اتسمع بتاعتها مش مطابقة تفضل ظاهرة.
 *     الإخفاء الغلط بيخلّي المستخدم يفتكر إنه غلط وهو صح — وده أسوأ من كلمة زيادة على الشاشة.
 *  ٢. **الكلمة تسقط بكاملها بعلاماتها.** الكلمات بتتقطّع من النص بمسافات بس، فالكلمة وحدة
 *     واحدة بحركاتها؛ مفيش قصّ جوّه الكلمة ومفيش «الحركات تسقط والجذر يفضل».
 *  ٣. **مفيش حكم على التلاوة.** الوحدة دي مابتقولش «غلط» ولا «صح» — بتقول «اتقالت» أو
 *     «لسه». ممنوع في ٢٧: تلوين غلط حرفي · حكم تجويد · حكم على الحركة.
 *
 * **ليه محاذاة حرف بحرف مش كلمة بكلمة:** محرك الصوت (zipformer CTC) بيرجّع نص **ملزوق**
 * من غير مسافات (`بِسمِللَااهِررَحمَاان`) وحروف مضاعفة، فمحاذاة الكلمات بتطلع صفر — نفس
 * السبب اللي مكتوب في `SurahPosition`.
 *
 * **وليه «مطابقة كتل» مش LCS:** الاتنين بيحاذيوا الحروف، بس LCS بتوزّع الحروف المتكررة
 * (ا · ل · م · ن) على الكلمات على مزاجها لما الكلمة قصيرة، فكلمة زي «فِى» أو «مِن» تطلع
 * «ما اتقالتش» وهي اتقالت. المطابقة بالكتل (نفس فكرة `difflib` في
 * `tools/verify/tasmee_score.py`) بتدوّر على أطول كتلة متطابقة الأول وبعدين تقسم حواليها،
 * فحدود الكلمات بتفضل في مكانها. **مقيس على سورة الجمعة (المنشاوي، نفس المحرك):
 * LCS = ٨٠٫٤٪ استرجاع، الكتل = ٨٩٫٤٪** — نفس القاعدة ونفس العتبة، الفرق في توزيع الحروف بس.
 *
 * الدالة نقية (بلا أندرويد وبلا شبكة)، فبتتختبر على نصوص حقيقية: `TasmeeDropTest`.
 */
object TasmeeDrop {

    /** كلمة في العرض: نصها زي ما هي في القاعدة (بالتشكيل)، وتغطيتها، وهل اتقالت. */
    data class Word(val text: String, val coverage: Double, val said: Boolean)

    data class Plan(val words: List<Word>) {
        val total: Int get() = words.size
        val dropped: Int get() = words.count { it.said }
        val visible: Int get() = total - dropped

        /** أول كلمة لسه ما اتقالتش — مكان المستخدم في النص. `-1` لو الكل اتسقط. */
        val cursor: Int get() = words.indexOfFirst { !it.said }

        /** ترتيب الإسقاط التدريجي: من أول النص لآخره. */
        fun dropOrder(): List<Int> = words.indices.filter { words[it].said }
    }

    /**
     * تطبيع للمقارنة — **نفس القاعدة على الطرفين**: المصحف واللي اتسمع.
     *
     * ٢٤ ديسمبر ٢٠٢٦ — التطبيع ده هو اللي بيحوّل الفرق بين رسم المصحف وكتابة المحرك من
     * «غلط» لـ«مش فرق»: الهمزة بكل صورها ألف، والألف الخنجرية (U+0670) حرف علة مش تشكيل
     * («أَعْطَيْنَٰكَ» = اعطيناك)، والحرف المكرر بيتلمّ (المحرك بيرجّع `نننن` و`صص`)،
     * وألف/ياء آخر الكلمة بتتشال لأنها مش بتتلفظ («ءَامَنُوا» ← امنو · «إِنَّا» ← ان).
     */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (raw in s) {
            val ch = if (raw == '\u0670') 'ا' else raw
            if (ch in '\u0610'..'\u061A') continue          // علامات إضافية
            if (ch in '\u064B'..'\u065F') continue          // تشكيل
            if (ch in '\u06D6'..'\u06ED') continue          // علامات وقف
            if (ch == '\u0640') continue                    // تطويل
            val c = when (ch) {
                'أ', 'إ', 'آ', 'ٱ', 'ء', 'ؤ', 'ئ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                else -> ch
            }
            if (c in '\u0621'..'\u064A') sb.append(c)
        }
        // ضغط الحرف المكرر — المحرك توكناته حرفية
        val out = StringBuilder(sb.length)
        for (c in sb) if (out.isEmpty() || out[out.length - 1] != c) out.append(c)
        var t = out.toString()
        while (t.isNotEmpty() && (t[t.length - 1] == 'ا' || t[t.length - 1] == 'ي')) {
            t = t.substring(0, t.length - 1)
        }
        return t
    }

    /**
     * الخطة: كلمة بكلمة، هل اتقالت ولا لأ.
     *
     * **الطريقة (وهي اللي اتقاست في `tools/verify/tasmee_score.py`):**
     *  ١. مطابقة كتل حرف بحرف بين حروف الآية وحروف اللي اتسمع، وكل حرف مسمع بيتنسب لأقرب
     *     كلمة ليه — فاللي اتسمع بيتقسم على كلمات الآية بحدودها هي، مش بمسافات المحرك
     *     (اللي مش موجودة أصلًا).
     *  ٢. كل كلمة بتتقارن بقطعة اللي اتسمع بتاعتها **بمسافة تعديل مرجّحة**: حذف أو إضافة
     *     حرف مد (ا · و · ي) بتكلفة صفر، والبادئة (ال · و · ب · ل · ك) بتتشال من الطرفين.
     *     السبب مقاس: المحرك بيسقط حروف المد وبادئة التعريف بانتظام («ٱلصَّمَدُ» ← صمد ·
     *     «فِى» ← ف)، ودي عادة كتابة مش خطأ تلاوة.
     *  ٣. الكلمة «اتقالت» لو مسافة التعديل = ٠ **و** قطعة اللي اتسمع مش فاضية. غير كده
     *     تفضل ظاهرة — قاعدة «لو مش متأكد ما تسقطش».
     *
     * @param expectedWords كلمات الآية **زي ما هي في القاعدة** (بالتشكيل) — اللي بتتعرض.
     * @param heardText نص المحرك الخام (ملزوق أو مفصول، مابيفرقش).
     */
    fun plan(expectedWords: List<String>, heardText: String): Plan {
        if (expectedWords.isEmpty()) return Plan(emptyList())

        val owner = ArrayList<Int>()
        val ref = StringBuilder()
        for ((wi, w) in expectedWords.withIndex()) {
            for (c in normalize(w)) {
                ref.append(c)
                owner.add(wi)
            }
        }
        val seg = Array(expectedWords.size) { StringBuilder() }
        val heard = normalize(heardText)

        if (owner.isNotEmpty() && heard.isNotEmpty()) {
            val blocks = matchingBlocks(ref.toString(), heard)
            var atRef = 0
            var atHeard = 0
            for (b in blocks) {
                val i = b[0]
                val j = b[1]
                val k = b[2]
                // حروف مسمعة بين كتلتين مالهاش مقابل في الآية: بتتحسب على الكلمة اللي عندها
                // في الآية (مش «زيادة») — الحدود بتيجي من الآية، مش من مسافات المحرك.
                if (j > atHeard) seg[nearestOwner(owner, i)].append(heard, atHeard, j)
                for (t in 0 until k) seg[owner[i + t]].append(heard[j + t])
                atRef = i + k
                atHeard = j + k
            }
            if (atHeard < heard.length) {
                seg[nearestOwner(owner, atRef)].append(heard, atHeard, heard.length)
            }
        }

        val words = ArrayList<Word>(expectedWords.size)
        for ((i, w) in expectedWords.withIndex()) {
            val got = seg[i].toString()
            if (got.isEmpty()) {
                words.add(Word(w, 0.0, false))
                continue
            }
            val want = core(w)
            val d = distance(want, core(got))
            val cov = 1.0 - d.toDouble() / maxOf(1, want.length)
            words.add(Word(w, cov.coerceIn(0.0, 1.0), d == 0))
        }
        return Plan(words)
    }

    private fun nearestOwner(owner: List<Int>, refIndex: Int): Int =
        if (owner.isEmpty()) 0 else if (refIndex < owner.size) owner[refIndex] else owner[owner.size - 1]

    /**
     * كتل التطابق: أطول كتلة متطابقة في المدى، وبعدين المدى اللي قبلها واللي بعدها —
     * بنفس فكرة `difflib.SequenceMatcher.get_matching_blocks` (بلا مفهوم الـjunk، إحنا
     * بنقارن حروف عربية مطبَّعة مفيش فيها «حشو»).
     *
     * كل كتلة: `[موضع البداية في الآية، موضع البداية في اللي اتسمع، الطول]`، مرتّبة.
     */
    private fun matchingBlocks(ref: String, heard: String): List<IntArray> {
        val where = HashMap<Char, MutableList<Int>>()
        for (j in heard.indices) {
            var list = where[heard[j]]
            if (list == null) {
                list = ArrayList()
                where[heard[j]] = list
            }
            list.add(j)
        }
        val out = ArrayList<IntArray>()
        val stack = ArrayDeque<IntArray>()
        stack.addLast(intArrayOf(0, ref.length, 0, heard.length))
        while (stack.isNotEmpty()) {
            val r = stack.removeLast()
            val alo = r[0]
            val ahi = r[1]
            val blo = r[2]
            val bhi = r[3]
            if (alo >= ahi || blo >= bhi) continue

            var bestI = alo
            var bestJ = blo
            var bestK = 0
            var prevLen = HashMap<Int, Int>()
            for (i in alo until ahi) {
                val curLen = HashMap<Int, Int>()
                val hits = where[ref[i]]
                if (hits != null) {
                    for (j in hits) {
                        if (j < blo) continue
                        if (j >= bhi) break
                        val k = (prevLen[j - 1] ?: 0) + 1
                        if (k > bestK) {
                            bestI = i - k + 1
                            bestJ = j - k + 1
                            bestK = k
                        }
                        curLen[j] = k
                    }
                }
                prevLen = curLen
            }
            if (bestK == 0) continue
            while (bestI > alo && bestJ > blo && ref[bestI - 1] == heard[bestJ - 1]) {
                bestI--
                bestJ--
                bestK++
            }
            while (bestI + bestK < ahi && bestJ + bestK < bhi && ref[bestI + bestK] == heard[bestJ + bestK]) {
                bestK++
            }
            out.add(intArrayOf(bestI, bestJ, bestK))
            if (alo < bestI && blo < bestJ) stack.addLast(intArrayOf(alo, bestI, blo, bestJ))
            if (bestI + bestK < ahi && bestJ + bestK < bhi) {
                stack.addLast(intArrayOf(bestI + bestK, ahi, bestJ + bestK, bhi))
            }
        }
        out.sortWith(compareBy({ it[0] }, { it[1] }))
        return out
    }

    /**
     * البادئات اللي المحرك بيسقطها، مجموعتين:
     *  - **أداة التعريف وأخواتها** (وال · فال · بال · كال · لال · ولل · فلل · لل · ال): بتتشال
     *    لحد ما تفضل حرف واحد. السبب مقاس: المحرك بيكتب «ٱللَّهُ» على شكل «لاه» بعد ما
     *    الحرف المكرر بيتلمّ، فمقارنة الكلمة بالحرف بتطلّعها «ما اتقالتش» وهي اتقالت.
     *  - **حروف العطف والجر** (و · ف · ب · ك · ل): بتتشال بس لو فضل حرفين، عشان ما ناكلش
     *    حرف من كلمة قصيرة زي «لاه» نفسها.
     */
    private val PREFIXES_ARTICLE = arrayOf("وال", "فال", "بال", "كال", "لال", "ولل", "فلل", "لل", "ال")
    private val PREFIXES_LETTER = arrayOf("و", "ف", "ب", "ك", "ل")

    /** الكلمة بعد التطبيع وبعد شيل البادئة — نفس القاعدة على الطرفين. */
    fun core(w: String): String {
        var s = normalize(w)
        var changed = true
        while (changed) {
            changed = false
            for (p in PREFIXES_ARTICLE) {
                if (s.length - p.length >= 1 && s.startsWith(p)) {
                    s = s.substring(p.length)
                    changed = true
                    break
                }
            }
            if (changed) continue
            for (p in PREFIXES_LETTER) {
                if (s.length - p.length >= 2 && s.startsWith(p)) {
                    s = s.substring(p.length)
                    changed = true
                    break
                }
            }
        }
        return s
    }

    private fun isLong(c: Char) = c == 'ا' || c == 'و' || c == 'ي'

    /**
     * مسافة تعديل **مرجّحة**: حذف/إدخال حرف مد بتكلفة صفر.
     * المدّ بيتحكم بالزمن مش بالحرف، فغياب حرف المد من كتابة المحرك مش دليل إن الكلمة
     * ما اتقالتش — والمستخدم مايتعلّمش غلط على حاجة مش غلط.
     */
    private fun distance(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        var prev = IntArray(m + 1)
        for (j in 1..m) prev[j] = prev[j - 1] + if (isLong(b[j - 1])) 0 else 1
        for (i in 1..n) {
            val cur = IntArray(m + 1)
            cur[0] = prev[0] + if (isLong(a[i - 1])) 0 else 1
            for (j in 1..m) {
                val ca = a[i - 1]
                val cb = b[j - 1]
                val del = prev[j] + if (isLong(ca)) 0 else 1
                val ins = cur[j - 1] + if (isLong(cb)) 0 else 1
                val sub = prev[j - 1] + if (ca == cb) 0 else 1
                cur[j] = minOf(del, ins, sub)
            }
            prev = cur
        }
        return prev[m]
    }
}
