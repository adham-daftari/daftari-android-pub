package com.daftari.app.podcast

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

data class Feed(val id: String, val title: String, val url: String, val publisher: String, val builtIn: Boolean)
data class Episode(val guid: String, val title: String, val date: String, val audioUrl: String, val duration: String, val desc: String)

/** بودكاست عبر RSS الرسمي للناشر فقط؛ لا نعيد استضافة أي صوت. */
object PodcastStore {
    val BUILT_IN = listOf(
        Feed("bidoon", "بدون ورق", "https://feeds.simplecast.com/_rXD2gwQ", "فيصل العقل (Simplecast)", true),
        Feed("amjad", "الشيخ أمجد سمير", "https://anchor.fm/s/105b13b94/podcast/rss", "أمجد سمير (Spotify/Anchor)", true)
    )
    private fun sp(c: Context) = c.getSharedPreferences("daftari_podcast", Context.MODE_PRIVATE)

    fun feeds(c: Context): List<Feed> {
        val out = BUILT_IN.toMutableList()
        try {
            val a = JSONArray(sp(c).getString("custom", "[]"))
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Feed(o.getString("id"), o.getString("title"), o.getString("url"), "أضفته أنت", false)) }
        } catch (e: Throwable) {}
        return out
    }
    fun addCustom(c: Context, title: String, url: String) {
        val a = try { JSONArray(sp(c).getString("custom", "[]")) } catch (e: Throwable) { JSONArray() }
        a.put(JSONObject().put("id", "c" + url.hashCode()).put("title", title).put("url", url))
        sp(c).edit().putString("custom", a.toString()).apply()
    }
    fun removeCustom(c: Context, id: String) {
        val a = try { JSONArray(sp(c).getString("custom", "[]")) } catch (e: Throwable) { JSONArray() }
        val n = JSONArray(); for (i in 0 until a.length()) if (a.getJSONObject(i).getString("id") != id) n.put(a.getJSONObject(i))
        sp(c).edit().putString("custom", n.toString()).apply()
    }
    // مفضلة
    fun favs(c: Context): Set<String> = sp(c).getStringSet("favs", emptySet()) ?: emptySet()
    fun toggleFav(c: Context, key: String): Boolean {
        val s = favs(c).toMutableSet(); val on = if (s.contains(key)) { s.remove(key); false } else { s.add(key); true }
        sp(c).edit().putStringSet("favs", s).apply(); return on
    }
    // موضع الاستئناف
    fun savePos(c: Context, key: String, ms: Int) = sp(c).edit().putInt("pos_$key", ms).apply()
    fun pos(c: Context, key: String): Int = sp(c).getInt("pos_$key", 0)
    fun key(feedId: String, ep: Episode) = feedId + "|" + ep.guid.ifEmpty { ep.audioUrl }
    fun fileName(key: String) = "pod_" + Integer.toHexString(key.hashCode()) + ".mp3"

    fun parse(xml: ByteArray): List<Episode> {
        val f = DocumentBuilderFactory.newInstance()
        try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (e: Throwable) {}
        val doc = f.newDocumentBuilder().parse(ByteArrayInputStream(xml))
        val items = doc.getElementsByTagName("item")
        val out = ArrayList<Episode>()
        for (i in 0 until items.length) {
            val it = items.item(i) as? Element ?: continue
            fun t(tag: String) = it.getElementsByTagName(tag).item(0)?.textContent?.trim() ?: ""
            val enc = it.getElementsByTagName("enclosure").item(0) as? Element
            val url = enc?.getAttribute("url") ?: ""
            if (url.isEmpty()) continue
            val dur = it.getElementsByTagName("itunes:duration").item(0)?.textContent?.trim() ?: ""
            out.add(Episode(t("guid"), t("title"), t("pubDate").take(16), url, dur, t("description").replace(Regex("<[^>]*>"), "").take(300)))
        }
        return out
    }
}
