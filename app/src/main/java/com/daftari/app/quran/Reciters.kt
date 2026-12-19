package com.daftari.app.quran

import android.content.Context
import org.json.JSONArray

/** قراء من mp3quran.net (بيانات القائمة من واجهتهم العامة ayat_timing/reads). rewaya نصّها كما ورد من المصدر. */
data class Reciter(val id: Int, val name: String, val rewaya: String, val folder: String) {
    val isHafs get() = rewaya.contains("حفص")
    val label get() = if (isHafs) name else "$name — $rewaya (صوت فقط)"
    fun url(sura: Int) = folder + String.format(java.util.Locale.ROOT, "%03d", sura) + ".mp3"
    val dirName get() = "r$id"
}

object Reciters {
    @Volatile private var cache: List<Reciter>? = null
    fun parse(json: String): List<Reciter> {
        val a = JSONArray(json)
        return (0 until a.length()).map { val o = a.getJSONObject(it)
            Reciter(o.getInt("id"), o.getString("name"), o.getString("rewaya"), o.getString("folder")) }
    }
    fun all(ctx: Context): List<Reciter> = cache ?: synchronized(this) {
        cache ?: try {
            parse(ctx.assets.open("reciters.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Exception) { emptyList() }.also { cache = it }
    }
}

/** توقيت الآيات داخل ملف السورة الصوتي (مللي ثانية) من mp3quran ayat_timing. */
data class AyahTime(val ayah: Int, val start: Int, val end: Int)

object AyahTiming {
    fun parse(json: String): List<AyahTime> {
        val a = JSONArray(json)
        val out = ArrayList<AyahTime>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val n = o.optInt("ayah", -1)
            if (n < 0) continue
            out.add(AyahTime(n, o.optInt("start_time"), o.optInt("end_time")))
        }
        return out.filter { it.end > it.start }.sortedBy { it.ayah }
    }
    /** الآية الجارية عند الموضع pos، أو -1 */
    fun ayahAt(t: List<AyahTime>, pos: Int): Int = t.lastOrNull { pos >= it.start }?.takeIf { pos < it.end + 400 }?.ayah ?: -1
    /** مدى التشغيل للآيات from..to، أو null لو غير متوفر */
    fun range(t: List<AyahTime>, from: Int, to: Int): Pair<Int, Int>? {
        val a = t.firstOrNull { it.ayah == from } ?: return null
        val b = t.firstOrNull { it.ayah == to } ?: return null
        return if (b.end > a.start) a.start to b.end else null
    }
}
