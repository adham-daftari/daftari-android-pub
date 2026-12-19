package com.daftari.app.review

import org.json.JSONArray
import org.json.JSONObject

/**
 * بند ٧٣ من ملحق ١٢: سجل التصحيحات العام.
 *
 * شاشة داخل التطبيق تعرض ما صُحّح من أخطاء في المحتوى بعد الإبلاغ عنها:
 * المادة، والتاريخ، وما تغيّر، ومن راجعه. شفافية تبني الثقة.
 *
 * قاعدة صارمة: السجل لا يحتوي أسماء المبلّغين ولا أي معرّف يدلّ عليهم.
 * أي حقل من حقول المبلّغ في الملف يُرفض ويُبلَّغ عنه، ولا يُعرض.
 */
object Corrections {

    /** أسماء الحقول الممنوعة لأنها تكشف المبلّغ. */
    val FORBIDDEN_KEYS = listOf("reporter", "reportedBy", "reporterName", "phone", "email", "userId", "deviceId", "ip", "المبلّغ", "اسم_المبلّغ", "رقم")

    data class Entry(
        val id: String,
        val material: String,
        val date: String,
        val change: String,
        val reviewer: String,
        val source: String
    )

    /** يقرأ السجل ويرفض أي مدخل فيه حقل ممنوع. يعيد (المداخل الصحيحة، رسائل الرفض). */
    fun parse(json: String): Pair<List<Entry>, List<String>> {
        val out = ArrayList<Entry>()
        val rejects = ArrayList<String>()
        val arr = try {
            val o = JSONObject(json)
            o.optJSONArray("corrections") ?: JSONArray()
        } catch (e: Throwable) {
            return emptyList<Entry>() to listOf("ملف السجل غير صالح")
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val bad = FORBIDDEN_KEYS.filter { o.has(it) }
            val id = o.optString("id")
            if (bad.isNotEmpty()) {
                rejects.add("مدخل «$id» مرفوض: فيه حقل يكشف المبلّغ (" + bad.joinToString(", ") + ")")
                continue
            }
            val material = o.optString("material").trim()
            val date = o.optString("date").trim()
            val change = o.optString("change").trim()
            val reviewer = o.optString("reviewer").trim()
            val source = o.optString("source").trim()
            if (material.isEmpty() || date.isEmpty() || change.isEmpty() || reviewer.isEmpty()) {
                rejects.add("مدخل «$id» ناقص: لازم المادة والتاريخ وما تغيّر ومن راجعه")
                continue
            }
            out.add(Entry(id, material, date, change, reviewer, source))
        }
        // الأحدث أولًا
        return out.sortedByDescending { it.date } to rejects
    }

    /** هل السجل فاضي؟ الشاشة تعرض حالة فارغة صريحة بدل جدول فارغ. */
    fun isEmpty(entries: List<Entry>) = entries.isEmpty()
}
