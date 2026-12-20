package com.daftari.app.build.quran

/**
 * ITM-0449 — نموذج التظليل بلا أندرويد: الألوان، والوسوم، وبطاقة المراجعة.
 *
 * ليه الملف ده موجود: الشاشة كانت بتفلتر بالألوان وتبني بطاقة المراجعة جوّاها،
 * فمفيش حاجة تقيس إن اللون المجهول بيرجع للافتراضي، ولا إن البطاقة ليها ظهر دايمًا.
 */
object Qa449Highlights {

    /** (المعرّف، الاسم، المعنى) — أربعة ألوان، والمعنى جزء من العقد مش زينة. */
    val colors: List<List<String>> = listOf(
        listOf("gold", "ذهبي", "آية أتوقف عندها"),
        listOf("green", "أخضر", "معنى فهمته"),
        listOf("blue", "أزرق", "سؤال لسه"),
        listOf("rose", "وردي", "دعاء أو ذكر")
    )

    fun known(id: String): Boolean = colors.any { it[0] == id }

    /** اللون المجهول بيرجع ذهبي — التظليل ما يضيعش. */
    fun colorId(id: String): String = if (known(id)) id else "gold"

    fun meaning(id: String): String = colors.firstOrNull { it[0] == colorId(id) }?.get(2) ?: ""

    /** وسوم من نص بفواصل: مقصوصة، بلا فراغات، بلا تكرار، بلا فاضي. */
    fun tags(raw: String): List<String> {
        val out = LinkedHashSet<String>()
        for (t in raw.split(',')) {
            val s = t.trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out.toList()
    }

    /** ظهر بطاقة المراجعة: الملاحظة، وإلا «السورة · آية ن». */
    fun cardBack(note: String, sura: String, aya: Int): String =
        if (note.isNotBlank()) note.trim() else sura.trim() + " · آية " + aya

    fun countByColor(ids: List<String>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (c in colors) out[c[0]] = 0
        for (id in ids) {
            val k = colorId(id)
            out[k] = (out[k] ?: 0) + 1
        }
        return out
    }
}
