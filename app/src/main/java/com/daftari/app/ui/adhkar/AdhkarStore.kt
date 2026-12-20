package com.daftari.app.ui.adhkar

import android.content.Context
import com.daftari.app.library.Adhkar2

data class Dhikr(val text: String, val repeat: Int, val note: String)
data class AdhkarSection(val id: Int, val title: String, val items: List<Dhikr>)

/**
 * المصدر الوحيد لأبواب الأذكار: `library2/adhkar.json` (v44) عن طريق [Adhkar2].
 *
 * **١٤ ديسمبر ٢٠٢٦:** كان بيقرا `assets/adhkar.json` — نسخة قديمة (١٣٢ بابًا · ٢٦٧ ذكرًا)
 * جنب `library2/adhkar.json` (١٣٤ بابًا). الشاشتين كانوا بيعرضوا رقمين مختلفين
 * لنفس الأذكار. اتوحّد المصدر، والملف القديم بقى بلا قارئ.
 *
 * **٢٠ ديسمبر ٢٠٢٦ — الرقم من الملف مش من الذاكرة:** `library2/adhkar.json` (v45) فيه
 * **١٣٤ بابًا · ٣٠٢ ذكر** (٢٥٩ `hisn-*` + ٤٣ `dhikr-*`)، وحقل `count` في الملف نفسه = ٣٠٢.
 * الكومنت القديم كان بيقول ٣٠٣ — بقى غلط بعد شيل `hisn-225` (كان مش ذكر ومش مرفوع).
 * الرقم ٢٦١ اللي في كوميت `0ecefc9` مش إجمالي: ده عدد المداخل اللي معرّفها `hisn-*`
 * في لحظة الكوميت، مش عدد الأذكار.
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
                          repeat = com.daftari.app.library.DhikrCounts.of(e.id).cap ?: 1,
                          note = noteOf(e))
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
