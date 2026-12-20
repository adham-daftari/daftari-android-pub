package com.daftari.app.tilawa

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * تخزين نتايج التسميع: آخر الجلسات + عدّاد الأخطاء لكل آية.
 * منفصل تمامًا عن HifzStore — مابيلمسش خطط الحفظ ولا المراجعة.
 */
object TilawaStore {

    private const val PREFS = "daftari_tilawa"
    private const val KEY_SESSIONS = "sessions"
    private const val KEY_MISTAKES = "mistakes"
    private const val MAX_SESSIONS = 60

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** بينادي عليه بعد كل جلسة. warningsJson جاي من TilawaListener.onSession زي ما هو. */
    // ٢٠ ديسمبر ٢٠٢٦ — نوع الجلسة: "audio" من محرك الصوت، و"text" من شاشة النص.
    // من غير الحقل ده، سجل التسميع مايفرقش بين جلسة سمعها وجلسة اتكتبت.
    fun recordSession(ctx: Context, passage: TilawaPassage, summary: TilawaSessionSummary, warningsJson: String, kind: String = "audio") {
        val now = System.currentTimeMillis()
        val row = JSONObject()
            .put("t", now)
            .put("surah", passage.surah)
            .put("from", passage.fromAyah)
            .put("to", passage.toAyah)
            .put("audioSec", summary.audioSeconds)
            .put("keepUp", summary.keepUp)
            .put("words", summary.words)
            .put("warnings", summary.warnings)
            .put("slow", summary.abortedSlowDevice)
            .put("kind", kind)

        val arr = runCatching { JSONArray(sp(ctx).getString(KEY_SESSIONS, "[]")) }.getOrElse { JSONArray() }
        arr.put(row)
        val trimmed = JSONArray()
        val start = if (arr.length() > MAX_SESSIONS) arr.length() - MAX_SESSIONS else 0
        for (i in start until arr.length()) trimmed.put(arr.get(i))

        val counts = mistakeCounts(ctx).toMutableMap()
        val warnings = runCatching { JSONArray(warningsJson) }.getOrNull()
        if (warnings != null) {
            for (i in 0 until warnings.length()) {
                val at = warnings.optJSONObject(i)?.optString("at").orEmpty()
                val parts = at.split(":")
                if (parts.size >= 2) {
                    val key = parts[0] + ":" + parts[1]
                    counts[key] = (counts[key] ?: 0) + 1
                }
            }
        }
        val countJson = JSONObject()
        for ((k, v) in counts) countJson.put(k, v)

        sp(ctx).edit()
            .putString(KEY_SESSIONS, trimmed.toString())
            .putString(KEY_MISTAKES, countJson.toString())
            .apply()
    }

    /** كل الجلسات المحفوظة، الأحدث في الآخر. */
    fun sessions(ctx: Context): JSONArray =
        runCatching { JSONArray(sp(ctx).getString(KEY_SESSIONS, "[]")) }.getOrElse { JSONArray() }

    fun lastSession(ctx: Context): JSONObject? {
        val arr = sessions(ctx)
        return if (arr.length() == 0) null else arr.optJSONObject(arr.length() - 1)
    }

    /** "surah:ayah" -> عدد المرات اللي الآية دي اتسجلت فيها ملاحظة. */
    fun mistakeCounts(ctx: Context): Map<String, Int> {
        val raw = runCatching { JSONObject(sp(ctx).getString(KEY_MISTAKES, "{}")) }.getOrNull() ?: return emptyMap()
        val out = HashMap<String, Int>()
        val keys = raw.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = raw.optInt(k, 0)
        }
        return out
    }

    fun clear(ctx: Context) {
        sp(ctx).edit().remove(KEY_SESSIONS).remove(KEY_MISTAKES).apply()
    }
}
