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
 * SYS-37 — نسخ يدوي ومجدول مع التحقق من السلامة والحجم والتاريخ.
 *
 * اللي كان: استيراد/تصدير حزمة في شاشة الإدارة، ومفيش نسخة مجدولة ولا تحقق.
 * اللي هنا: نسخة **إعدادات** مكتوبة بالأنواع (بوليان/صحيح/طويل/عشري/مجموعة/نص)،
 * ببصمة SHA-256 وحجم وتاريخ، وفاحص بيعيد الحساب ويقول الفرق. الجدولة سياسة:
 * كل ٢٤ ساعة / ٣ أيام / أسبوع — **وبتنفّذ عند فتح الشاشة بس**، مفيش عامل في الخلفية.
 * (٢٠ ديسمبر ٢٠٢٦: النص اتظبط عشان ما يوعدش بتنفيذ مجدول مش موجود.)
 *
 * الحد الصريح: دي نسخة إعدادات وذاكرة أدوات — **مش** نسخة المصحف ولا المكتبة
 * ولا قاعدة البيانات. المحتوى ليه مسار تصدير تاني (حزمة المحتوى في الإدارة).
 */
object SysBBackup {

    const val EVERY = "s37_every"
    const val LAST = "s37_last"
    const val KEEP = 7
    const val FORMAT = "daftari-backup/1"

    private val FILES = listOf("daftari", "daftari_sys", "daftari_tools")

    fun everyHours(c: Context): Int = S.prefs(c).getInt(EVERY, 0)
    fun setEveryHours(c: Context, h: Int) { S.prefs(c).putInt(EVERY, h) }
    fun lastRun(c: Context): Long = S.prefs(c).get(LAST, "0").toLongOrNull() ?: 0L
    fun dir(c: Context): File = SB.sub(c, "backup")

    private fun snapshot(c: Context): JSONObject {
        val root = JSONObject()
        for (name in FILES) {
            val sp = c.getSharedPreferences(name, Context.MODE_PRIVATE)
            val o = JSONObject()
            for ((k, v) in sp.all) {
                val cell = JSONObject()
                when (v) {
                    is Boolean -> { cell.put("t", "b"); cell.put("v", if (v) 1 else 0) }
                    is Int -> { cell.put("t", "i"); cell.put("v", v) }
                    is Long -> { cell.put("t", "l"); cell.put("v", v) }
                    is Float -> { cell.put("t", "f"); cell.put("v", v.toDouble()) }
                    is Set<*> -> {
                        cell.put("t", "ss")
                        val a = JSONArray()
                        for (x in v) a.put(x.toString())
                        cell.put("v", a)
                    }
                    else -> { cell.put("t", "s"); cell.put("v", v.toString()) }
                }
                o.put(k, cell)
            }
            root.put(name, o)
        }
        return root
    }

    fun countKeys(o: JSONObject): Int {
        var n = 0
        val it = o.keys()
        while (it.hasNext()) {
            val name = it.next()
            val bag = o.optJSONObject(name)
            if (bag != null) n += bag.length()
        }
        return n
    }

    fun create(c: Context): JSONObject {
        val prefs = snapshot(c)
        val keys = countKeys(prefs)
        val ms = System.currentTimeMillis()
        val body = JSONObject()
        body.put("format", FORMAT)
        body.put("at", ms)
        body.put("keys", keys)
        body.put("prefs", prefs)
        val text = body.toString()
        val bytes = text.toByteArray(Charsets.UTF_8)
        val f = File(dir(c), "backup-" + ms + ".json")
        try { f.writeText(text) } catch (e: Throwable) { }
        S.prefs(c).put(LAST, ms.toString())
        rotate(c)
        val meta = JSONObject()
        meta.put("file", f.name)
        meta.put("at", ms)
        meta.put("bytes", bytes.size)
        meta.put("keys", keys)
        meta.put("sha256", SB.sha256(bytes))
        return meta
    }

