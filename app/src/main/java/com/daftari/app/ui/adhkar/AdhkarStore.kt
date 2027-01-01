package com.daftari.app.ui.adhkar

import android.content.Context
import com.daftari.app.library.Adhkar2

data class Dhikr(val text: String, val repeat: Int, val note: String, val documented: Boolean = false)
data class AdhkarSection(val id: Int, val title: String, val items: List<Dhikr>)

/**
 * المصدر الوحيد لأبواب الأذكار: `library2/adhkar.json` (v44) عن طريق [Adhkar2].
 *
 * **١٤ ديسمبر ٢٠٢٦:** كان بيقرا `assets/adhkar.json` — نسخة قديمة (١٣٢ بابًا · ٢٦٧ ذكرًا)
 * جنب `library2/adhkar.json`. الشاشتين كانوا بيعرضوا رقمين مختلفين لنفس الأذكار.
 * اتوحّد المصدر، والملف القديم بقى بلا قارئ.
 *
 * **٢٢ ديسمبر ٢٠٢٦ — الأرقام من الملف، وقاعدة العدّ مكتوبة (مش رقم من الذاكرة):**
 * `library2/adhkar.json` v44: **١٣٤ بابًا · ٣٠٢ ذكر**. القاعدة: مجموع `groups[].entries[]`
 * كلها، بلا استبعاد نوع (dua ٢٩٧ · narration ٣ · ruling ١ · hadith ١) وبلا استبعاد مكرر.
 * بالمعرّف: **٢٥٩ `hisn-*` + ٤٣ `dhikr-*`**.
 * · **٢٦١** اللي في `tools/ADHKAR_SCHEMA.md` (٢٠ ديسمبر) كان بيعدّ **`hisn-*` بس** —
 *   ورقمه دلوقتي ٢٥٩ (اتنين اتدمجوا، `changelog` v13 بند ١٠: «also_in_sections للتلاتة المدمجين»).
 * · **٣٠٣** اللي كان مكتوب هنا غلط بواحد — الصح ٣٠٢.
 * · الفرق بين ٣٠٣ و٢٦١ = **٤٢** = ٤٣ بند `dhikr-*` ما كانوش داخلين في عدّ الـ`hisn`، ناقص ١.
 * **وعيب مفتوح:** الباب رقم ٥٣ «دُعَاءُ طَرْدِ الشَّيطَانِ وَوَسَاوِسِهِ» فيه **صفر أذكار**.
 */
object AdhkarStore {
    @Volatile private var sections: List<AdhkarSection>? = null

    fun get(ctx: Context): List<AdhkarSection> = sections ?: synchronized(this) {
        val groups = Adhkar2.groups(ctx)
        val out = groups.mapIndexed { i, g ->
            AdhkarSection(
                id = i + 1,
                title = g.titleClean.ifBlank { g.name },
                items = g.entries.map { e ->
                    // العدد من جدول المدقق بالـid (بيانات)، مش مستخرج من نص.
                    // ١ = «بلا سقف» للشاشة اللي بتقرا `repeat` — و`Adhkar2Screen`
                    // بتستثني ≤١ من مقام ورد اليوم.
                    Dhikr(text = e.displayText,
                          repeat = com.daftari.app.library.DhikrCounts.of(ctx, e.id).cap ?: 1,
                          note = noteOf(e),
                          // ٢٦ ديسمبر ٢٠٢٦ — «مفيش عدّ» ≠ «العدّ ١»: العلم ده هو اللي
                          // بيحدّد إذا كان الذكر يدخل مقام ورد اليوم.
                          documented = com.daftari.app.library.DhikrCounts.of(ctx, e.id).documented)
                }
            )
        }
        out.also { sections = it }
    }


    /** اللي بيتعرض تحت الذكر: العدّ كما في المصدر، ثم السند/المصدر. مش بنخترع نصًا. */
    /**
     * سطر الملاحظة تحت الذكر. **`displayNote` بيتعرض** — كان بيتقرا من الحزمة وما بيتعرضش،
     * وفي ٣ مداخل (`hisn-238/242/266`) هو اللي بيفرّق بين «حكاية عن فعل النبي ﷺ» و«ذكر يُتلى».
     * الفرق عقائدي مش تنسيقي، فسكوته كان عيبًا.
     */
    private fun noteOf(e: Adhkar2.Entry): String = listOf(
        e.displayNote,
        e.countNote,
        e.source,
        e.number?.let { "رقم $it" } ?: ""
    ).filter { it.isNotBlank() }.joinToString(" · ")

    /** إعادة التحميل — للاختبارات ولما تتغيّر الحزمة. */
    fun reset() { sections = null }
}
