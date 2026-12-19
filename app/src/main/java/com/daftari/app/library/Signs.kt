package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONArray

/**
 * تصنيف «علامات الساعة الكبرى» كما وصل من المدقق (`signs-final-9`): تسعة مداخل،
 * كلها من الصحيحين، وكل متن متحقق إنه مقطع حرفي من نص المصدر.
 *
 * الحقل اللي بيتعرض هو `text` (مشكّل). `text_source_verbatim` محفوظ في الحزمة
 * للمطابقة الحرفية، وما بيتعرضش: فيه علامات تنصيص واتجاه من ترميز المصدر.
 */
data class Sign(
    val id: String,
    val title: String,
    val order: Int,
    /** المتن المعروض، مشكّل، بعد تنضيف علامات العرض. */
    val text: String,
    val sanad: String,
    val source: String,
    val grade: String,
    val sourceKind: String,
    /** list = مدخل افتتاحي بقائمة مرقّمة، own = كارت علامة. */
    val matnKind: String,
    /** ملاحظة المصدر. لو فيها خلاف روائي، الشاشة بتعنونها «مختلف فيه». */
    val notes: String,
    val textFull: String,
    /** موضع العلامة في متن الحديث عند صاحبها (٧ و٨ و٩ من نفس حديث مسلم ٢٩٠١). */
    val orderInHadith: Int?,
    val orderedList: List<SignItem>,
    val orderedListNote: String,
    val countNote: String,
    val verifiedInSource: Boolean
) {
    /** الملاحظة دي خلاف روائي ولا سياق؟ الخلاف بياخد بلوك معنون. */
    val notesAreDisagreement: Boolean get() = notes.contains("خلاف")
}

/** بند في قائمة «الآيات العشر»: الموضع، اسمه، والمدخل اللي بيربط عليه. */
data class SignItem(val position: Int, val name: String, val entry: String)

object Signs {

    const val ASSET = "library2/signs.json"

    /**
     * علامات اتجاه وتنصيص ونجوم ماركداون جاية من المصدر — للمطابقة الحرفية مش للعرض.
     * بنشيلها وقت العرض بس، وما بنغيّر ولا حرف عربي.
     */
    fun displayText(s: String): String {
        if (s.isEmpty()) return s
        val b = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '"', '*' -> {}
                else -> b.append(ch)
            }
        }
        return b.replace(Regex("\\s+"), " ").trim()
    }

    fun all(ctx: Context): List<Sign> = try {
        val txt = ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONArray(txt)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val items = ArrayList<SignItem>()
            o.optJSONArray("ordered_list")?.let { la ->
                for (k in 0 until la.length()) {
                    val it = la.optJSONObject(k) ?: continue
                    items.add(SignItem(it.optInt("position"), displayText(it.optString("name")), it.optString("entry")))
                }
            }
            Sign(
                id = o.optString("id"),
                title = displayText(o.optString("title")),
                order = o.optInt("order", i + 1),
                text = displayText(o.optString("text")),
                sanad = displayText(o.optString("sanad")),
                source = displayText(o.optString("source")),
                grade = o.optString("grade"),
                sourceKind = o.optString("source_kind"),
                matnKind = o.optString("matn_kind", "own"),
                notes = displayText(o.optString("notes")),
                textFull = displayText(o.optString("text_full")),
                orderInHadith = if (o.has("order_in_hadith")) o.optInt("order_in_hadith") else null,
                orderedList = items,
                orderedListNote = displayText(o.optString("ordered_list_note")),
                countNote = displayText(o.optString("count_note")),
                verifiedInSource = o.optBoolean("matn_verified_in_source", false)
            )
        }.sortedBy { it.order }
    } catch (e: Throwable) {
        CrashGuard.log(e); emptyList()
    }

    /** سطر المصدر اللي تحت الخط الشعرة: «صحيح مسلم ٢٩٠١ · صحيح». */
    fun sourceLine(s: Sign): String =
        listOf(s.source, s.grade).filter { it.isNotBlank() }.joinToString(" · ")

    /**
     * المدخلات اللي إسنادها واحد: sign-04 وsign-05 من حديث النواس بن سمعان نفسه.
     * الإسناد يتعرض مرة واحدة، والتاني يبقى رابط للمدخل الأول.
     */
    fun sameSanadAs(all: List<Sign>, s: Sign): Sign? =
        if (s.sanad.isBlank()) null
        else all.firstOrNull { it.id != s.id && it.sanad.isNotBlank() && it.sanad == s.sanad && it.order < s.order }
}