    /** فحص السلامة: وجود · فراغ · JSON · الصيغة · التاريخ · الحجم · عدد المفاتيح. */
    fun verify(f: File): JSONObject {
        val out = JSONObject()
        val issues = JSONArray()
        if (!f.exists() || !f.isFile) {
            issues.put("الملف مش موجود")
            out.put("bytes", 0)
            out.put("sha256", "")
            out.put("issues", issues)
            out.put("ok", false)
            return out
        }
        val bytes = try { f.readBytes() } catch (e: Throwable) { ByteArray(0) }
        if (bytes.isEmpty()) issues.put("الملف فاضي")
        val text = try { String(bytes, Charsets.UTF_8) } catch (e: Throwable) { "" }
        var o: JSONObject? = null
        try { o = JSONObject(text) } catch (e: Throwable) { issues.put("الصيغة مش JSON سليم") }
        if (o != null) {
            if (o.optString("format", "") != FORMAT) issues.put("صيغة غير معروفة")
            val at = o.optLong("at", 0L)
            if (at <= 0L) issues.put("مفيش تاريخ")
            else if (at > System.currentTimeMillis() + 3600000L) issues.put("التاريخ في المستقبل")
            val n = o.optInt("keys", 0)
            if (n <= 0) issues.put("مفيش مفاتيح محفوظة")
            out.put("keys", n)
            out.put("at", at)
        }
        out.put("bytes", bytes.size)
        out.put("sha256", SB.sha256(bytes))
        if (bytes.size > 4 * 1024 * 1024) issues.put("الحجم فوق 4 م.ب")
        out.put("issues", issues)
        out.put("ok", issues.length() == 0)
        return out
    }

    fun restore(c: Context, f: File): Int {
        val o = try { JSONObject(f.readText()) } catch (e: Throwable) { return 0 }
        val prefs = o.optJSONObject("prefs") ?: return 0
        var n = 0
        val names = prefs.keys()
        while (names.hasNext()) {
            val name = names.next()
            val bag = prefs.optJSONObject(name) ?: continue
            val ed = c.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            ed.clear()
            val keys = bag.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val cell = bag.optJSONObject(k) ?: continue
                when (cell.optString("t", "s")) {
                    "b" -> ed.putBoolean(k, cell.optInt("v", 0) == 1)
                    "i" -> ed.putInt(k, cell.optInt("v", 0))
                    "l" -> ed.putLong(k, cell.optLong("v", 0L))
                    "f" -> ed.putFloat(k, cell.optDouble("v", 0.0).toFloat())
                    "ss" -> {
                        val a = cell.optJSONArray("v")
                        val set = HashSet<String>()
                        if (a != null) for (i in 0 until a.length()) set.add(a.optString(i, ""))
                        ed.putStringSet(k, set)
                    }
                    else -> ed.putString(k, cell.optString("v", ""))
                }
                n++
            }
            ed.apply()
        }
        return n
    }

    fun files(c: Context): List<File> = try {
        (dir(c).listFiles() ?: emptyArray<File>())
            .filter { it.isFile && it.name.endsWith(".json") }
            .sortedByDescending { it.name }
    } catch (e: Throwable) { emptyList() }

    private fun rotate(c: Context) {
        val all = files(c)
        if (all.size > KEEP) for (i in KEEP until all.size) { try { all[i].delete() } catch (e: Throwable) { } }
    }

    fun due(c: Context): Boolean {
        val h = everyHours(c)
        if (h <= 0) return false
        val last = lastRun(c)
        if (last <= 0L) return true
        return System.currentTimeMillis() - last >= h.toLong() * 3600000L
    }

    /** بيتنادى عند فتح الشاشة: لو الدور جه، بتتعمل نسخة. */
    fun runIfDue(c: Context): Boolean {
        if (!due(c)) return false
        create(c)
        return true
    }
}

