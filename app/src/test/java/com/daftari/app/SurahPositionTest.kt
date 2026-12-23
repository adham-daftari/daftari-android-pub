package com.daftari.app

import com.daftari.app.tasmee.SurahPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * قياس `SurahPosition` على **النص اللي المحرك طلعه فعلًا** من تسجيلات المستخدم.
 *
 * النصوص دي مش مكتوبة من عندنا: دي مخرجات `zipformer_p_arabic_v3.int8.onnx` على
 * التسجيلات الخمسة (٢٣ ديسمبر ٢٠٢٦)، بحروفها المضاعفة و`ڇ` و`ۥ` زي ما طلعت.
 * لو التطبيع أو التغطية اتغيّرت، الاختبار ده هو اللي هيقول.
 *
 * اللي مش مقيس هنا: دقة الصوت نفسه (مفيش نموذج في بيئة الاختبار) — بس اللي **مقيس**
 * إن نفس النص الخام بيوصل لنفس الآيات.
 */
class SurahPositionTest {

    private val kawthar = listOf(
        "إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ",
        "فَصَلِّ لِرَبِّكَ وَانْحَرْ",
        "إِنَّ شَانِئَكَ هُوَ الْأَبْتَرُ"
    )
    private val asr = listOf(
        "وَالْعَصْرِ",
        "إِنَّ الْإِنسَانَ لَفِي خُسْرٍ",
        "إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ"
    )
    private val ikhlas = listOf(
        "قُلْ هُوَ اللَّهُ أَحَدٌ",
        "اللَّهُ الصَّمَدُ",
        "لَمْ يَلِدْ وَلَمْ يُولَدْ",
        "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ"
    )

    private fun ayahsOf(sura: Int): List<String> = when (sura) {
        108 -> kawthar
        103 -> asr
        112 -> ikhlas
        else -> emptyList()
    }

    // النص الخام زي ما طلع من sherpa على تسجيل «الكوثر»
    private val hypKawthar = "ءِننننَااطَينَااكَلكَوثَرفَصَللِۦۦلِرَببِكَوَنحَرءِننننَشَاانِءَكَهُوَلءَبڇتَر"
    // «الإخلاص»
    private val hypIkhlas = "قُلهُوَللَااهُءَحَدڇااهُصصَمَدڇلَميَلِدڇوَلَميُۥۥلَدڇوَلَميَكُللَهُۥۥكُفُوَنءَحَدڇ"
    // «الكوثر + العصر» في تسجيل واحد (٣٤ ثانية)
    private val hypBoth = "ءِننننَااااءَطَينَااكَلكَوثَرفَصَللِۦۦلِرَببِكَوَنحَرءِننننَشَاانِيَكَهُوَلءَبڇتَر" +
        "وَلعَصرءِننننَلِںںںسَاانَلَفِۦۦخُسرءِننننَللَذِۦۦنَءَاامَنُۥۥوَعَمِلُصصَاالِحَااتِوَتَوَااصَوبِلحَققِوَتَوَااصَوبِصصَبڇر"

    @Test
    fun kawtharFromRealTranscript() {
        val hit = SurahPosition.locate(hypKawthar, listOf(listOf(108), listOf(103), listOf(112)), ::ayahsOf)
        assertNotNull("الكوثر: المحاذاة ما لقيتش آية", hit)
        assertEquals(listOf(108), hit!!.unit)
        assertEquals(1, hit.fromAyah)
        assertEquals(3, hit.toAyah)
    }

    @Test
    fun ikhlasFromRealTranscript() {
        val hit = SurahPosition.locate(hypIkhlas, listOf(listOf(108), listOf(103), listOf(112)), ::ayahsOf)
        assertNotNull("الإخلاص: المحاذاة ما لقيتش آية", hit)
        assertEquals(listOf(112), hit!!.unit)
        assertEquals(1, hit.fromAyah)
        assertEquals(4, hit.toAyah)
    }

