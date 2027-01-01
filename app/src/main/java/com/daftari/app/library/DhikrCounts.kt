package com.daftari.app.library

import android.content.Context
import org.json.JSONObject

/**
 * أعداد الأذكار: **بيانات**، مش منطق. المصدر `assets/adhkar-counts.json`
 * (= `daftari-data/adhkar-counts.json`، ٣٠٣ صف) — ومفيش رقم ذكر واحد مكتوب في الكوتلن.
 *
 * ١ يناير ٢٠٢٧ — **الجدول الثابت اتشال بالكامل** (قرار Main). كان ٧٢ صف مكتوبين بالإيد،
 * وفيهم رقمين غلط شهور محدش شافهم: `hisn-069` كان ١٠٠ والنص «ثلاثًا وثلاثين»، و`hisn-255`
 * كان ١٠٠ والنص «عَشْرَ مِرَارٍ». جدول ثابت جوه الكود بيتجاوز ملف البيانات = مصنع أخطاء.
 *
 * `kind` (سلوك العدّاد) بقى جوّه الملف نفسه، مش هنا:
 * `session` (بيتصفّر عند الإتمام) · `daily` (بيتراكم طول اليوم) · `open` (عدّاد مفتوح بلا هدف)
 * · `banned` (مفيش عدّاد — فعل النبي ﷺ مش أمر).
 *
 * **المشتقات** (`<id>#1/#2/#3`): الملف بيدّي `segments` بالأرقام، والمدخل الأصلي بيتقسم
 * كروت بعددها — والأصلي نفسه ما بيعرضش كارت، وإلا المستخدم يشوف ٣ كروت لنفس الذكر.
 */
object DhikrCounts {

    const val ASSET = "adhkar-counts.json"

    /**
     * صف واحد. `cap = null` = بلا سقف (عدّاد مفتوح أو ممنوع).
     * `documented` = العدد منصوص في المصدر — بيفرّق «مفيش عدّ» من «العدّ ١».
     */
    data class Row(val cap: Int?, val kind: String, val note: String = "", val documented: Boolean = cap != null)

    /** الذكر مش في الملف = بلا عدد (مش «صفر» ولا «١»). */
    private val NONE = Row(null, "open", "")

    private var cache: Map<String, Row>? = null

    /** بيقرا الملف مرة واحدة ويحتفظ بالخريطة. فشل القراءة = خريطة فاضية (كل الأذكار بلا عدد). */
    private fun all(ctx: Context): Map<String, Row> {
        cache?.let { return it }
        val out = LinkedHashMap<String, Row>()
        try {
            val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("rows") ?: return HashMap<String, Row>().also { cache = it }
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isEmpty()) continue
                val kind = o.optString("kind", "open").trim()
                val raw = if (o.isNull("count")) null else o.optInt("count", 0)
                // العدّاد المفتوح والممنوع مالهمش سقف — حتى لو الملف فيه رقم (الرقم بيوصف
                // الذكر، مش هدف للعدّاد).
                val counts = kind != "open" && kind != "banned"
                val cap = if (counts && raw != null && raw > 0) raw else null
                out[id] = Row(
                    cap = cap,
                    kind = kind,
                    note = o.optString("note").trim(),
                    documented = counts && cap != null
                )
                // مشتقات المدخل: كل رقم في `segments` = كارت مستقل بسقفه.
                val segs = o.optJSONArray("segments")
                if (segs != null) {
                    for (k in 0 until segs.length()) {
                        val v = segs.optInt(k, 0)
                        if (v > 0) out["$id#${k + 1}"] = Row(v, kind, "مشتق — المقطع ${k + 1} من ${segs.length()}")
                    }
                }
            }
        } catch (e: Throwable) {
            // ملف الأصول مش موجود (اختبارات بلا أصول) — مش بنخترع أرقام، بنرجع للافتراضي.
        }
        cache = out
        return out
    }

    fun of(ctx: Context, id: String): Row = all(ctx)[id] ?: NONE

    /** مشتقات المدخل بالترتيب (`#1`, `#2`, …). فاضية لو مفيش مشتقات. */
    fun derived(ctx: Context, id: String): List<Row> {
        val m = all(ctx)
        return (1..9).mapNotNull { m["$id#$it"] }
    }

    /** المدخل له مشتقات؟ لو أه، الأصلي ما بيعرضش كارت. */
    fun hasDerived(ctx: Context, id: String): Boolean = all(ctx).containsKey("$id#1")
}
