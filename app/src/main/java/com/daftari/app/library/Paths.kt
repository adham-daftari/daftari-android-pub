package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * شارة الحكم: النموذج `{state, label, lines, ref}`.
 *
 * - `label` لفظ واحد قصير يبان من نظرة: «صحيح» / «صحيح أو حسن» / «مختلف فيه» / «ضعيف».
 * - `lines` قول كل عالم باسمه — النص من الحزمة بلا تعديل، وما بنضيف حكمًا من عندنا.
 * - `state` بيحدد شكل الشارة: quiet (هادية) / mixed (مختلف فيه) / weak (ضعيف).
 *
 * الأربعة الضعيفة في المسارات (٦٦، ٨٧، ١٠٦، ١٢١) لازم يظهر عليها «ضعيف» صريح.
 */
data class Hakam(
    val state: String,
    val label: String,
    val lines: List<Pair<String, String>>,
    val ref: String,
    /** سطر بيوضّح الخلاف لما الحكم «مختلف فيه»: مين ضعّف ومين حسّن. */
    val why: String = ""
) {
    val short: String get() = label
}

data class PathEntry(
    val id: Int,
    val text: String,
    /** سطر المصدر المعروض: بلا أي رابط — الروابط مكانها شاشة المصادر. */
    val source: String,
    /** رابط المصدر، بيتفتح بس لو المستخدم داس على سطر المصدر. */
    val sourceUrl: String,
    /**
     * سطر الإحالة من حقول `citation` (paths-v9). `null` = مفيش citation، فالشاشة بتعرض
     * `source` زي ما هو. **مفيش تقسيم نص على «·» في أي حالة** (قرار المحتوى ٢٠٢٦-١٢-١٣ ٠٠:٣١).
     */
    val citation: Citation? = null,
    val hakam: Hakam?
)

/**
 * إحالة منظّمة: `collection` · `hadith_no` · `continuous_no`. `book` موجود في البيانات
 * **وما بيتعرضش** (قرار التصميم ٢٠٢٦-١٢-١٣ ٠٠:٣٠).
 */
data class Citation(
    val collection: String,
    val hadithNo: String,
    val continuousNo: String,
    /** `hadith_ref`: الحديث اللي الحكم منه فعلًا. فاضي = مفيش سطر. */
    val ref: String = ""
) {
    /** قابلة للعرض بس لو فيه مجموعة ورقم حديث. غير كده الشاشة ترجع لـ`source`. */
    val usable: Boolean get() = collection.isNotBlank() && hadithNo.isNotBlank()
    fun line(): String = if (continuousNo.isBlank()) "حديث $hadithNo" else "حديث $hadithNo · ترقيم متصل $continuousNo"
}

data class Path(val name: String, val title: String, val total: Int, val entries: List<PathEntry>)

object Paths {

    const val ASSET = "library2/paths.json"

    /** الجملة الثابتة لوسم «مختلف فيه» — غير منسوبة لأحد، ومستحيل تكون غلط. */
    const val MIXED_LINE = "العلماء اختلفوا في حكم هذا الحديث. التفصيل تحت."

