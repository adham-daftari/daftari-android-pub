package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * SYS-44 — التحقق من سلامة الملفات.
 *
 * اللي كان: `BackupCodec` و`ImportMerger` بيفحصوا **صيغة** الحزمة قبل الاستيراد.
 * اللي هنا: فحص سلامة ملفات الجهاز نفسها — بيمشي على مجلد ملفات التطبيق،
 * بيسجّل بصمة SHA-256 لكل ملف في «ختم» (manifest)، وفي كل فحص بيقارن:
 * ملف اتغيّر؟ اختفى؟ اتضاف؟ فاضي؟ والتاريخ الأقدم والأحدث.
 *
 * ليه ده مهم: الملف اللي بيتكتب نصّه أو بيتصفّر بعد انقطاع كهربا بيبان كأنه سليم
 * لحد ما تحاول تقرا منه. الختم بيخليك تلاقيه في الفحص اللي بعده.
 */
object SysBIntegrity {

    const val MANIFEST = "manifest.json"
    const val HASH_LIMIT = 4L * 1024L * 1024L
    const val MAX_FILES = 4000

    fun dir(c: Context): File = SB.sub(c, "integrity")
    fun manifest(c: Context): File = File(dir(c), MANIFEST)

    fun scan(c: Context): List<SysBFile> {
        val out = ArrayList<SysBFile>()
        walk(c.filesDir, c.filesDir, out)
        return out
    }

    private fun walk(root: File, f: File, out: MutableList<SysBFile>) {
        if (out.size >= MAX_FILES) return
        val kids = try { f.listFiles() } catch (e: Throwable) { null } ?: return
        for (k in kids) {
            if (out.size >= MAX_FILES) return
            if (k.isDirectory) { walk(root, k, out); continue }
            val rel = k.absolutePath.removePrefix(root.absolutePath).trimStart('/')
            if (rel.startsWith("sysb/integrity")) continue
            val size = k.length()
            out.add(SysBFile(rel, size, if (size in 1..HASH_LIMIT) SB.sha256(k) else "", k.lastModified()))
        }
    }

    /** ختم الحالة الحالية — المرجع اللي الفحص اللي بعده بيقارن بيه. */
    fun seal(c: Context): Int {
        val entries = scan(c)
        val root = JSONObject()
        root.put("format", "daftari-manifest/1")
        root.put("at", System.currentTimeMillis())
        val a = JSONArray()
        for (e in entries) {
            val o = JSONObject()
            o.put("p", e.path)
            o.put("b", e.bytes)
            o.put("h", e.hash)
            a.put(o)
        }
        root.put("files", a)
        try { manifest(c).writeText(root.toString()) } catch (e: Throwable) { }
        return entries.size
    }

    /** يقارن الحالة الحالية بالختم. */
    fun compare(c: Context): JSONObject {
        val now = scan(c)
        val out = JSONObject()
        val changed = JSONArray()
        val missing = JSONArray()
        val added = JSONArray()
        var zero = 0
        var total = 0L
        var oldest = Long.MAX_VALUE
        var newest = 0L
        for (e in now) {
            total += e.bytes
            if (e.bytes == 0L) zero++
            if (e.at in 1 until oldest) oldest = e.at
            if (e.at > newest) newest = e.at
        }
        val f = manifest(c)
        if (!f.exists()) {
            out.put("sealed", false)
        } else {
            out.put("sealed", true)
            var old: JSONObject? = null
            try { old = JSONObject(f.readText()) } catch (e: Throwable) { }
            val a = old?.optJSONArray("files")
            if (a != null) {
                val map = HashMap<String, String>()
                val sizeMap = HashMap<String, Long>()
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    map.put(o.optString("p", ""), o.optString("h", ""))
                    sizeMap.put(o.optString("p", ""), o.optLong("b", 0L))
                }
                for (e in now) {
                    val was = map[e.path]
                    if (was == null) added.put(e.path)
                    else if (was.isNotEmpty() && e.hash.isNotEmpty() && was != e.hash) changed.put(e.path)
                }
                for (k in map.keys) {
                    var found = false
                    for (e in now) if (e.path == k) { found = true; break }
                    if (!found) missing.put(k)
                }
                out.put("sealedAt", old?.optLong("at", 0L) ?: 0L)
            }
        }
        out.put("count", now.size)
        out.put("total", total)
        out.put("zero", zero)
        out.put("changed", changed)
        out.put("missing", missing)
        out.put("added", added)
        out.put("oldest", oldest)
        out.put("newest", newest)
        return out
    }
}

