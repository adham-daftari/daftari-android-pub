package com.daftari.app.library

/**
 * اختبار عشوائي من بطاقات المتون (KNOW-76).
 *
 * المحرك نقي: بياخد البطاقات وعددًا وبذرة (seed)، فالتست بيثبت إن الاختيار **عشوائي بلا تكرار**
 * وإنه **قابل لإعادة الإنتاج** بنفس البذرة. مفيش نص ديني جديد هنا: كل سؤال وجوابه من
 * البطاقة نفسها.
 */
object CardsQuiz {

    /** عدد الأسئلة الافتراضي في الجلسة. */
    const val DEFAULT_COUNT = 10

    /** بطاقة اختبار: نص السؤال والجواب اللي من البطاقة نفسها. */
    data class QuizCard(val id: String, val prompt: String, val answer: String)

    /** نتيجة سؤال واحد. */
    data class Item(val card: QuizCard, val asked: String, val answer: String)

    /**
     * يختار [count] بطاقة بلا تكرار. البذرة نفسها بتدي نفس الاختيار — عشان التست،
     * وعشان «أعد الاختبار» يقدر يعيد نفس الجلسة لو المستخدم عايز.
     */
    fun pick(cards: List<QuizCard>, count: Int = DEFAULT_COUNT, seed: Long = System.nanoTime()): List<Item> {
        val pool = cards.filter { it.prompt.isNotBlank() && it.answer.isNotBlank() }
        if (pool.isEmpty()) return emptyList()
        val rnd = java.util.Random(seed)
        val idx = pool.indices.toMutableList()
        // خلط فيشر-ييتس: عشوائي فعليًا، وبلا تكرار بالبناء.
        for (i in idx.size - 1 downTo 1) {
            val j = rnd.nextInt(i + 1)
            val t = idx[i]; idx[i] = idx[j]; idx[j] = t
        }
        val n = count.coerceIn(1, pool.size)
        return idx.take(n).map { val c = pool[it]; Item(c, c.prompt, c.answer) }
    }

    /**
     * تطبيع عربي للمقارنة: بلا تشكيل ولا كشيدة، الألف بأشكالها، الياء/الألف المقصورة،
     * التاء المربوطة/الهاء، ومسافات مضغوطة. **التطبيع للمقارنة بس** — النص المعروض ما بيتغيّرش.
     */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                in '\u064B'..'\u065F', '\u0640', '\u0670' -> {}          // تشكيل + كشيدة
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * حكم آلي واحد بس: **مطابقة تامة بعد التطبيع**. أي اختلاف بسيط بيرجع «راجع بنفسك»
     * مش «غلط» — إحنا مش بنصحّح نص شرعي آليًا.
     */
    enum class Verdict { MATCH, REVIEW }

    /** شطرات الجواب: سطر جديد أو نجمة أو شرطة مائلة — أي فاصل بيستخدمه ملف الأسئلة. */
    private fun parts(answer: String): List<String> =
        answer.split('\n', '*', '|').map { it.trim() }.filter { it.isNotBlank() }

    /**
     * المطابقة على **أي شطر**، مش على البيت كامل.
     * طلب البيت كامل بيحوّل الاختبار لاختبار طباعة: المستخدم بيحفظ، مش بينسخ.
     * الشطر الواحد دليل حفظ كافٍ، واللي مش مطابق بيرجع REVIEW («راجع بنفسك») زي الأول.
     */
    fun grade(entered: String, answer: String): Verdict {
        if (entered.isBlank()) return Verdict.REVIEW
        val e = normalize(entered)
        val all = parts(answer)
        val candidates = if (all.isEmpty()) listOf(answer) else all + answer
        return if (candidates.any { normalize(it) == e }) Verdict.MATCH else Verdict.REVIEW
    }
}
