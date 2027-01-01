package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — قارئ المحتوى المدقَّق (الثمانية بتوع المحتوى: ٠٠٣٥ · ٠٠٣٦ · ٠٠٤٢ ·
 * ٠٠٤٩ · ٠٠٧٤ · ٠٢٧٢ · ٠٣٠٩ · QURAN-31).
 *
 * القاعدة اللي الشاشات بتوعد بيها: **مفيش سطر من غير مصدر**. القاعدة دي كانت في
 * `Q2.content` كسطر واحد، بس القراءة نفسها فيها تلات عيوب مقيسة:
 *
 * ١) **BOM**: ملف محفوظ بـUTF-8 BOM بيخلي أول حقل يبدأ بـ`\uFEFF`، فسطر العنوان
 *    (`item_id,…`) ما بيتعرفش كعنوان وبيتعرض **كمحتوى** — أول سطر في الملف يظهر
 *    للمستخدم كأنه نص شرعي.
 * ٢) **الفاصلة والجذر الجديد جوّه علامات التنصيص**: النص المقتطف من كتاب فيه فاصلة
 *    أو سطر جديد كان بيتقصّ عند السطر، يعني **نص ناقص بيتعرض كأنه كامل**.
 * ٣) **`item_id` ما كانش بيتفلتر**: أي ملف بيجمع أكتر من بند بيعرض سطور بند تاني
 *    تحت الشاشة الغلط.
 *
 * الوحدة دي بتقرأ CSV صح، وبتشيل أي سطر بلا مصدر مع **عدّ** اللي اتشال عشان الشاشة
 * تقول الحقيقة بدل ما تسكت.
 */
object Qa008Content {

    data class Row(
        val itemId: String,
        val key: String,
        val text: String,
        val source: String,
        val grade: String,
        val note: String,
        /** ١ يناير ٢٠٢٧ — `unchecked` · `checked` · `editorial` (عمود `verification` في الملف). */
        val verification: String = "",
        /** الشرح بمصدره (عمود `sharh`). فاضي = مفيش شرح، والشاشة ما بتوعدش بيه. */
        val sharh: String = ""
    )

    data class Result(val rows: List<Row>, val droppedNoSource: Int, val droppedOther: Int)

    /** حقول CSV مع علامات التنصيص، والفاصلة والجذر الجديد جوّه التنصيص جزء من الحقل. */
    fun fields(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQ = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQ) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') { sb.append('"'); i += 2; continue }
                    inQ = false; i++; continue
                }
                sb.append(ch); i++; continue
            }
            when (ch) {
                '"' -> { inQ = true; i++ }
                ',' -> { out.add(sb.toString()); sb.setLength(0); i++ }
                else -> { sb.append(ch); i++ }
            }
        }
        out.add(sb.toString())
        return out
    }

    /** سجلات كاملة: السطر الجديد جوّه التنصيص ما بيقطعش السجل. */
    fun records(raw: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQ = false
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '"') {
                if (inQ && i + 1 < raw.length && raw[i + 1] == '"') { sb.append("\"\""); i += 2; continue }
                inQ = !inQ; sb.append(ch); i++; continue
            }
            if ((ch == '\n' || ch == '\r') && !inQ) {
                if (sb.isNotBlank()) out.add(sb.toString())
                sb.setLength(0)
                if (ch == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') i++
                i++
                continue
            }
            sb.append(ch); i++
        }
        if (sb.isNotBlank()) out.add(sb.toString())
        return out
    }

    /**
     * [itemId] لو مش فاضي: بيتقبل بس السطور اللي `item_id` بتاعها هو (أو فاضي — عشان
     * الملفات القديمة اللي فيها عمود واحد للبند).
     */
    fun parse(raw: String, itemId: String = ""): Result {
        val clean = raw.removePrefix("\uFEFF")
        val rows = ArrayList<Row>()
        var noSource = 0
        var other = 0
        for (rec in records(clean)) {
            val t = rec.trim()
            if (t.isEmpty() || t.startsWith("#")) continue
            val f = fields(t)
            if (f.size < 4) { other++; continue }
            val id = f[0].trim()
            if (id.equals("item_id", true)) continue
            if (f[3].isBlank()) { noSource++; continue }
            if (itemId.isNotBlank() && id.isNotBlank() && !id.equals(itemId, true)) { other++; continue }
            rows.add(Row(id, f[1], f[2], f[3], if (f.size > 4) f[4] else "", if (f.size > 5) f[5] else "", if (f.size > 8) f[8] else "", if (f.size > 6) f[6] else ""))
        }
        return Result(rows, noSource, other)
    }
}