/** ملف واحد في الفحص. */
data class SysBFile(val path: String, val bytes: Long, val hash: String, val at: Long)

class Sys44 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val r = SysBIntegrity.compare(c)
        val count = r.optInt("count", 0)
        val zero = r.optInt("zero", 0)
        val changed = r.optJSONArray("changed")
        val missing = r.optJSONArray("missing")
        val added = r.optJSONArray("added")
        val sealed = r.optBoolean("sealed", false)
        val bad = (changed?.length() ?: 0) + (missing?.length() ?: 0) + zero

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        SB.banner(
            c, col,
            when {
                !sealed -> "مفيش ختم مرجعي لسه — افحص، وبعدها «اختم الحالة» عشان الفحص الجاي يقدر يقارن."
                bad == 0 -> "كل الملفات سليمة ومطابقة للختم"
                else -> "في " + SB.n(c, bad.toLong()) + " ملاحظة محتاجة نظرة"
            },
            if (!sealed) B4.muted(c, B4.Pal.NEW) else if (bad == 0) B4.ok(c) else B4.bad(c)
        )

        val s = S.section(c, col, "النتيجة", "مقروءة من مجلد ملفات التطبيق", "▤")
        SB.kv(c, s, "ملفات مفحوصة", SB.n(c, count.toLong()))
        SB.kv(c, s, "الحجم الكلي", SB.size(c, r.optLong("total", 0L)))
        SB.kv(c, s, "ملفات فاضية (0 بايت)", SB.n(c, zero.toLong()), if (zero > 0) B4.bad(c) else B4.ok(c))
        SB.kv(c, s, "اتغيّرت بعد الختم", SB.n(c, (changed?.length() ?: 0).toLong()), if ((changed?.length() ?: 0) > 0) B4.bad(c) else B4.ok(c))
        SB.kv(c, s, "اختفت", SB.n(c, (missing?.length() ?: 0).toLong()), if ((missing?.length() ?: 0) > 0) B4.bad(c) else B4.ok(c))
        SB.kv(c, s, "اتضافت", SB.n(c, (added?.length() ?: 0).toLong()))
        val sealedAt = r.optLong("sealedAt", 0L)
        SB.kv(c, s, "تاريخ الختم", if (sealedAt > 0L) SB.stamp(sealedAt) else "مفيش")
        SB.action(c, s, "افحص الآن", false) { reload() }

        val seal = S.section(c, col, "الختم", "مرجع المقارنة — بيتكتب من الحالة الحالية", "✦")
        S.note(c, seal, "الختم بيسجّل مسار كل ملف وحجمه وبصمته. الفحص اللي بعده بيقارن بالختم ده، فالتغيير بيبان.")
        SB.action(c, seal, "اختم الحالة الحالية", true) {
            val n = SysBIntegrity.seal(c)
            note = "اتختمت حالة " + SB.n(c, n.toLong()) + " ملف"
            reload()
        }

        if (changed != null && changed.length() > 0) {
            val card = S.section(c, col, "ملفات اتغيّرت", "بصمتها مختلفة عن الختم", "⚠")
            for (i in 0 until changed.length()) {
                card.addView(B4.text(c, "• " + changed.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
            }
        }
        if (missing != null && missing.length() > 0) {
            val card = S.section(c, col, "ملفات اختفت", "كانت في الختم ومش موجودة", "⚠")
            for (i in 0 until missing.length()) {
                card.addView(B4.text(c, "• " + missing.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
            }
        }
        if (added != null && added.length() > 0) {
            val card = S.section(c, col, "ملفات جديدة", "اتضافت بعد الختم", "＋")
            val lim = if (added.length() > 15) 15 else added.length()
            for (i in 0 until lim) {
                card.addView(B4.text(c, "• " + added.optString(i, ""), 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
            }
            if (added.length() > lim) S.note(c, card, "و" + SB.n(c, (added.length() - lim).toLong()) + " ملف تاني")
        }
        B4.footer(c, col, "بصمة SHA-256 · حجم · تاريخ")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "سلامة الملفات", "بصمة وتاريخ وحجم لكل ملف على الجهاز")
        col = c0; reload(); return sv
    }
}
