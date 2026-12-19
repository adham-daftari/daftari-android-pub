package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * التفسير: ثلاث كتب مسموح بشحنها (الميسر، المختصر، الجلالين).
 * نص الآية المستقلة يُقرأ من quran.db فقط، وهنا نصوص التفسير فقط.
 * الكتب الأربعة المؤجلة (الطبري، القرطبي، ابن كثير، البغوي) ليست في الحزمة ولا تُعرض.
 */
object Tafsir3 {

    data class Card(
        val id: String,
        val title: String,
        val authors: String,
        val deathLine: String,
        val sourceUrl: String,
        val rightsLine: String
    )

    /**
     * مقطع التفسير: `ayahStart`/`ayahEnd` حدود الآيات اللي بيغطيها المقطع.
     * الغالب إن الاتنين متساويين (مقطع لآية)، وفيه مقاطع مجمَّعة بتغطي آيتين أو أكتر —
     * قارئ المكتبة محتاج الحدود دي عشان ميعرضش نفس النص مرتين.
     */
    data class Entry(val status: String, val paragraphs: List<String>, val ayahStart: Int = 0, val ayahEnd: Int = 0) {
        val isMissing: Boolean get() = status == "missing" || paragraphs.isEmpty()
    }

    val BOOKS = listOf("muyassar", "mukhtasar", "jalalayn")

    fun label(ctx: Context, id: String): String = when (id) {
        "muyassar" -> "التفسير الميسر"
        "mukhtasar" -> "المختصر في التفسير"
        "jalalayn" -> "تفسير الجلالين"
        else -> id
    }

    private val cache = HashMap<String, JSONObject>()

    private fun doc(ctx: Context, id: String): JSONObject? {
        cache[id]?.let { return it }
        return try {
            val raw = ctx.assets.open("tafsir3/$id.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val js = JSONObject(raw)
            cache[id] = js
            js
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    fun card(ctx: Context, id: String): Card? {
        val js = doc(ctx, id) ?: return null
        return try {
            val c = js.getJSONObject("card")
            val authors = c.optJSONArray("authors")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
                    .joinToString(" • ")
            } ?: ""
            Card(
                id = id,
                title = c.optString("title", label(ctx, id)),
                authors = authors,
                deathLine = c.optString("death_year_display", ""),
                sourceUrl = c.optString("source_url", ""),
                rightsLine = c.optString("rights_line", "")
            )
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    /** تفسير آية واحدة. null لو الكتاب مش متاح في الحزمة. */
    fun entry(ctx: Context, id: String, sura: Int, ayah: Int): Entry? {
        val js = doc(ctx, id) ?: return null
        return try {
            val ayahs = js.optJSONObject("ayahs") ?: return null
            val rec = ayahs.optJSONObject("$sura:$ayah") ?: return null
            val status = rec.optString("status", "")
            val pars = ArrayList<String>()
            rec.optJSONArray("paragraphs")?.let { a ->
                for (i in 0 until a.length()) a.optString(i)?.takeIf { it.isNotBlank() }?.let { pars.add(it) }
            }
            Entry(status, pars, rec.optInt("ayah_start", ayah), rec.optInt("ayah_end", ayah))
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    /** نص الحالة عند غياب التفسير في المصدر — من الحزمة نفسها، لا نكتبه من عندنا. */
    fun missingLabel(ctx: Context, id: String): String =
        try { doc(ctx, id)?.optString("missing_label")?.takeIf { it.isNotBlank() } ?: "لا يوجد تفسير لهذه الآية في هذه النسخة" }
        catch (e: Throwable) { "لا يوجد تفسير لهذه الآية في هذه النسخة" }
}
