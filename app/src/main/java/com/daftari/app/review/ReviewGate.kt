package com.daftari.app.review

import org.json.JSONObject

/**
 * بوابة المراجعة (بندا ٧١ و٧٢ من ملحق ١٢).
 *
 * ٧١: لكل مراجع بطاقة (الاسم، التخصص، الجهة، تاريخ الانضمام)، وتظهر في أسفل كل مادة
 *     باسم من راجعها وتاريخه، ويمكن إخفاء الاسم بطلب المراجع ويبقى في السجل الداخلي.
 * ٧٢: أي مادة فيها حكم شرعي (ميراث، زكاة، طهارة، قصر، كفارة، عقود) لا تُعتمد إلا
 *     بمراجعين اثنين مستقلين، ومادة اللغة والتشكيل تحتاج مراجعًا لغويًا ثالثًا.
 *
 * هذه الدوال نقية: تُقرأ من ملفات assets/review وتُختبر في سير البناء.
 */
object ReviewGate {

    const val SPECIALTY_LANGUAGE = "لغة"

    /** بطاقة مراجع بعد التحقق. */
    data class Reviewer(
        val id: String,
        val name: String,
        val specialty: String,
        val entity: String,
        val joined: String,
        val hideName: Boolean
    ) {
        /** الاسم كما يُعرض: يُخفى بطلب المراجع ويبقى في السجل الداخلي. */
        fun displayName(): String = if (hideName) "مراجع (اسمه محفوظ في السجل)" else name
    }

    data class Material(
        val id: String,
        val title: String,
        val kind: String,
        val reviewers: List<String>,
        val reviewedOn: String,
        val source: String,
        val approved: Boolean
    )

    /** مادة فيها حكم شرعي تحتاج مراجعين اثنين مستقلين. */
    fun needsTwoReviewers(kind: String) = kind == "ruling"

    /** مادة اللغة والتشكيل تحتاج مراجعًا لغويًا إضافيًا. */
    fun needsLanguageReviewer(kind: String) = kind == "language"

    fun parseReviewers(json: String): List<Reviewer> {
        val arr = JSONObject(json).optJSONArray("reviewers") ?: return emptyList()
        val out = ArrayList<Reviewer>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Reviewer(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    specialty = o.optString("specialty"),
                    entity = o.optString("entity"),
                    joined = o.optString("joined"),
                    hideName = o.optBoolean("hide_name", false)
                )
            )
        }
        return out
    }

    fun parseMaterials(json: String): List<Material> {
        val arr = JSONObject(json).optJSONArray("materials") ?: return emptyList()
        val out = ArrayList<Material>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val ids = ArrayList<String>()
            val rs = o.optJSONArray("reviewers")
            if (rs != null) for (j in 0 until rs.length()) ids.add(rs.getString(j))
            out.add(
                Material(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    kind = o.optString("kind"),
                    reviewers = ids,
                    reviewedOn = o.optString("reviewed_on"),
                    source = o.optString("source"),
                    approved = o.optBoolean("approved", false)
                )
            )
        }
        return out
    }

    /** أخطاء سجل المراجعين: البطاقة ناقصة أو مكررة. */
    fun reviewerProblems(reviewers: List<Reviewer>): List<String> {
        val problems = ArrayList<String>()
        val seen = HashSet<String>()
        for (r in reviewers) {
            val who = if (r.id.isBlank()) "(بلا معرّف)" else r.id
            if (r.id.isBlank()) problems.add("مراجع بلا معرّف")
            else if (!seen.add(r.id)) problems.add("$who: معرّف مكرر")
            if (r.name.isBlank()) problems.add("$who: الاسم ناقص")
            if (r.specialty.isBlank()) problems.add("$who: التخصص ناقص")
            if (r.entity.isBlank()) problems.add("$who: الجهة ناقصة")
            if (r.joined.isBlank()) problems.add("$who: تاريخ الانضمام ناقص")
        }
        return problems
    }

    /** أخطاء المواد: مخالفة قاعدة المراجعة المزدوجة أو نقص الإسناد. */
    fun materialProblems(materials: List<Material>, reviewers: List<Reviewer>): List<String> {
        val byId = reviewers.associateBy { it.id }
        val problems = ArrayList<String>()
        for (m in materials) {
            val who = if (m.id.isBlank()) "(مادة بلا معرّف)" else m.id
            if (m.title.isBlank()) problems.add("$who: العنوان ناقص")
            if (m.source.isBlank()) problems.add("$who: المصدر ناقص")
            for (rid in m.reviewers) if (!byId.containsKey(rid)) problems.add("$who: مراجع غير مسجل ($rid)")
            val distinct = m.reviewers.distinct()
            if (needsTwoReviewers(m.kind) && distinct.size < 2)
                problems.add("$who: مادة حكم بمراجع واحد فقط (المطلوب اثنان مستقلان)")
            if (needsLanguageReviewer(m.kind) &&
                !m.reviewers.any { byId[it]?.specialty == SPECIALTY_LANGUAGE }
            ) problems.add("$who: مادة لغة وتشكيل بلا مراجع لغوي")
            if (m.approved && distinct.isEmpty()) problems.add("$who: معتمدة بلا أي مراجع")
            if (m.approved && m.reviewedOn.isBlank()) problems.add("$who: معتمدة بلا تاريخ مراجعة")
        }
        return problems
    }

    /** سطر الإسناد الذي يظهر أسفل المادة. */
    fun attribution(material: Material, reviewers: List<Reviewer>): String {
        val byId = reviewers.associateBy { it.id }
        val names = material.reviewers.mapNotNull { byId[it]?.displayName() }
        if (names.isEmpty()) return "لم تُراجَع بعد"
        val date = if (material.reviewedOn.isBlank()) "" else " — " + material.reviewedOn
        return "راجعها: " + names.joinToString("، ") + date
    }
}
