package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.time.LocalTime

/**
 * SYS-33 — إيقاف قسم معين وفترة هدوء ومنع الإزعاج.
 *
 * اللي كان: `KhushuScreen` بيوقف الإزعاج في وضع الخشوع بس. اللي هنا: سياسة واحدة
 * ([SysBQuiet]) بتجاوب سؤالين: «دلوقتي فترة هدوء؟» و«القسم ده مسموح؟» — والفترة
 * اللي بتعدّي نص الليل بتتحسب صح (22:00 → 05:30). أي كود بيبعت إشعار يقدر يسألها
 * قبل ما يزعج المستخدم.
 */
object SysBQuiet {

    const val ON = "s33_on"
    const val FROM = "s33_from"
    const val TO = "s33_to"
    const val OFF = "s33_off"

    fun on(c: Context): Boolean = S.prefs(c).getBool(ON, false)
    fun setOn(c: Context, v: Boolean) { S.prefs(c).putBool(ON, v) }

    fun parse(s: String): LocalTime = try {
        val p = s.trim().split(":")
        val h = p[0].toInt().coerceIn(0, 23)
        val m = if (p.size > 1) p[1].toInt().coerceIn(0, 59) else 0
        LocalTime.of(h, m)
    } catch (e: Throwable) { LocalTime.of(22, 0) }

    fun from(c: Context): LocalTime = parse(S.prefs(c).get(FROM, "22:00"))
    fun to(c: Context): LocalTime = parse(S.prefs(c).get(TO, "05:30"))
    fun setFrom(c: Context, t: LocalTime) { S.prefs(c).put(FROM, SB.clock(t)) }
    fun setTo(c: Context, t: LocalTime) { S.prefs(c).put(TO, SB.clock(t)) }

    fun offSet(c: Context): Set<String> =
        S.prefs(c).get(OFF, "").split(",").filter { it.isNotBlank() }.toSet()

    fun isOff(c: Context, id: String): Boolean = offSet(c).contains(id)

    fun toggleDoor(c: Context, id: String) {
        val cur = offSet(c).toMutableSet()
        if (!cur.add(id)) cur.remove(id)
        S.prefs(c).put(OFF, cur.joinToString(","))
    }

    /** داخل فترة الهدوء؟ لو البداية = النهاية، الفترة مقفولة (مش 24 ساعة). */
    fun quietNow(c: Context, at: LocalTime = SB.now()): Boolean {
        if (!on(c)) return false
        val f = from(c); val t = to(c)
        if (f == t) return false
        return if (f.isBefore(t)) !at.isBefore(f) && at.isBefore(t) else !at.isBefore(f) || at.isBefore(t)
    }

    /** الحد الجاي: نوعه (يبدأ/ينتهي) والوقت، ودقايق لحد ما يوصل. */
    fun nextEdge(c: Context, at: LocalTime = SB.now()): Pair<String, LocalTime> {
        val q = quietNow(c, at)
        val target = if (q) to(c) else from(c)
        return (if (q) "ينتهي الهدوء" else "يبدأ الهدوء") to target
    }

    fun minutesUntil(c: Context, at: LocalTime = SB.now()): Int {
        val t = nextEdge(c, at).second
        var m = t.hour * 60 + t.minute - (at.hour * 60 + at.minute)
        if (m <= 0) m += 1440
        return m
    }

    /** القرار الموحّد: القسم مسموح دلوقتي؟ */
    fun allowed(c: Context, section: String): Boolean = !quietNow(c) && !isOff(c, section)
}

