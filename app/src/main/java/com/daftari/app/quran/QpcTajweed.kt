package com.daftari.app.quran

import android.content.Context
import org.json.JSONObject

/**
 * ٣٠ ديسمبر ٢٠٢٦ — **اللون جوّه صفحة الخط، مش صفحة نص تانية.**
 *
 * قرار Main: صفحة `QpcPageView` (خط QPC المطبوع) بتطلع ١٥ سطر · عمود ٨٦٧ · مسافة ١٠١
 * ومفيش كلمة مقسومة — فهي مقبولة. المطلوب **اللون بس**، مش تخطيط جديد. فالتلوين اتنقل
 * من `TextView` بخط عادي (اللي كان بيحاول يشبه المصحف ويبوّظ عدد السطور) لصفحة الخط.
 *
 * الصفحة بترسم رموز PUA بـ`canvas.drawText`، فمفيش `Spannable` تتحقن جوّاها. لذلك
 * اللون على مستوى **الكلمة**: كل كلمة QPC بتاخد حكمها الغالب من `TajweedStore`،
 * والكلمة اللي ملهاش حكم تفضل حبر عادي.
 *
 * الخريطة (`quran-tajweed/qpc-word-rule.json`) مولَّدة بـ`tools/gen_qpc_word_rules.py`
 * من `qpc-hafs-word-by-word.json.gz` (نفس ترقيم كلمات `qpc/p<N>.json`) +
 * `quran-uthmani-tajweed.json`. ٤٩٦١٦ كلمة من ٧٧ ألف ليها حكم.
 */
object QpcTajweed {
    private const val ASSET = "quran-tajweed/qpc-word-rule.json"

    @Volatile private var rules: HashMap<Int, Char>? = null

    /** معرّف كلمة QPC ← حرف الحكم (`TajweedStore.RULES`). بيتقرا مرة واحدة. */
    private fun load(ctx: Context): HashMap<Int, Char> = rules ?: synchronized(this) {
        rules ?: (try {
            val raw = ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val o = JSONObject(raw).optJSONObject("rules") ?: JSONObject()
            val m = HashMap<Int, Char>(o.length() * 2)
            for (k in o.keys()) {
                val id = k.toIntOrNull() ?: continue
                val v = o.optString(k)
                if (v.isNotEmpty()) m[id] = v[0]
            }
            android.util.Log.i("DAFTARI", "QPC_TAJ_RULES loaded=" + m.size)
            m
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            android.util.Log.e("DAFTARI", "QPC_TAJ_RULES missing — الصفحة هتفضل حبر عادي")
            HashMap()
        }).also { rules = it }
    }

    /** حكم الكلمة، أو `null` لو ملهاش حكم. */
    fun ruleOf(ctx: Context, wordId: Int): Char? = load(ctx)[wordId]

    /** لون الكلمة من مفتاح التجويد، أو `null` لو ملهاش حكم. */
    fun colorOf(ctx: Context, wordId: Int): Int? {
        val r = ruleOf(ctx, wordId) ?: return null
        return TajweedStore.RULES[r]?.second
    }
}
