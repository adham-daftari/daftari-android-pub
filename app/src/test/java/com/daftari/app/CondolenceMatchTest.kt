package com.daftari.app

import com.daftari.app.build.blk6.CondolenceContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ١ يناير ٢٠٢٧ — **مطابقة أبواب التعزية بالفهرس.**
 *
 * السبب: `chapter` في `1956_adhkar.001.jsonl` حقل مركّب («مقدمة المؤلف [فصل] : …»)، وعناوين
 * الفهرس عناوين أبواب داخلية. المطابقة بالتساوي كانت بتلاقي ٧ من ٢٠ — يعني ١٣ باب عنوانهم
 * ظاهر ومتنهم مش موجود، وده اللي ظهر في لقطة `CondolenceScreen`.
 *
 * الاختبار ده بيقفل الأربع شروط اللي بتمنع «الاحتواء» إنه يجيب متن غلط.
 */
class CondolenceMatchTest {

    private fun m(vararg pairs: Pair<String, List<String>>): Map<String, List<String>> {
        val out = LinkedHashMap<String, List<String>>()
        for ((k, v) in pairs) out[CondolenceContent.key(k)] = v
        return out
    }

    @Test
    fun exactMatchWins() {
        val bodies = m(
            "باب استحباب سؤال أهل المريض وأقاربه عنه وجواب المسؤول" to listOf("متن الباب"),
            "كتاب عيادة المريض باب استحباب سؤال أهل المريض وأقاربه عنه وجواب المسؤول" to listOf("متن تانى")
        )
        assertEquals(
            listOf("متن الباب"),
            CondolenceContent.find(bodies, "باب استحباب سؤال أهل المريض وأقاربه عنه وجواب المسؤول")
        )
    }

    @Test
    fun containmentFindsCompositeChapter() {
        // الحقل في الـjsonl مركّب: الكتاب + القسم في نفس السطر.
        val bodies = m(
            "كتاب جامع الدعوات باب استحباب سؤال أهل المريض وأقاربه عنه وجواب المسؤول" to listOf("المتن")
        )
        assertEquals(
            listOf("المتن"),
            CondolenceContent.find(bodies, "باب استحباب سؤال أهل المريض وأقاربه عنه وجواب المسؤول")
        )
    }

    @Test
    fun longestKeyWins() {
        // «باب الصلاة على الجنازة» أطول من «باب الصلاة» — لازم ياخد الأطول.
        val bodies = m(
            "باب الصلاة" to listOf("متن قصير"),
            "باب الصلاة على الجنازة" to listOf("متن طويل")
        )
        assertEquals(listOf("متن قصير"), CondolenceContent.find(bodies, "باب الصلاة"))
        assertEquals(listOf("متن طويل"), CondolenceContent.find(bodies, "باب الصلاة على الجنازة"))
    }

    @Test
    fun shortTitleNeverMatchesByContainment() {
        // أقل من ٤ كلمات: تام بس. «باب الصلاة» ما تاخدش متن «باب الصلاة على الجنازة» بالاحتواء.
        val bodies = m("كتاب الصلاة باب الصلاة على الجنازة" to listOf("متن"))
        assertTrue(CondolenceContent.find(bodies, "باب الصلاة").isEmpty())
    }

    @Test
    fun tieMeansNoMatch() {
        // مرشحين بنفس الطول ⇒ صفر مطابقة، مش اختيار واحد منهم.
        val bodies = m(
            "كتاب أ باب النهي عن المنكر في المسجد" to listOf("متن أ"),
            "كتاب ب باب النهي عن المنكر في المسجد" to listOf("متن ب")
        )
        assertTrue(CondolenceContent.find(bodies, "باب النهي عن المنكر في المسجد").isEmpty())
    }

    @Test
    fun noCandidateMeansEmpty() {
        val bodies = m("كتاب الصيام" to listOf("متن"))
        assertTrue(CondolenceContent.find(bodies, "باب المواريث ناسخها ومنسوخها").isEmpty())
    }
}