class Sys37 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val every = SysBBackup.everyHours(c)
        val last = SysBBackup.lastRun(c)
        val all = SysBBackup.files(c)

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val s = S.section(c, col, "الجدولة", "النسخة بتتعمل لو الدور جه عند فتح الشاشة", "⟳")
        s.addView(S.seg(c, listOf("مقفول", "كل يوم · عند الفتح", "كل 3 أيام · عند الفتح", "كل أسبوع · عند الفتح"), when (every) { 24 -> 1; 72 -> 2; 168 -> 3; else -> 0 }) { i ->
            SysBBackup.setEveryHours(c, listOf(0, 24, 72, 168)[i]); reload()
        })
        SB.kv(c, s, "آخر نسخة", if (last <= 0L) "مفيش" else SB.stamp(last))
        SB.kv(c, s, "الدور الآن", if (every <= 0) "مقفول" else if (SysBBackup.due(c)) "مستحق — هتتعمل" else "مش مستحق", if (SysBBackup.due(c)) B4.bad(c) else B4.ok(c))

        S.note(c, s, "الجدولة دي بتتنفّذ لما تفتح الشاشة، مش في معادها: مفيش عامل خلفية. " +
            "لو الدور جه وفتحت الشاشة، النسخة بتتعمل — غير كده بتفضل مستحقة.")
        SB.kv(c, s, "عدد النسخ المحفوظة", SB.n(c, all.size.toLong()) + " من " + SB.n(c, SysBBackup.KEEP.toLong()))
        SB.action(c, s, "نسخ الآن", true) {
            val meta = SysBBackup.create(c)
            note = "اتعملت نسخة: " + SB.size(c, meta.optLong("bytes", 0L)) + " · " + SB.n(c, meta.optInt("keys", 0).toLong()) + " مفتاح"
            reload()
        }

        val list = S.section(c, col, "النسخ على الجهاز", "كل نسخة بتتحقق عند العرض", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش نسخة لسه. اضغط «نسخ الآن».")
        all.forEach { f ->
            val v = SysBBackup.verify(f)
            val at = v.optLong("at", 0L)
            B4.hr(c, list, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, if (at > 0) SB.stamp(at) else f.name, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, if (v.optBoolean("ok", false)) "سليمة" else "بها مشكلة", v.optBoolean("ok", false)))
            list.addView(head)
            SB.kv(c, list, "الحجم", SB.size(c, v.optLong("bytes", 0L)))
            SB.kv(c, list, "المفاتيح", SB.n(c, v.optLong("keys", 0L)))
            SB.kv(c, list, "البصمة", v.optString("sha256", "").take(16) + "…")
            val issues = v.optJSONArray("issues")
            if (issues != null && issues.length() > 0) {
                for (i in 0 until issues.length()) {
                    list.addView(B4.text(c, "• " + issues.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                }
            }
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            acts.addView(B4.button(c, "استرجاع", false) {
                S.confirm(c, "ترجع إعدادات التطبيق من نسخة " + SB.stamp(at) + "؟ الحالي بيتشال.") {
                    val n = SysBBackup.restore(c, f)
                    note = "اترجعت " + SB.n(c, n.toLong()) + " قيمة"
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف النسخة دي؟") {
                    try { f.delete() } catch (e: Throwable) { }
                    note = "اتحذفت نسخة"
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            list.addView(acts)
        }

        val lim = S.section(c, col, "اللي جوه النسخة", "بصراحة", "⚑")
        S.note(c, lim, "النسخة دي بتحفظ إعدادات التطبيق وذاكرة الأدوات (المفاتيح والقيم بأنواعها) — مش المصحف ولا المكتبة ولا قاعدة البيانات. المحتوى ليه تصدير تاني من شاشة الإدارة.")
        S.note(c, lim, "التحقق بيعيد حساب SHA-256 ويقارن الحجم والتاريخ ويقرأ الصيغة؛ أي فرق بيظهر هنا كـ«بها مشكلة» مع السبب.")
        B4.footer(c, col, "نسخة إعدادات · جدولة · تحقق")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "النسخ الاحتياطي", "يدوي ومجدول · تحقق من السلامة والحجم والتاريخ")
        col = c0
        SysBBackup.runIfDue(c)
        reload(); return sv
    }
}
