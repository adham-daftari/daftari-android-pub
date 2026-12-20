package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalTime

/** الدفعة ٥: SYS-139 · SYS-143 · SYS-144 · SYS-147 */

// ---------------------------------------------------------------- SYS-139
class Sys139 : Fragment() {
    private lateinit var col: LinearLayout
    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        val on = p.getBool("s139_on", false)
        val codeHash = p.get("s139_hash", "")
        val tries = p.getInt("s139_tries", 0)

        val s = S.section(c, col, "وضع الضيف", "قفل الخروج برمز", "◉")
        S.kv(c, s, "الحالة", if (on) "مفعّل" else "مقفول", bold = true, color = if (on) B4.gold(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "رمز محفوظ", if (codeHash.isBlank()) "مفيش" else "نعم (بصمة SHA-256)", bold = true)
        S.kv(c, s, "محاولات خروج فاشلة", com.daftari.app.U.digits(tries.toString()), bold = true, color = if (tries >= 5) B4.bad(c) else B4.muted(c, B4.Pal.NEW))
        // التهدئة محفوظة في الـprefs (s139_lock_until) — فإعادة تشغيل التطبيق مش بترجّع المحاولات.
        val lockLeft = com.daftari.app.build.sys.GuestGate.lockedFor(c)
        if (lockLeft > 0L) {
            val secs = (lockLeft + 999L) / 1000L
            S.kv(c, s, "مقفول مؤقتًا", if (secs >= 60L) com.daftari.app.U.digits((secs / 60L).toString()) + " دقيقة" else com.daftari.app.U.digits(secs.toString()) + " ثانية",
                bold = true, color = B4.bad(c))
        }
        S.note(c, s, "الرمز بيتخزّن كبصمة SHA-256 مش كنص. ده بيمنع قراءته من الإعدادات، بس مش تشفير كامل — الحماية الحقيقية إن الجهاز نفسه مقفول.")

        if (!on) {
            col.addView(B4.button(c, "فعّل وضع الضيف") {
                S.ask(requireContext(), "رمز الخروج (4 أرقام)", listOf("الرمز" to ""), setOf(0)) { v ->
                    if (v[0].length >= 4) { p.put("s139_hash", hash(v[0])); p.putBool("s139_on", true); p.putInt("s139_tries", 0); reload() }
                    else S.info(requireContext(), "رمز قصير", "الرمز لازم 4 أرقام على الأقل.")
                }
            })
        } else {
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            B4.addW(acts, B4.button(c, "اخرج من وضع الضيف") {
                if (tries >= 5) {
                    S.info(requireContext(), "مقفول مؤقتًا", "5 محاولات فاشلة. اقفل التطبيق وافتحه تاني، أو امسح بياناته.")
                } else S.ask(requireContext(), "رمز الخروج", listOf("الرمز" to ""), setOf(0)) { v ->
                    if (hash(v[0]) == codeHash) {
                        p.putBool("s139_on", false); p.putInt("s139_tries", 0)
                        S.info(requireContext(), "خرجت", "وضع الضيف اتقفل.")
                    } else {
                        p.putInt("s139_tries", tries + 1)
                        S.info(requireContext(), "رمز غلط", "محاولة " + (tries + 1) + " من 5.")
                    }
                    reload()
                }
            }, 1f, 0)
            B4.addW(acts, B4.button(c, "تغيير الرمز", filled = false) {
                S.ask(requireContext(), "الرمز الحالي", listOf("الرمز" to ""), setOf(0)) { v ->
                    if (hash(v[0]) == codeHash) {
                        S.ask(requireContext(), "الرمز الجديد", listOf("الرمز" to ""), setOf(0)) { n ->
                            if (n[0].length >= 4) { p.put("s139_hash", hash(n[0])); S.info(requireContext(), "تم", "الرمز اتغيّر.") }
                        }
                    } else S.info(requireContext(), "رمز غلط", "مش هيتغيّر.")
                    reload()
                }
            }, 1f, 8)
            col.addView(acts)
        }
        val hid = S.section(c, col, "اللي بيتخبّى في وضع الضيف", "أقسام شخصية", "▦")
        listOf("البطاقات والحفظ", "الالتزامات والمصاريف", "دفتر النقوط والأمانات", "سجل السجدات").forEach {
            hid.addView(B4.text(c, "· $it", 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        }
        S.note(c, hid, "الأقسام دي بتتقفل فعلًا: كل شاشة مش في قايمة وضع الضيف بتطلب الرمز في MainActivity.show(). البيانات مش بتتمسح — القفل على العبور بس.")
        B4.footer(c, col, "قفل خروج محلي ببصمة رمز — مش تشفير")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "وضع الضيف", "SYS-139 · قفل الخروج برمز")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-143
class Sys143 : Fragment() {
    private lateinit var col: LinearLayout
    private fun classify(text: String): String = when {
        text.contains("http://") || text.contains("https://") -> "رابط"
        Regex("[\\u0600-\\u06FF]").containsMatchIn(text) -> "نص عربي"
        text.length < 120 -> "نص قصير"
        else -> "نص طويل"
    }
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s143"); val all = st.list()
        val s = S.section(c, col, "استقبال المشاركة", "من تطبيقات تانية", "◉")
        S.kv(c, s, "مستلم", com.daftari.app.ArCount.count(all.size.toLong(), "عنصر واحد", "عنصران", "عناصر", "عنصرًا", com.daftari.app.U.arabicMode), bold = true)
        S.kv(c, s, "الحالة", "المعالجة جاهزة · الاستقبال نفسه محتاج intent-filter", bold = true, color = B4.gold(c))
        S.note(c, s, "الشاشة دي بتستقبل النص وتصنّفه وتحفظه. استقبال المشاركة من تطبيق تاني لسه مش متفعّل.")

        col.addView(B4.button(c, "جرّب مشاركة (لزق نص)") {
            S.ask(requireContext(), "النص المشارك", listOf("النص" to "")) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("text", v[0]).put("kind", classify(v[0])).put("date", S.today().toString()))
                    reload()
                }
            }
        })
        val l = S.section(c, col, "المستلم", "مصنّف", "▤")
        if (all.isEmpty()) S.empty(c, l, "مفيش عناصر.")
        all.sortedByDescending { it.optString("date") }.forEach { o ->
            B4.hr(c, l, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("kind"), 12f, B4.gold(c), bold = true))
            h.addView(B4.text(c, o.optString("date"), 10.5f, B4.muted(c, B4.Pal.NEW)))
            l.addView(h)
            l.addView(B4.text(c, o.optString("text").take(160), 12f, B4.ink(c, B4.Pal.NEW)))
            h.setOnLongClickListener { S.confirm(requireContext(), "تحذف العنصر؟") { st.remove(o.optString("id")); reload() }; true }
        }
        S.kv(c, l, "عدد النصوص", com.daftari.app.U.digits(all.count { it.optString("kind").startsWith("نص") }.toString()))
        S.kv(c, l, "عدد الروابط", com.daftari.app.U.digits(all.count { it.optString("kind") == "رابط" }.toString()))
        B4.footer(c, col, "تصنيف محلي — مفيش إرسال لأي مكان")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "استقبال المشاركة", "SYS-143 · من تطبيقات تانية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-144
