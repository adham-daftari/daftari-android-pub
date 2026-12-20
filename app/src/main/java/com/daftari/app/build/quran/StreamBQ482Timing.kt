package com.daftari.app.build.quran

/**
 * ITM-0482 — حساب توقيت الآيات بلا أندرويد، عشان يتّختبر على الـJVM مباشرة.
 *
 * ليه الملف ده موجود: المحرر كان بيصدّر ملف توقيت بس. نص الشغل التاني — **قراءة**
 * ملف توقيت، وإزالة التكرار، وحساب مدة كل آية — ما كانش موجود. الملف ده بيحسب
 * المدد من العلامات، وبيقرا الملف اللي التطبيق نفسه بيكتبه.
 */
object Qa482Timing {

    const val FORMAT = "daftari-timing/1"

    data class Mark(val aya: Int, val ms: Int)

    data class Span(val aya: Int, val fromMs: Int, val toMs: Int) {
        val durationMs: Int get() = toMs - fromMs
    }

    /**
     * ترتيب بالوقت، وعلامة واحدة لكل آية (اللي بعدها في القايمة هي اللي تفوز —
     * يعني آخر ضغطة على نفس الآية)، وبلا قيم سالبة أو رقم آية أقل من ١.
     */
    fun normalize(marks: List<Mark>): List<Mark> {
        val byAya = LinkedHashMap<Int, Mark>()
        for (m in marks) {
            if (m.aya < 1 || m.ms < 0) continue
            byAya[m.aya] = m
        }
        return byAya.values.sortedWith(compareBy({ it.ms }, { it.aya }))
    }

    /**
     * مدة كل آية = وقت العلامة اللي بعدها − وقت علامتها.
     * آخر آية بتاخد من علامتها لآخر الملف ([totalMs]). العلامات المتساوية في الوقت
     * بتسقط (مدة صفر) لأنها مش مدة، والملف اللي طوله مش معروف بيدي آخر آية صفر.
     */
    fun spans(marks: List<Mark>, totalMs: Int): List<Span> {
        val n = normalize(marks)
        val out = ArrayList<Span>(n.size)
        for (i in n.indices) {
            val m = n[i]
            val end = if (i + 1 < n.size) n[i + 1].ms else totalMs
            if (end <= m.ms) continue
            out.add(Span(m.aya, m.ms, end))
        }
        return out
    }

    /** نص الملف بصيغة `daftari-timing/1` — نفس اللي التطبيق بيصدّره. */
    fun export(file: String, marks: List<Mark>): String {
        val n = normalize(marks)
        val safe = file.replace("\\", "\\\\").replace("\"", "\\\"")
        val sb = StringBuilder()
        sb.append("{\n  \"format\": \"").append(FORMAT).append("\",\n")
        sb.append("  \"file\": \"").append(safe).append("\",\n")
        sb.append("  \"ayahs\": [")
        for (i in n.indices) {
            val m = n[i]
            if (i > 0) sb.append(",")
            sb.append("\n    {\"aya\": ").append(m.aya).append(", \"ms\": ").append(m.ms).append("}")
        }
        sb.append("\n  ],\n  \"count\": ").append(n.size).append("\n}")
        return sb.toString()
    }

    private val FORMAT_RX = Regex("\"format\"\\s*:\\s*\"([^\"]*)\"")
    private val AYA_RX = Regex("\"aya\"\\s*:\\s*(\\d+)")
    private val MS_RX = Regex("\"ms\"\\s*:\\s*(\\d+)")

    /**
     * قراءة ملف توقيت. `null` = الملف مش بصيغتنا (صيغة تانية أو ناقص).
     * ملف سليم بلا آيات بيرجع قايمة فاضية — ده مش خطأ، ده ملف فاضي.
     */
    fun parse(text: String): List<Mark>? {
        val f = FORMAT_RX.find(text)?.groupValues?.get(1) ?: return null
        if (f != FORMAT) return null
        val ayas = AYA_RX.findAll(text).map { it.groupValues[1].toIntOrNull() ?: -1 }.toList()
        val mss = MS_RX.findAll(text).map { it.groupValues[1].toIntOrNull() ?: -1 }.toList()
        if (ayas.size != mss.size) return null
        val out = ArrayList<Mark>(ayas.size)
        for (i in ayas.indices) out.add(Mark(ayas[i], mss[i]))
        return normalize(out)
    }

    /** «1:2345» — عرض المدة في ثانية عشريّة واحدة للجدول. */
    fun seconds(ms: Int): String {
        if (ms <= 0) return "0.0"
        val whole = ms / 1000
        val tenth = (ms % 1000) / 100
        return whole.toString() + "." + tenth.toString()
    }
}
