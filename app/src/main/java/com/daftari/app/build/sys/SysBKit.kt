package com.daftari.app.build.sys

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * عدة باب SYS-B (١٧ ديسمبر ٢٠٢٦).
 *
 * ليه ملف مستقل: `SysKit.kt` ملك دفعات سابقة ومش بتاعي أعدّله. اللي هنا أدوات
 * مشتركة بين بنود SYS-B بس — تجزئة، ملفات، وقت، قراءة أصول، لافتة حالة.
 * القاعدة: الشاشات بتقرا بيانات حقيقية من الجهاز؛ مفيش رقم مكتوب في نص الشاشة
 * على إنه نتيجة.
 */
object SB {

    /** إعداد الأرقام عند المستخدم — الافتراضي غربي (قراره ١٢ ديسمبر ٢٠٢٦). */
    fun ar(c: Context): Boolean = try { com.daftari.app.data.Prefs(c).arabicDigits } catch (e: Throwable) { false }

    /** رقم بالشكل المعتمد. */
    fun n(c: Context, v: Long): String = com.daftari.app.U.digits(v.toString(), ar(c))

    /** حجم مقروء. */
    fun size(c: Context, v: Long): String = com.daftari.app.U.size(v, ar(c))

    /** نص منسّق بأرقام معتمدة — القالب لاتيني دايمًا. */
    fun f(c: Context, pattern: String, vararg v: Any): String =
        try { com.daftari.app.U.digits(String.format(Locale.US, pattern, *v), ar(c)) } catch (e: Throwable) { "" }

    fun sha256(b: ByteArray): String {
        return try {
            val d = MessageDigest.getInstance("SHA-256").digest(b)
            val sb = StringBuilder()
            for (x in d) {
                val h = x.toInt() and 0xff
                if (h < 16) sb.append('0')
                sb.append(Integer.toHexString(h))
            }
            sb.toString()
        } catch (e: Throwable) { "" }
    }

    fun sha256(f: File): String = try { sha256(f.readBytes()) } catch (e: Throwable) { "" }

    fun sha256Text(s: String): String = sha256(s.toByteArray(Charsets.UTF_8))

    /** مجلد الباب داخل ملفات التطبيق — كل بند له مجلد فرعي باسمه. */
    fun dir(c: Context): File = File(c.filesDir, "sysb").let { d -> try { d.mkdirs() } catch (e: Throwable) { }; d }

    fun sub(c: Context, name: String): File = File(dir(c), name).let { d -> try { d.mkdirs() } catch (e: Throwable) { }; d }

    fun asset(c: Context, name: String): String? = try {
        c.assets.open(name).use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (e: Throwable) { null }

    fun jsonAsset(c: Context, name: String): JSONObject? = try {
        val t = asset(c, name)
        if (t == null) null else JSONObject(t)
    } catch (e: Throwable) { null }

    /** «2026-12-17 09:41» — نفس صيغة اللوج في المشروع. */
    fun stamp(ms: Long): String = try {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
        String.format(Locale.US, "%04d-%02d-%02d %02d:%02d", dt.year, dt.monthValue, dt.dayOfMonth, dt.hour, dt.minute)
    } catch (e: Throwable) { "" }

    fun clock(t: LocalTime): String = String.format(Locale.US, "%02d:%02d", t.hour, t.minute)

    fun now(): LocalTime = LocalTime.now()

    /** الأبواب من `assets/design/placement.json` — مصدر واحد للأسماء. */
    fun doors(c: Context): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val o = jsonAsset(c, "design/placement.json") ?: return out
        val a = o.optJSONArray("doors") ?: return out
        for (i in 0 until a.length()) {
            val d = a.optJSONObject(i) ?: continue
            val id = d.optString("id", "")
            if (id.isBlank()) continue
            out.add(id to d.optString("label", id))
        }
        return out
    }

    /** لافتة حالة ملوّنة أعلى الشاشة. */
    fun banner(c: Context, col: LinearLayout, text: String, color: Int) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = B4.rounded(c, color, 14)
            setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 12) }
        }
        box.addView(B4.text(c, text, 12.5f, B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)), bold = true).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START })
        col.addView(box)
    }


    /** سطر «مفتاح: قيمة» جوه كارت — بنفس شكل S.kv. */
    fun kv(c: Context, card: LinearLayout, label: String, value: String, color: Int? = null) {
        S.kv(c, card, label, value, bold = true, color = color)
    }

    /** زر بعرض الكارت. */
    fun action(c: Context, card: LinearLayout, text: String, filled: Boolean, onClick: () -> Unit): View {
        val b = B4.button(c, text, filled) { onClick() }
        b.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        card.addView(b)
        return b
    }

    /** كارت فيه سطور نصية جاهزة. */
    fun list(c: Context, col: LinearLayout, items: List<String>, title: String, sub: String, glyph: String): LinearLayout {
        val card = S.section(c, col, title, sub, glyph)
        if (items.isEmpty()) S.empty(c, card, "لا شيء")
        else items.forEach { t -> card.addView(B4.text(c, t, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 3), 0, B4.dp(c, 3)) }) }
        return card
    }

    /** مصفوفة نصوص من JSONArray — بأمان. */
    fun strList(a: JSONArray?): List<String> {
        val out = ArrayList<String>()
        if (a == null) return out
        for (i in 0 until a.length()) out.add(a.optString(i, ""))
        return out
    }
}