class Sys144 : Fragment() {
    private lateinit var col: LinearLayout
    /** CSV بسيط: فواصل وأسطر، مع دعم علامات التنصيص */
    private fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val cur = ArrayList<String>(); val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' && inQuotes && i + 1 < text.length && text[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> { cur.add(field.toString()); field.clear() }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (field.isNotEmpty() || cur.isNotEmpty()) { cur.add(field.toString()); rows.add(cur.toList()); cur.clear(); field.clear() }
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || cur.isNotEmpty()) { cur.add(field.toString()); rows.add(cur.toList()) }
        return rows
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s144"); val all = st.list()
        val s = S.section(c, col, "الاستيراد", "CSV أو JSON", "▤")
        S.kv(c, s, "صفوف مستوردة", com.daftari.app.U.digits(all.size.toString()), bold = true, color = B4.gold(c))
        S.kv(c, s, "منها CSV", all.count { it.optString("from") == "csv" }.toString())
        S.kv(c, s, "منها JSON", all.count { it.optString("from") == "json" }.toString())

        col.addView(B4.button(c, "استيراد CSV") {
            S.ask(requireContext(), "CSV", listOf("الصق النص (سطر عنوان + صفوف)" to "")) { v ->
                val rows = parseCsv(v[0])
                if (rows.size < 2) { S.info(requireContext(), "ملف قصير", "محتاج سطر عنوان وصف واحد على الأقل. اللي اتقرأ: " + rows.size + " سطر."); return@ask }
                val head = rows.first()
                var added = 0; var bad = 0
                rows.drop(1).forEach { r ->
                    if (r.size != head.size) { bad++; return@forEach }
                    val o = JSONObject()
                    head.forEachIndexed { i, h -> o.put(h.ifBlank { "عمود$i" }, r[i]) }
                    o.put("from", "csv"); st.add(o); added++
                }
                S.info(requireContext(), "تم الاستيراد", "أعمدة: " + head.joinToString(" · ") + "\nأُضيف: " + com.daftari.app.U.digits("$added") + "\nسطر ناقص: " + com.daftari.app.U.digits("$bad"))
                reload()
            }
        })
        col.addView(B4.button(c, "استيراد JSON", filled = false) {
            S.ask(requireContext(), "JSON", listOf("الصق مصفوفة كائنات" to "")) { v ->
                var added = 0; var bad = 0
                try {
                    val arr = JSONArray(v[0].trim())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i)
                        if (o == null) bad++ else { o.put("from", "json"); st.add(o); added++ }
                    }
                } catch (e: Throwable) { bad++ }
                S.info(requireContext(), "تم الاستيراد", "أُضيف: " + com.daftari.app.U.digits("$added") + "\nغير صالح: " + com.daftari.app.U.digits("$bad"))
                reload()
            }
        })
        val l = S.section(c, col, "العناصر", com.daftari.app.U.digits(all.size.toString()), "◉")
        if (all.isEmpty()) S.empty(c, l, "مفيش عناصر مستوردة.")
        // القص كان بيحصل بصمت: ٥٠٠ عنصر بيتعرض منهم ٣٠ ومفيش أي إشارة للباقي.
        if (all.size > 30) S.note(c, l, "معروض " + com.daftari.app.ArCount.count(30L, "عنصر واحد", "عنصرين", "عناصر", "عنصرًا") + " من " + com.daftari.app.ArCount.count(all.size.toLong(), "عنصر واحد", "عنصرين", "عناصر", "عنصرًا"))
        all.take(30).forEach { o ->
            B4.hr(c, l, 4, 4)
            val keys = o.keys().asSequence().filter { it != "id" && it != "from" }.take(3).joinToString(" · ") { k -> k + ": " + o.optString(k) }
            l.addView(B4.text(c, "[" + o.optString("from") + "] " + keys, 11.5f, B4.ink(c, B4.Pal.NEW)))
        }
        col.addView(B4.button(c, "مسح المستورد", filled = false) {
            S.confirm(requireContext(), "تمسح كل المستورد؟") { st.clear(); reload() }
        })
        B4.footer(c, col, "تحليل محلي — مفيش رفع لأي سيرفر")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الاستيراد", "SYS-144 · CSV وJSON")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-147
