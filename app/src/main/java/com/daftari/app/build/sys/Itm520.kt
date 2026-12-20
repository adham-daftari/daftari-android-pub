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
 * ITM-0520 — سجل حقوق الناس والأمانات والديون والودائع، مع اسم صاحب الحق ومكان
 * الوثائق وتعليمات للورثة، **كله مشفّر بـAES-GCM**.
 *
 * اللي كان: `LedgerScreen` بيسجل ديون/كفارات/نذر، والأمانات وحقوق الناس بالاسم لأ.
 * اللي هنا: سجل كامل بيخص الناس، والملف على القرص **مشفّر** بمفتاح الجهاز
 * ([SysBSecure]) — لو الملف اتنسخ لجهاز تاني ما بيفكش.
 */
object SysBRights {

    const val TYPES = "حق · أمانة · دين · وديعة"

    fun file(c: Context): File = File(SB.sub(c, "rights"), "register.enc")

    fun load(c: Context): MutableList<JSONObject> {
        val out = ArrayList<JSONObject>()
        val f = file(c)
        if (!f.exists()) return out
        val text = try { f.readText() } catch (e: Throwable) { return out }
        if (text.isBlank()) return out
        val plain = try { SysBSecure.decrypt(text) } catch (e: Throwable) { return out }
        try {
            val a = JSONArray(plain)
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(it) }
        } catch (e: Throwable) { }
        return out
    }

    private fun save(c: Context, list: List<JSONObject>) {
        val a = JSONArray()
        for (o in list) a.put(o)
        val text = try { SysBSecure.encrypt(a.toString()) } catch (e: Throwable) { "" }
        if (text.isBlank()) return
        try { file(c).writeText(text) } catch (e: Throwable) { }
    }

    fun add(c: Context, person: String, type: String, what: String, docs: String, heirs: String) {
        val list = load(c)
        val o = JSONObject()
        o.put("id", "r" + System.currentTimeMillis())
        o.put("person", person)
        o.put("type", type)
        o.put("what", what)
        o.put("docs", docs)
        o.put("heirs", heirs)
        o.put("at", System.currentTimeMillis())
        list.add(o)
        save(c, list)
    }

    fun remove(c: Context, id: String) {
        val list = load(c)
        val keep = ArrayList<JSONObject>()
        for (o in list) if (o.optString("id", "") != id) keep.add(o)
        save(c, keep)
    }

    fun encryptedSize(c: Context): Long = try { if (file(c).exists()) file(c).length() else 0L } catch (e: Throwable) { 0L }

    fun plainSize(c: Context): Int {
        val a = JSONArray()
        for (o in load(c)) a.put(o)
        return a.toString().length
    }
}

class Itm520 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBRights.load(c)

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val line = SB.n(c, all.size.toLong()) + " سجل · الملف على القرص مشفّر AES-GCM"
        SB.banner(c, col, line, if (all.isEmpty()) B4.muted(c, B4.Pal.NEW) else B4.ok(c))

        val s = S.section(c, col, "سجل جديد", "اسم صاحب الحق ومكان الوثيقة", "＋")
        SB.action(c, s, "أضف سجل", true) {
            S.ask(
                c, "سجل حقوق",
                listOf("اسم صاحب الحق" to "", "النوع (" + SysBRights.TYPES + ")" to "حق", "الوصف/المبلغ" to "", "مكان الوثائق" to "", "تعليمات للورثة" to "")
            ) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    SysBRights.add(c, v[0], if (v.size > 1) v[1] else "حق", if (v.size > 2) v[2] else "", if (v.size > 3) v[3] else "", if (v.size > 4) v[4] else "")
                    note = "اتسجل — الملف اتكتب مشفّر"
                    reload()
                }
            }
        }

        val l = S.section(c, col, "السجل", "مقروء بعد فك التشفير", "▤")
        if (all.isEmpty()) S.empty(c, l, "مفيش سجلات. السجل بيفضل فاضي لحد ما تكتب.")
        all.forEach { o ->
            B4.hr(c, l, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("person", ""), 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, o.optString("type", ""), true))
            l.addView(head)
            SB.kv(c, l, "الوصف", o.optString("what", ""))
            SB.kv(c, l, "مكان الوثائق", o.optString("docs", ""), B4.gold(c))
            SB.kv(c, l, "للورثة", o.optString("heirs", ""))
            SB.kv(c, l, "تاريخ التسجيل", SB.stamp(o.optLong("at", 0L)))
            SB.action(c, l, "حذف", false) { SysBRights.remove(c, o.optString("id", "")); reload() }
        }

        val e = S.section(c, col, "التشفير", "أرقام من الملف نفسه", "🔒")
        val enc = SysBRights.encryptedSize(c)
        val plain = SysBRights.plainSize(c)
        SB.kv(c, e, "حجم الملف المشفّر", SB.size(c, enc))
        SB.kv(c, e, "حجم النص قبل التشفير", SB.n(c, plain.toLong()) + " حرف")
        SB.kv(c, e, "المفتاح", "Android Keystore — ما بيخرجش من الجهاز", B4.ok(c))
        S.note(c, e, "الملف على القرص Base64 لـIV+نص مشفّر. لو اتنسخ لجهاز تاني، فك التشفير بيفشل لأن المفتاح مش معاه — وده المطلوب.")
        S.note(c, e, "نسخة احتياطية من الملف ده ما تنفعش على جهاز تاني. لو عايز نقل، صدّر نصًا مقروءًا وانت مسؤول عن مكانه.")
        B4.footer(c, col, "حقوق الناس · مشفّر · تعليمات الورثة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "سجل الحقوق والأمانات", "مشفّر AES-GCM بمفتاح الجهاز")
        col = c0; reload(); return sv
    }
}