class Sys33 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val on = SysBQuiet.on(c)
        val quiet = SysBQuiet.quietNow(c)
        val mins = SysBQuiet.minutesUntil(c)
        val edge = SysBQuiet.nextEdge(c)
        val off = SysBQuiet.offSet(c)

        SB.banner(
            c, col,
            when {
                !on -> "فترة الهدوء مقفولة — الإشعارات مسموحة"
                quiet -> "دلوقتي داخل فترة الهدوء — مفيش إشعارات"
                else -> "دلوقتي بره فترة الهدوء — الإشعارات مسموحة"
            },
            if (quiet) B4.blue(c, B4.Pal.NEW) else if (on) B4.ok(c) else B4.muted(c, B4.Pal.NEW)
        )

        val s = S.section(c, col, "فترة الهدوء", "من وإلى — بتعدّي نص الليل عادي", "☾")
        B4.row(c, s, "فترة الهدوء", if (on) "مفعّلة" else "مقفولة", B4.toggle(c, on))
        s.getChildAt(s.childCount - 1).setOnClickListener { SysBQuiet.setOn(c, !on); reload() }
        B4.row(c, s, "من", SB.clock(SysBQuiet.from(c)))
        B4.row(c, s, "إلى", SB.clock(SysBQuiet.to(c)))
        SB.action(c, s, "تعديل الفترة", false) {
            S.ask(
                c, "فترة الهدوء",
                listOf("من (HH:mm)" to SB.clock(SysBQuiet.from(c)), "إلى (HH:mm)" to SB.clock(SysBQuiet.to(c)))
            ) { v ->
                if (v.size >= 2) {
                    SysBQuiet.setFrom(c, SysBQuiet.parse(v[0]))
                    SysBQuiet.setTo(c, SysBQuiet.parse(v[1]))
                    reload()
                }
            }
        }

        val now = S.section(c, col, "الحساب الآن", "من ساعة الجهاز", "▤")
        SB.kv(c, now, "الوقت الحالي", SB.clock(SB.now()))
        SB.kv(c, now, "داخل الهدوء؟", if (quiet) "نعم" else "لا", if (quiet) B4.blue(c, B4.Pal.NEW) else B4.ok(c))
        SB.kv(c, now, edge.first + " بعد", SB.n(c, mins.toLong()) + " دقيقة", B4.gold(c))
        SB.kv(c, now, "أقسام موقوفة", SB.n(c, off.size.toLong()) + " من " + SB.n(c, SB.doors(c).size.toLong()))
        S.note(c, now, "الحساب بياخد الحالة الحالية للساعة: لو الساعة 23:30 والفترة 22:00–05:30، الرد «داخل الهدوء» والدقايق لحد 05:30.")

        val doors = S.section(c, col, "إيقاف قسم", "القسم الموقوف ما بيبعتش إشعار ولا بيفتح من البوابة", "⛔")
        val list = SB.doors(c)
        if (list.isEmpty()) {
            S.empty(c, doors, "ملف الأبواب مش موجود — الأقسام مش معروفة.")
        } else {
            list.forEach { pair ->
                val id = pair.first
                val label = pair.second
                B4.row(c, doors, label, id, B4.toggle(c, SysBQuiet.isOff(c, id)))
                doors.getChildAt(doors.childCount - 1).setOnClickListener { SysBQuiet.toggleDoor(c, id); reload() }
            }
        }
        S.note(c, doors, "الإيقاف هنا بيسجّل القسم في سياسة واحدة (SysBQuiet.allowed). الشاشات اللي بتفتح القسم محتاجة تسأل السياسة دي قبل ما تعرض — الربط في ملفاتها مش في الباب ده.")

        val pol = S.section(c, col, "السياسة كما تُقرأ", "سطر واحد لأي كود", "⌘")
        S.note(c, pol, "SysBQuiet.allowed(c, \"worship\") ← false لما يكون القسم موقوف أو إحنا في فترة الهدوء. ده اللي يمنع الإزعاج فعلًا.")
        B4.footer(c, col, "الفترة والأقسام محفوظة على جهازك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "فترة الهدوء والأقسام", "إيقاف قسم · منع الإزعاج · فترة هدوء")
        col = c0; reload(); return sv
    }
}
