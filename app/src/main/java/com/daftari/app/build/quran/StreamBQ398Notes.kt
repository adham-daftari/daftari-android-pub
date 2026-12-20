package com.daftari.app.build.quran

/**
 * ITM-0398 — دفتر التدبر بلا أندرويد: الوسوم، والتحقق من الموضع، وسطر التصدير.
 *
 * ليه الملف ده موجود: الشاشة كانت بتتحقق من السورة والآية وتفلتر بالوسم وتبني سطر
 * التصدير جوّاها، فمفيش حاجة تقيس إن الموضع الغلط بيترفض ولا إن التصدير بيطلع سطر
 * كامل. القواعد هنا: السورة ١–١١٤ · الآية ≥١ · الملاحظة مش فاضية.
 */
object Qa398Notes {

    data class Note(val sura: Int, val ayah: Int, val note: String, val tag: String, val ts: String)

    /** رسالة الخطأ، أو null لو الموضع والملاحظة سليمين. */
    fun validate(sura: Int, ayah: Int, note: String): String? {
        if (sura !in 1..114) return "السورة من 1 إلى 114."
        if (ayah < 1) return "رقم الآية لازم يكون موجب."
        if (note.isBlank()) return "اكتب ملاحظتك."
        return null
    }

    /** الوسوم المستخدمة، الأكثر استخدامًا الأول (والتعادل بالترتيب الأبجدي). */
    fun tags(notes: List<Note>): List<String> {
        val counts = LinkedHashMap<String, Int>()
        for (n in notes) {
            val t = n.tag.trim()
            if (t.isEmpty()) continue
            counts[t] = (counts[t] ?: 0) + 1
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
    }

    /** ملاحظات وسم واحد، أو كلها لو الوسم فاضي. */
    fun filter(notes: List<Note>, tag: String): List<Note> {
        val t = tag.trim()
        return if (t.isEmpty()) notes else notes.filter { it.tag.trim() == t }
    }

    /** سطر التصدير: «المرجع — الملاحظة [الوسم] التاريخ» (بدون وسم فاضي). */
    fun exportLine(ref: String, note: String, tag: String, ts: String): String {
        val sb = StringBuilder()
        sb.append(ref).append(" — ").append(note.trim())
        if (tag.isNotBlank()) sb.append(" [").append(tag.trim()).append("]")
        if (ts.isNotBlank()) sb.append(" ").append(ts)
        return sb.toString()
    }
}