    @Test
    fun twoSurahsInOneRecording() {
        val hit = SurahPosition.locate(hypBoth, listOf(listOf(108), listOf(103), listOf(108, 103)), ::ayahsOf)
        assertNotNull("الكوثر+العصر: المحاذاة ما لقيتش آية", hit)
        assertEquals(listOf(108, 103), hit!!.unit)
        assertEquals(1, hit.fromAyah)
        assertEquals(6, hit.toAyah)
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — نفس الآيات بخط قاعدة التطبيق: بسملة في أول آية و`ٱ`.
     * الجهاز طلع «من الآية ٢» على الكوثر قبل الإصلاح، والاختبار ده بيثبت العيب
     * وبعدين يثبت إن `stripBasmala` بيرجّعه لـ١.
     */
    @Test
    fun dbStyleBasmalaDoesNotPushTheStartToAyahTwo() {
        val raw = listOf(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ إِنَّآ أَعْطَيْنَٰكَ ٱلْكَوْثَرَ",
            "فَصَلِّ لِرَبِّكَ وَٱنْحَرْ",
            "إِنَّ شَانِئَكَ هُوَ ٱلْأَبْتَرُ"
        )
        val before = SurahPosition.locate(hypKawthar, listOf(listOf(108))) { if (it == 108) raw else emptyList() }
        assertNotNull("قبل الإصلاح: المفروض المحاذاة تلاقي سورة", before)
        assertEquals("العيب اللي اتشاف على الجهاز", 2, before!!.fromAyah)
        val after = SurahPosition.locate(hypKawthar, listOf(listOf(108))) { s ->
            if (s == 108) raw.map { SurahPosition.stripBasmala(s, it) } else emptyList()
        }
        assertNotNull(after)
        assertEquals(1, after!!.fromAyah)
        assertEquals(3, after.toAyah)
    }

    /** ٢٣ ديسمبر ٢٠٢٦ — الفاتحة: البسملة آية من السبع، فالمدى لازم يفضل ١..٧. */
    @Test
    fun fatihaKeepsItsSevenAyahs() {
        val fatiha = listOf(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ",
            "ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            "مَٰلِكِ يَوْمِ ٱلدِّينِ",
            "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
            "ٱهْدِنَا ٱلصِّرَٰطَ ٱلْمُسْتَقِيمَ",
            "صِرَٰطَ ٱلَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ ٱلْمَغْضُوبِ عَلَيْهِمْ وَلَا ٱلضَّآلِّينَ"
        )
        val hyp = fatiha.joinToString(" ")
        val hit = SurahPosition.locate(hyp, listOf(listOf(1))) { s ->
            if (s == 1) fatiha.map { SurahPosition.stripBasmala(s, it) } else emptyList()
        }
        assertNotNull(hit)
        assertEquals(1, hit!!.fromAyah)
        assertEquals(7, hit.toAyah)
        assertEquals("آية الفاتحة الأولى ما تتلمسش", fatiha[0], SurahPosition.stripBasmala(1, fatiha[0]))
    }

    /** ٢٣ ديسمبر ٢٠٢٦ — التوبة مالهاش بسملة: ممنوع أي قصّ من أول آية. */
    @Test
    fun tawbaHasNoBasmalaAndIsNotTrimmed() {
        val tawba = listOf(
            "بَرَآءَةٌ مِّنَ ٱللَّهِ وَرَسُولِهِۦٓ إِلَى ٱلَّذِينَ عَٰهَدتُّم مِّنَ ٱلْمُشْرِكِينَ",
            "فَسِيحُوا۟ فِى ٱلْأَرْضِ أَرْبَعَةَ أَشْهُرٍ وَٱعْلَمُوٓا۟ أَنَّكُمْ غَيْرُ مُعْجِزِى ٱللَّهِ",
            "وَأَذَٰنٌ مِّنَ ٱللَّهِ وَرَسُولِهِۦٓ إِلَى ٱلنَّاسِ يَوْمَ ٱلْحَجِّ ٱلْأَكْبَرِ"
        )
        assertEquals("التوبة ما تتقصّش", tawba[0], SurahPosition.stripBasmala(9, tawba[0]))
        val hit = SurahPosition.locate(tawba.joinToString(" "), listOf(listOf(9))) { s ->
            if (s == 9) tawba.map { SurahPosition.stripBasmala(s, it) } else emptyList()
        }
        assertNotNull(hit)
        assertEquals(1, hit!!.fromAyah)
        assertEquals(3, hit.toAyah)
    }

    @Test
    fun normalizationCollapsesEngineArtefacts() {
        val n = SurahPosition.normalize("ءِننننَااطَينَااكَلكَوثَر")
        // (١) مفيش حرف مكرر متتالي — `نننن` و`صص` بتاكل نسبة التشابه
        for (i in 1 until n.length) assertTrue("حرف مكرر عند $i في $n", n[i] != n[i - 1])
        // (٢) مفيش تشكيل ولا زخرفة ولا `ڇ` ولا أي حرف برّه [ء-ي]
        for (c in n) {
            assertTrue("حرف غريب $c في $n", c in '\u0621'..'\u064A')
        }
        assertTrue("`ڇ` لسه في $n", !n.contains('ڇ'))
        // (٣) نفس الكلمة قبل وبعد التطبيع بتفضل قابلة للمطابقة
        assertEquals(SurahPosition.normalize("الكوثر"), SurahPosition.normalize("الكَوثَر"))
    }

    @Test
    fun emptyTranscriptGivesNothing() {
        assertTrue(SurahPosition.locate("", listOf(listOf(108)), ::ayahsOf) == null)
        assertTrue(SurahPosition.locate("   ", listOf(listOf(108)), ::ayahsOf) == null)
    }
}
