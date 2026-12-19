package com.daftari.app.blk2.know

import org.json.JSONArray
import org.json.JSONObject

/**
 * نموذج عرض القول الفقهي: مذهب + موقف + دليل، والخلاف **محسوب** من البيانات مش حقل نصي.
 *
 * الشكل (JSON):
 * {
 *   "statements": [
 *     {
 *       "id": "s1",
 *       "topic": "باب الطهارة",
 *       "question": "نص المسألة كما وردت من المصدر",
 *       "positions": [
 *         { "school": "الحنفي", "position": "…", "evidence": [ {"kind":"حديث","ref":"…","text":"…"} ] },
 *         { "school": "الشافعي", "position": "…", "evidence": [] }
 *     }
 *   ]
 * }
 *
 * قاعدة الخلاف: المدارس اللي مواقفها **متطابقة نصًا** بتتحسب مدرسة واحدة؛ لو النتيجة أكتر من
 * موقف واحد، الخلاف = صحيح. مفيش حقل «فيه خلاف» يكتبه المحرر — الحساب هو اللي بيقول.
 */
class Evidence(val kind: String, val ref: String, val text: String)
class Position(val school: String, val text: String, val evidence: List<Evidence>)
class Statement(
    val id: String,
    val topic: String,
    val question: String,
    val positions: List<Position>,
    /** عدد المذاهب المغطاة كما أعلنه المدقق (`schools_covered`)، أو -1 لو الحقل مش موجود. */
    val declaredCovered: Int = -1,
    /** المذاهب الغايبة بالاسم كما أعلنها المدقق (`schools_absent`). */
    val schoolsAbsent: List<String> = emptyList(),
    /** صياغة الاتفاق الجاهزة من المدقق (`agreement_wording`) — تتُعرض كما هي بلا تعديل. */
    val agreementWording: String = ""
) {

    /** عدد المواقف المختلفة فعلًا (نصًا). */
    val distinctPositions: Int get() = positions.map { it.text.trim() }.distinct().size

    /** الخلاف محسوب: أكتر من موقف مختلف = المدارس مختلفة. */
    val differs: Boolean get() = distinctPositions > 1

    /** المذاهب اللي ليها موقف فعلي في المسألة. */
    val schoolsPresent: List<String> get() = positions.map { it.school }.distinct()

    /**
     * التغطية: العدد اللي أعلنه المدقق لو موجود، وإلا المحسوب من المواقف.
     * الرقم المعلن هو المرجع لأن المدقق بيراجع على الأربعة، والمواقف ممكن تكون أقل
     * لسبب تحريري (مذهب ليه نفس نص غيره فيُدمج في العرض).
     */
    val schoolsCovered: Int get() = if (declaredCovered >= 0) declaredCovered else schoolsPresent.size

    /** الغايب: المعلن بالاسم لو موجود، وإلا اللي من الأربعة مالوش موقف هنا. */
    val absent: List<String> get() =
        if (schoolsAbsent.isNotEmpty()) schoolsAbsent
        else ALL_SCHOOLS.filter { s -> positions.none { it.school == s } }

    /** «٣ من ٤» بأرقام عربية — الشارة اللي بتقعد جنب كل مسألة. */
    val coveredLabel: String get() = arabic(schoolsCovered) + " من " + arabic(ALL_SCHOOLS.size)

    fun positionOf(school: String): Position? = positions.firstOrNull { it.school == school }

    companion object {
        val ALL_SCHOOLS = listOf("الحنفي", "المالكي", "الشافعي", "الحنبلي")
        private val AR = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        fun arabic(n: Int): String = n.toString().map { c -> if (c in '0'..'9') AR[c - '0'] else c }.joinToString("")
    }
}

object RulingParser {

    fun parse(raw: String): List<Statement> {
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<Statement>()
        try {
            val arr = JSONObject(raw).optJSONArray("statements") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pos = ArrayList<Position>()
                val pa: JSONArray = o.optJSONArray("positions") ?: JSONArray()
                for (j in 0 until pa.length()) {
                    val p = pa.getJSONObject(j)
                    val ev = ArrayList<Evidence>()
                    val ea: JSONArray = p.optJSONArray("evidence") ?: JSONArray()
                    for (k in 0 until ea.length()) {
                        val e = ea.getJSONObject(k)
                        ev.add(Evidence(e.optString("kind"), e.optString("ref"), e.optString("text")))
                    }
                    pos.add(Position(p.optString("school"), p.optString("position"), ev))
                }
                val absentArr = o.optJSONArray("schools_absent")
                val absent = ArrayList<String>()
                if (absentArr != null) for (k in 0 until absentArr.length()) absent.add(absentArr.optString(k))
                out.add(Statement(
                    o.optString("id"), o.optString("topic"), o.optString("question"), pos,
                    declaredCovered = if (o.has("schools_covered")) o.optInt("schools_covered", -1) else -1,
                    schoolsAbsent = absent,
                    agreementWording = o.optString("agreement_wording", "")
                ))
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return out
    }

    /** يبني بيان من أربع خانات نصية — للاختبار والتحقق من الحساب. */
    fun build(
        id: String, topic: String, question: String, positions: List<Position>,
        covered: Int = -1, absent: List<String> = emptyList(), agreement: String = ""
    ): String {
        val root = JSONObject()
        val arr = JSONArray()
        val o = JSONObject()
        o.put("id", id)
        o.put("topic", topic)
        o.put("question", question)
        val pa = JSONArray()
        for (p in positions) {
            val po = JSONObject()
            po.put("school", p.school)
            po.put("position", p.text)
            val ea = JSONArray()
            for (e in p.evidence) {
                val eo = JSONObject()
                eo.put("kind", e.kind)
                eo.put("ref", e.ref)
                eo.put("text", e.text)
                ea.put(eo)
            }
            po.put("evidence", ea)
            pa.put(po)
        }
        o.put("positions", pa)
        if (covered >= 0) o.put("schools_covered", covered)
        if (absent.isNotEmpty()) o.put("schools_absent", JSONArray(absent))
        if (agreement.isNotBlank()) o.put("agreement_wording", agreement)
        arr.put(o)
        root.put("statements", arr)
        return root.toString()
    }
}
