package com.daftari.app.build.sys

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0117 + ITM-0113 — جدول تراخيص الصوتيات والبوابة اللي بتقراه.
 *
 * **البوابة تلات حالات مش حالتين (قرار صاحب التطبيق، ١٧ ديسمبر ٢٠٢٦):**
 *   · سجل فيه **قيد** يمنع → ممنوع. (ده اللي البوابة اتعملت عشانه)
 *   · سجل بترخيص مفتوح → بيتشغّل.
 *   · مفيش سجل → **بيتشغّل** وبيتسجل تحذير باسم الملف ووقته.
 *
 * ليه مش منع؟ سياسته المسجّلة: المرخّص أولًا، ولو مفيش، أصوات الشيوخ من يوتيوب
 * **مع اسم المصدر**. يعني الغياب مش جريمة — الاخفاء هو المشكلة. بوابة بتمنع
 * الغياب بتقفل الصوت كله أول ما الجدول يبقى فاضي، وده بيكسر المنتج مش بيحميه.
 *
 * السجل المطلوب: الملف · العنوان · الشيخ أو المؤذن · المصدر · نوع الترخيص ·
 * رابط الإذن أو الشروط · تاريخ الإضافة.
 */
object SysBAudio {

    const val STORE = "s117"
    const val LOG = "s117log"

    enum class Verdict { ALLOW, WARN, BLOCK }

    class Decision(val verdict: Verdict, val reason: String) {
        val allowed: Boolean get() = verdict != Verdict.BLOCK
        fun label(): String = when (verdict) {
            Verdict.ALLOW -> "مسموح"
            Verdict.WARN -> "مسموح بتحذير"
            Verdict.BLOCK -> "ممنوع"
        }
    }

    /** الحقول المطلوبة — التسمية العربية بترتيب البند. */
    val fields: List<Pair<String, String>> = listOf(
        "file" to "اسم الملف",
        "title" to "العنوان",
        "reciter" to "الشيخ أو المؤذن",
        "source" to "المصدر",
        "licence" to "نوع الترخيص",
        "url" to "رابط الإذن أو الشروط",
        "added" to "تاريخ الإضافة"
    )

    /** كلمات بتدل على منع صريح — ضيّقة عن قصد: المنع الغلط بيسكّت حاجة حلال. */
    private val blockedWords = listOf(
        "ممنوع", "بدون إذن", "غير مرخّص", "غير مصرّح",
        "all rights reserved", "unlicensed", "no permission", "not licensed"
    )

    fun list(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, o: JSONObject): JSONObject {
        if (o.optString("added", "").isBlank()) o.put("added", SB.stamp(System.currentTimeMillis()))
        return S.store(c, STORE).add(o)
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    fun missing(o: JSONObject): List<String> {
        val out = ArrayList<String>()
        for (f in fields) if (o.optString(f.first, "").isBlank()) out.add(f.second)
        return out
    }

    fun complete(o: JSONObject): Boolean = missing(o).isEmpty()

    fun record(c: Context, file: String): JSONObject? = list(c).firstOrNull {
        it.optString("file", "") == file || it.optString("title", "") == file
    }

    private fun hasBlock(licence: String): Boolean {
        val l = licence.lowercase()
        for (w in blockedWords) if (l.contains(w)) return true
        return false
    }

    /** بيدوّر على الملف نفسه في الأماكن اللي التطبيق بيشغّل منها — مش على حقل في السجل. */
    private fun existsFile(c: Context, file: String): Boolean {
        val f = java.io.File(file)
        if (f.isAbsolute) return f.exists() && f.length() > 0
        val roots = listOf(java.io.File(c.filesDir, "rsound"), java.io.File(c.filesDir, "sysb/audio"), c.filesDir, c.cacheDir)
        for (r in roots) {
            val x = java.io.File(r, file)
            if (x.exists() && x.length() > 0) return true
        }
        // بحث محدود تحت مجلد التطبيق — الملفات الصوتية مش في مكان واحد.
        var depth = 0
        var level = listOf(c.filesDir)
        while (depth < 3 && level.isNotEmpty()) {
            val next = ArrayList<java.io.File>()
            for (d in level) {
                val kids = d.listFiles() ?: continue
                for (k in kids) {
                    if (k.isFile && k.name == file && k.length() > 0) return true
                    if (k.isDirectory) next.add(k)
                }
            }
            level = next; depth++
        }
        return false
    }

    /** الترخيص بالسجل بس — من غير سؤال عن وجود الملف. */
    fun decideByName(c: Context, file: String): Decision {
        if (file.isBlank()) return Decision(Verdict.WARN, "مفيش اسم ملف — مش هينفع يتسجل تحذير")
        val rec = record(c, file)
            ?: return Decision(Verdict.WARN, "مفيش سجل ترخيص — بيتشغّل وبيتسجل تحذير")
        val licence = rec.optString("licence", "")
        if (hasBlock(licence)) return Decision(Verdict.BLOCK, "الترخيص فيه قيد يمنع التشغيل: " + licence)
        val miss = missing(rec)
        if (miss.isNotEmpty()) return Decision(Verdict.WARN, "السجل ناقص (" + miss.joinToString(" · ") + ") — بيتشغّل وبيتسجل تحذير")
        return Decision(Verdict.ALLOW, "مرخّص: " + licence + " — " + rec.optString("reciter", ""))
    }

    /** القرار الكامل: **الملف نفسه موجود** + الترخيص. */
    fun decide(c: Context, file: String): Decision {
        if (file.isBlank()) return Decision(Verdict.WARN, "مفيش اسم ملف — مش هينفع يتسجل تحذير")
        // **الملف نفسه، مش حقل في البيانات.** سجل كامل عن ملف مش موجود = صوت مش هيشتغل.
        if (!existsFile(c, file)) return Decision(Verdict.BLOCK, "الملف مش موجود على الجهاز — مفيش حاجة تتشغّل")
        return decideByName(c, file)
    }

    /** القاعدة نفسها بلا كتابة ولا قراءة مخزن — للعرض والاختبار. */
    fun ruleOf(licence: String, complete: Boolean): Decision = when {
        hasBlock(licence) -> Decision(Verdict.BLOCK, "الترخيص فيه قيد يمنع التشغيل")
        !complete -> Decision(Verdict.WARN, "السجل ناقص — بيتشغّل وبيتسجل تحذير")
        licence.isBlank() -> Decision(Verdict.WARN, "نوع الترخيص مش مكتوب — بيتشغّل وبيتسجل تحذير")
        else -> Decision(Verdict.ALLOW, "ترخيص مفتوح")
    }

    /**
     * الحالة الوحيدة للتشغيل: ملف واحد شغّال في اللحظة دي.
     *
     * **ليه:** تشغيلين فوق بعض (أذان + تذكير ذكر، أو ضغطتين على «شغّل») بيدّوا صوتين
     * متداخلين ومستخدم مش عارف يقفل مين. القرار هنا مش «مسموح؟» بس — كمان «مين شغّال دلوقتي؟».
     * النداء: [claim] قبل التشغيل، و[release] عند الوقف أو الانتهاء.
     */
    @Volatile
    private var current: String? = null

    /** بيدّي تصريح تشغيل لملف واحد. لو فيه ملف شغّال، بيرفض التاني. */
    fun claim(c: Context, file: String): Decision {
        val d = decide(c, file)
        if (!d.allowed) return d
        return claimByName(c, file)
    }

    /** نفس التصريح لملف اختاره المستخدم (محتوى URI): الوجود بيتأكد من مزوّد المحتوى. */
    fun claimUri(c: Context, uri: android.net.Uri, name: String): Decision {
        val ok = try {
            c.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length >= 0 } ?: false
        } catch (e: Throwable) { false }
        if (!ok) return Decision(Verdict.BLOCK, "الملف مش مقروء — مفيش حاجة تتشغّل")
        return claimByName(c, name)
    }

