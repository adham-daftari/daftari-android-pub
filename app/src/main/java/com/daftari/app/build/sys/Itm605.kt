package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0605 — حزمة واجهة (UI Pack) موقّعة ومرقّمة الإصدار: التطبيق بيتحقق من
 * التوقيع والبصمة قبل التثبيت.
 *
 * اللي كان: حزمة واجهة بلا توقيع ولا رقم إصدار.
 * اللي هنا: حزمة رموز (لون التأكيد · نصف القطر · كثافة العرض) بتوقيع HMAC-SHA256
 * وبصمة sha256 ورقم إصدار، وتُثبَّت بعد تحقق فقط، وترجع للإصدار السابق.
 *
 * **الأمان:** الرموز بتتقرا كقيم محدودة — اللون لازم يتحلّل، ونصف القطر بين ٤ و٣٢،
 * والكثافة من مجموعة معروفة. حزمة فيها قيمة غريبة بترفض، مش بتتحط.
 */
object SysBUiPack {

    const val STORE = "s605"

    fun template(): String {
        val o = JSONObject()
        o.put("format", "daftari-ui/1")
        o.put("version", 1)
        val t = JSONObject()
        t.put("accent", "#C9A227")
        t.put("radius", 22)
        t.put("density", "normal")
        o.put("tokens", t)
        return o.toString(2)
    }

    fun active(c: Context): JSONObject? = S.store(c, STORE).list().lastOrNull()

    fun previous(c: Context): JSONObject? {
        val h = S.store(c, STORE).list()
        return if (h.size >= 2) h[h.size - 2] else null
    }

    fun tokens(c: Context): JSONObject? = active(c)?.let {
        try { JSONObject(it.optString("body", "")).optJSONObject("tokens") } catch (e: Throwable) { null }
    }

    fun accent(c: Context, fallback: Int): Int {
        val s = tokens(c)?.optString("accent", "") ?: ""
        if (s.isBlank()) return fallback
        return try { Color.parseColor(s) } catch (e: Throwable) { fallback }
    }

    fun radius(c: Context, fallback: Int): Int {
        val r = tokens(c)?.optInt("radius", fallback) ?: fallback
        return if (r in 4..32) r else fallback
    }

    fun problems(body: String): List<String> {
        val out = ArrayList<String>()
        val o = try { JSONObject(body) } catch (e: Throwable) { return listOf("النص مش JSON") }
        if (!o.optString("format", "").startsWith("daftari-ui/")) out.add("الصيغة مش حزمة واجهة")
        if (o.optInt("version", 0) <= 0) out.add("مفيش رقم إصدار")
        val t = o.optJSONObject("tokens")
        if (t == null) out.add("مفيش رموز") else {
            val a = t.optString("accent", "")
            if (a.isBlank()) out.add("مفيش لون تأكيد")
            else try { Color.parseColor(a) } catch (e: Throwable) { out.add("اللون مش مفهوم") }
            val r = t.optInt("radius", -1)
            if (r < 4 || r > 32) out.add("نصف القطر برّه 4..32")
            val d = t.optString("density", "")
            if (d !in listOf("compact", "normal", "relaxed")) out.add("الكثافة مش من المجموعة")
        }
        return out
    }

    fun install(c: Context, body: String, sig: String): Pair<Boolean, String> {
        val bad = problems(body)
        if (bad.isNotEmpty()) return false to bad.joinToString(" · ")
        if (!SysBSig.verify(body, sig)) return false to "التوقيع مش سليم"
        val v = try { JSONObject(body).optInt("version", 0) } catch (e: Throwable) { 0 }
        val cur = active(c)
        if (cur != null && cur.optInt("version", 0) >= v) return false to "الإصدار مش أحدث"
        val o = JSONObject()
        o.put("id", "ui" + v + "-" + System.currentTimeMillis())
        o.put("version", v)
        o.put("body", body)
        o.put("sig", sig)
        o.put("hash", SB.sha256Text(body))
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).add(o)
        return true to ("اتثبّتت حزمة الواجهة " + SB.n(c, v.toLong()))
    }

    fun rollback(c: Context): Pair<Boolean, String> {
        val h = S.store(c, STORE).list()
        if (h.size < 2) return false to "مفيش إصدار قديم"
        S.store(c, STORE).remove(h.last().optString("id", ""))
        return true to "رجعت للإصدار السابق"
    }
}

