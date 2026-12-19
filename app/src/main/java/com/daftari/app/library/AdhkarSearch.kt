package com.daftari.app.library

import java.text.Normalizer

/**
 * بحث نصي في الأذكار: تطبيع التشكيل والهمزات والألفات، ومطابقة الجزء المطلوب.
 * النتيجة بتحمل الذكر والأبواب اللي بيظهر فيها (بعد الدمج) وسنده.
 */
object AdhkarSearch {

    data class Hit(
        val entry: Adhkar2.Entry,
        val groupName: String,
        val groupTitle: String,
        val sanad: String
    )

    fun normalize(s: String): String {
        var t = Normalizer.normalize(s, Normalizer.Form.NFKD)
        t = t.filter { !Character.getType(it).equals(Character.NON_SPACING_MARK.toInt()) }
        t = t.replace('\u0640', ' ')
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        t = t.replace('ى', 'ي').replace('ة', 'ه')
        t = t.replace('\u200c', ' ').replace('\u200f', ' ').replace('\u200e', ' ')
        t = t.replace(Regex("[\\u0610-\\u061a\\u06d6-\\u06ed]"), "")
        return t.replace(Regex("\\s+"), " ").trim().lowercase()
    }

    fun search(groups: List<Adhkar2.Group>, query: String, limit: Int = 200): List<Hit> {
        val q = normalize(query)
        if (q.length < 2) return emptyList()
        val out = ArrayList<Hit>()
        for (g in groups) {
            val title = g.titleClean.ifBlank { g.name }
            for (e in g.entries) {
                if (SearchText.matches(e.text, query)) {
                    out.add(Hit(e, g.name, title, e.sanad))
                    if (out.size >= limit) return out
                }
            }
        }
        return out
    }
}
