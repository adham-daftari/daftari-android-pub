package com.daftari.app.library

/**
 * ٢٠٢٦/١٢/٢٠ — جدول تحويل عنوان الكتالوج → معرّف الفهرس، **مكتوب ومقروء ومتحقَّق**.
 *
 * ليه: الكتالوج بيعرّف الكتب بمعرّفات سلَج (`shamail` · `qisas`)، والفهرس مفهرس برقم
 * الشاملة (`23647` · `932`). القارئ بيدوّر في جدول `records` بمعرّف الفهرس.
 *
 * **قاعدة صارمة:** مطابقة العنوان **كاملة بعد التطبيع**، وممنوع أي مطابقة تقريبية.
 * لو أكتر من كتاب في الفهرس طابق، أو ولا واحد، التحويل **مش بيحصل** — والشاشة تقول
 * إن الكتاب مش مفهرس. السبب: كتاب يتفتح بمتن كتاب تاني تحت عنوان صح أسوأ من شاشة فاضية.
 *
 * جرد ٢٠ ديسمبر: من ٩ كتب في الكتالوج، **٢ بس** ليهم مدخل في الفهرس (`library-index.json`
 * فيه ١٠ كتب). الباقي (nasikh · bayan · cuyun · usd · tafsir · qudsi · tibb) **مش مفهرس**.
 */
object LibraryIndexMap {

    fun norm(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            val c = ch.code
            if ((c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 || c == 0x0640) continue
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                else -> if (!ch.isWhitespace()) sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** عنوان الكتالوج (بعد [norm]) → معرّف الفهرس. كل سطر اتأكد من الفهرس نفسه. */
    val BY_TITLE: Map<String, String> = mapOf(
        norm("الشمائل المحمدية") to "23647",   // الشمائل المحمدية للترمذي - ط إحياء التراث
        norm("قصص الأنبياء") to "932"          // قصص الأنبياء من البداية والنهاية - ت عبد الواحد
    )

    /** معرّف الفهرس للعنوان، أو null لو مفيش سطر مطابق بالكامل. */
    fun idFor(catalogTitle: String): String? = BY_TITLE[norm(catalogTitle)]
}