    /** التصريح بالاسم، بعد ما الوجود اتأكد بطريقة تانية. */
    private fun claimByName(c: Context, file: String): Decision {
        val d = decideByName(c, file)
        if (!d.allowed) return d
        val now = current
        if (now != null && now != file) return Decision(Verdict.BLOCK, "فيه ملف شغّال بالفعل — اقفل اللي شغّال الأول")
        current = file
        return d
    }

    /** تصريح لصوت وجوده بيتأكد بطريقة تانية (ملف في الأصول أو رابط): الترخيص + منع التشغيل المزدوج. */
    fun claimLicensed(c: Context, name: String): Decision = claimByName(c, name)

    /** بيفك التصريح. بيتنادى عند الوقف أو لما الصوت يخلص. */
    fun release() { current = null }

    /** الملف الشغّال دلوقتي، أو null. */
    fun playing(): String? = current

    /** القرار + تسجيل التحذير لو الحالة WARN. دي اللي مواضع التشغيل بتسألها. */
    fun admit(c: Context, file: String): Decision {
        val d = decide(c, file)
        if (d.verdict == Verdict.WARN) warn(c, file, d.reason)
        return d
    }

    private fun warn(c: Context, file: String, reason: String) {
        val o = JSONObject()
        o.put("file", file)
        o.put("at", System.currentTimeMillis())
        o.put("reason", reason)
        S.store(c, LOG).add(o)
        val all = S.store(c, LOG).list()
        if (all.size > 50) S.store(c, LOG).save(all.sortedByDescending { it.optLong("at", 0L) }.take(50))
    }

    /** تحذيرات التشغيل، الأحدث الأول. **`List` مش `MutableList`**: `sortedByDescending` بترجّع ليستة جديدة للقراءة، واللي عايز يعدّل يستخدم `clearWarnings`. */
    fun warnings(c: Context): List<JSONObject> =
        S.store(c, LOG).list().sortedByDescending { it.optLong("at", 0L) }

    fun clearWarnings(c: Context) { S.store(c, LOG).clear() }

    fun counts(c: Context): JSONObject {
        val all = list(c)
        var done = 0
        for (o in all) if (complete(o)) done++
        val o = JSONObject()
        o.put("total", all.size)
        o.put("complete", done)
        o.put("incomplete", all.size - done)
        return o
    }

    /** أسماء الملفات المسموحة (مش الممنوعة) — لمشغل الصوت. */
    fun allowedFiles(c: Context): JSONArray {
        val a = JSONArray()
        for (o in list(c)) {
            val f = o.optString("file", "")
            if (decide(c, f).allowed) a.put(f)
        }
        return a
    }
}