    fun load(ctx: Context): List<Path> {
        return try {
        val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
        val p = js.optJSONObject("paths") ?: return emptyList()
        listOf("doaa" to "الدعاء", "ruqya" to "الرقية").mapNotNull { (k, title) ->
            val o = p.optJSONObject(k) ?: return@mapNotNull null
            val arr = o.optJSONArray("entries") ?: return@mapNotNull null
            val ents = ArrayList<PathEntry>()
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val raw = e.optString("source")
                ents.add(
                    PathEntry(
                        id = e.optInt("id"),
                        text = e.optString("text"),
                        source = displaySource(raw),
                        sourceUrl = urlOf(raw),
                        hakam = parse(e.optString("grading")),
                        citation = e.optJSONObject("citation")?.let { c ->
                            Citation(
                                c.optString("collection").trim(),
                                c.optString("hadith_no").trim(),
                                c.optString("continuous_no").trim(),
                                // الأرقام عربي-هندي زي ما هي في البيانات — مش بنحوّلها.
                                c.optJSONObject("hadith_ref")?.let { r ->
                                    (r.optString("collection").trim() + " " + r.optString("hadith_no").trim()).trim()
                                } ?: ""
                            )
                        }
                    )
                )
            }
            Path(k, title, o.optInt("total", ents.size), ents)
        }
        } catch (e: Throwable) {
            CrashGuard.log(e); emptyList()
        }
    }

    /** سطر المصدر بلا رابط: «الدعاء من الكتاب والسنة · إسلام هاوس · رقم ١٢٩». */
    fun displaySource(raw: String): String {
        val cut = raw.indexOf(" — http")
        val s = if (cut > 0) raw.substring(0, cut) else raw
        return s.replace(Regex("\\s*https?://\\S+"), "").trim().trimEnd('—', '،', ' ').trim()
    }

    fun urlOf(raw: String): String {
        val m = Regex("https?://\\S+").find(raw) ?: return ""
        return m.value.trimEnd('،', '.', ')')
    }

    /** أسماء العلماء كاملة وبنفس الشكل في كل الكروت. الاسم المختصر في المصدر بيتحوّل للكامل. */
    private val FULL_NAME = mapOf(
        "أبو غدة" to "عبد الفتاح أبو غدة",
        "الهلالي" to "سالم الهلالي",
        "معروف" to "بشار عواد معروف",
        "الأرناؤوط" to "شعيب الأرناؤوط",
        "عبد الباقي" to "محمد فؤاد عبد الباقي",
        "عبد الحميد" to "محمد محيي الدين عبد الحميد",
        "شاكر" to "أحمد شاكر",
        "زئي" to "زبير علي زئي"
    )

    /**
     * مش أسماء علما: «الصحيحان» مصدر (تخريج) مش حكم عالم. لو دخل في قايمة الأقوال
     * المولّد بيكتب «الصحيحان ضعّفه» — كلام مش موجود. بتتشال قبل أي توليد.
     */
    private val NOT_A_SCHOLAR = setOf("الصحيحان", "الشيخان", "الصحيحين", "الكتب الستة")

    /**
     * شارات الحكم الثمانية (حزمة تصميم الحفظ/المراجعة v1.2): صحيح · حسن · صحيح/حسن · ضعيف ·
     * إسناده ضعيف · موضوع · ليس بصحيح · مختلف فيه · **غير محكوم** لما النص مش من الثمانية.
     * بتتحسب من نص البيانات وقت العرض، مش قايمة مكتوبة في الكود.
     */
    val BADGES = listOf("صحيح", "حسن", "صحيح/حسن", "ضعيف", "إسناده ضعيف", "موضوع", "ليس بصحيح", "مختلف فيه")

    fun badgeOf(head: String): String {
        val h = head.trim()
        if (h.isEmpty()) return "غير محكوم"
        if (h in BADGES) return h
        return when {
            h.contains("موضوع") -> "موضوع"
            h.contains("ليس بصحيح") -> "ليس بصحيح"
            h.contains("مختلف") -> "مختلف فيه"
            h.contains("ضعيف") && h.contains("إسناد") -> "إسناده ضعيف"
            h.contains("ضعيف") -> "ضعيف"
            h.contains("حسن") && h.contains("صحيح") -> "صحيح/حسن"
            h.contains("صحيح") -> "صحيح"
            h.contains("حسن") -> "حسن"
            else -> "غير محكوم"
        }
    }

    fun isScholar(who: String): Boolean = who.trim() !in NOT_A_SCHOLAR

    fun fullName(who: String): String {
        val w = who.trim()
        if (w.contains(" ")) return w
        return FULL_NAME[w] ?: w
    }

    /** «ضعيف — أحمد شاكر: ضعيف، الألباني: ضعيف (سنن الترمذي ٣١٧٣)» → شارة. */
    fun parse(raw: String): Hakam? {
        if (raw.isBlank()) return null
        val dash = raw.indexOf(" — ")
        val head = if (dash >= 0) raw.substring(0, dash).trim() else raw.trim()
        val rest = if (dash >= 0) raw.substring(dash + 3).trim() else ""
        var body = rest
        var ref = ""
        val open = rest.lastIndexOf('(')
        if (open > 0 && rest.endsWith(")")) {
            ref = rest.substring(open + 1, rest.length - 1).trim()
            body = rest.substring(0, open).trim().trimEnd('،', ' ')
        }
        val lines = ArrayList<Pair<String, String>>()
        if (body.isNotBlank()) for (part in body.split("،")) {
            val c = part.indexOf(':')
            if (c > 0) {
                val who = part.substring(0, c).trim()
                if (isScholar(who)) lines.add(fullName(who) to part.substring(c + 1).trim())
            }
        }
        // **الحكم بيتعرض كامل زي ما في البيانات** (قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٥٥):
        // «صحيح لغيره» و«حسن الإسناد» و«صحيح موقوف» أحكام تامة، وقصّها لكلمة واحدة
        // بيعرض حكم مبتور على الشاشة. القص اللي مسموح: سطر التخريج بعد «—» مكانه سطر المصدر.
        val label = head.ifBlank { "" }
        val state = when (badgeOf(head)) {
            "ضعيف", "إسناده ضعيف" -> "weak"
            "موضوع", "ليس بصحيح" -> "danger"
            "مختلف فيه" -> "mixed"
            "غير محكوم" -> "unknown"
            else -> "quiet"
        }
        // «مختلف فيه» بياخد جملة ثابتة غير منسوبة. السبب: ٤٥ من ٦٢ مدخل عندهم ٣ أو ٤ آراء،
        // وأي جملة بتسمّي اتنين بتخبّي الباقي، واختيار مين يتسمّى ترتيب أسماء من عندنا.
        // والأقوال كلها بأسمائها ظاهرة تحت السطر، فالمستخدم بيشوف الحقيقة كاملة.
        val why = if (state == "mixed" && lines.isNotEmpty()) MIXED_LINE else ""
        return Hakam(state, label, lines, ref, why)
    }
}