class Itm605 : Fragment() {

    private lateinit var col: LinearLayout
    private var body = ""
    private var sig = ""
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))
        val act = SysBUiPack.active(c)
        SB.banner(
            c, col,
            if (act == null) "مفيش حزمة واجهة — التطبيق على رموزه الأصلية" else "حزمة واجهة مثبّتة: الإصدار " + SB.n(c, act.optInt("version", 0).toLong()),
            if (act == null) B4.muted(c, B4.Pal.NEW) else B4.ok(c)
        )

        val s = S.section(c, col, "الحزمة", "رموز الواجهة", "▤")
        if (body.isBlank()) body = SysBUiPack.template()
        val ed = EditText(c).apply {
            setText(body); textSize = 11f; minLines = 5
            setPadding(B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8), B4.dp(c, 8))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        s.addView(ed)
        val bad = SysBUiPack.problems(body)
        SB.kv(c, s, "الفحص", if (bad.isEmpty()) "مقبولة" else bad.joinToString(" · "), if (bad.isEmpty()) B4.ok(c) else B4.bad(c))
        SB.action(c, s, "وقّع ثم ثبّت", true) {
            body = ed.text.toString()
            sig = SysBSig.sign(body)
            val (ok, msg) = SysBUiPack.install(c, body, sig)
            note = msg
            reload()
        }
        SB.kv(c, s, "بصمة النص", SysBVersions.hash(body).take(16) + "…", B4.gold(c))

        val p = S.section(c, col, "المعاينة", "بالرموز المثبّتة", "◉")
        val acc = SysBUiPack.accent(c, B4.gold(c))
        val rad = SysBUiPack.radius(c, 22)
        val card = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 14), B4.dp(c, 12), B4.dp(c, 14), B4.dp(c, 12))
            background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), rad, acc, 1)
        }
        card.addView(B4.text(c, "بطاقة بالرموز المثبّتة", 13f, B4.ink(c, B4.Pal.NEW), bold = true))
        card.addView(B4.text(c, "لون التأكيد ونصف القطر من الحزمة", 11.5f, B4.muted(c, B4.Pal.NEW)))
        p.addView(card)
        SB.kv(c, p, "لون التأكيد", String.format("#%06X", 0xFFFFFF and acc))
        SB.kv(c, p, "نصف القطر", SB.n(c, rad.toLong()) + "dp")

        val r = S.section(c, col, "الترجيع", "ترجع للإصدار اللي قبله", "↺")
        SB.kv(c, r, "السجل", SB.n(c, S.store(c, SysBUiPack.STORE).list().size.toLong()) + " إصدار")
        SB.action(c, r, "رجّع الإصدار السابق", false) {
            val (ok, msg) = SysBUiPack.rollback(c)
            note = msg
            reload()
        }

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "الحزمة بتغيّر لون التأكيد ونصف القطر والكثافة بس — مفيش أكواد ولا تخطيط. حزمة واجهة تقدر تغيّر الشكل، مش السلوك.")
        S.note(c, t, "التوقيع متماثل (مفتاح الجهاز) زي حزم المحتوى — بيحمي من تعديل، مش بيوقّع ناشر خارجي.")
        S.note(c, t, "تطبيق الرموز على الشاشات القديمة لسه ما اتعملش — الشاشة دي بتثبت الحزمة وتعرض المعاينة.")
        B4.footer(c, col, "حزمة واجهة موقّعة · معاينة · ترجيع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حزمة الواجهة", "رموز موقّعة ومرقّمة، ومعاينة قبل التثبيت")
        col = c0; reload(); return sv
    }
}