class Sys147 : Fragment() {
    private lateinit var col: LinearLayout

    // ١٦ ديسمبر ٢٠٢٦: قسم «أوضاع التنبيه» (بيت/عمل/مسجد/سفر/نوم) اتشال — مش في السبيك.
    // السبيك طالب: «اختيار صوت مختلف لكل صلاة، وصوت خاص للفجر، ومعاينة الصوت». اللي فضل هو ده،
    // ومتوصل بالمحرك الحقيقي: Prefs.adhanChoice/setAdhanChoice + AdhanStore.
    private fun preview(c: android.content.Context, pr: String) {
        try {
            val path = com.daftari.app.prayer.AdhanStore.fileFor(c, pr)
            if (path != null) {
                com.daftari.app.prayer.ReminderSound.start(c, java.io.File(path), alarm = false)
            } else {
                S.info(c, "معاينة", "مفيش ملف صوت متسجّل للصلاة دي — الأذان الافتراضي للجهاز هو اللي هيشتغل.")
            }
        } catch (e: Throwable) { }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val prefs = com.daftari.app.data.Prefs(c)
        val sounds = try { com.daftari.app.prayer.AdhanStore.sheikhs(c) } catch (e: Throwable) { emptyList() }
        val soundNames = mutableListOf("الافتراضي", "بلا صوت")
        val soundIds = mutableListOf("default", "silent")
        sounds.forEach { soundNames.add(it.name); soundIds.add(it.id) }

        val ps = S.section(c, col, "صوت الأذان", "لكل صلاة صوتها", "◉")
        com.daftari.app.prayer.PrayerEngine.FIVE.forEach { pr ->
            val curId = try { prefs.adhanChoice(pr) } catch (e: Throwable) { "default" }
            val curName = when (curId) {
                "default" -> "الافتراضي"
                "silent" -> "بلا صوت"
                else -> sounds.firstOrNull { it.id == curId }?.name ?: curId
            }
            B4.row(c, ps, pr, curName, null)
            ps.getChildAt(ps.childCount - 1).setOnClickListener {
                com.daftari.app.ui.design.Dlg.build(c).setTitle("صوت أذان " + pr)
                    .setItems(soundNames.toTypedArray()) { _, w ->
                        try { prefs.setAdhanChoice(pr, soundIds[w]) } catch (e: Throwable) { }
                        reload()
                    }.show()
            }
        }
        // معاينة الصوت — السبيك طالبها.
        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "معاينة صوت الفجر") { preview(c, "الفجر") }, 1f, 0)
        B4.addW(acts, B4.button(c, "معاينة الصوت المختار للظهر", filled = false) { preview(c, "الظهر") }, 1f, 8)
        col.addView(acts)
        S.note(c, ps, "كل صلاة صوتها المستقل — والفجر واحد منهم، فتقدر تحطله صوت مختلف. المعاينة بتشغّل الملف المختار فورًا.")
        B4.footer(c, col, "الأصوات من مكتبة التطبيق — الإشعار بيستخدم المختار لكل صلاة")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "أوضاع التنبيه", "SYS-147 · البيت والعمل والمسجد والسفر والنوم")
        col = c0; reload(); return sv
    }
}
