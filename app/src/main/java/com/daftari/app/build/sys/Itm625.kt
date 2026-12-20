package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0625 — آلية الحزمة والتبديل والترجيع وجولة «ما الجديد».
 *
 * اللي كان: تبديل حزمة بلا أي جولة — المستخدم يفتح التطبيق يلاقي حاجات اتغيّرت
 * ومحدش قال له.
 *
 * اللي هنا: بعد أي تبديل، **جولة «ما الجديد»** بتتقارن بين الإصدار المثبّت
 * والإصدار اللي قبله: بنود اتزادت وبنود اتشالت. الجولة بتظهر لحد ما المستخدم
 * يعلّم إنه شافها (مفتاح في `Prefs`)، وبعدها ما تظهرش تاني لنفس الإصدار.
 */
object SysBTour {

    fun dismissedFor(c: Context): Int = try { S.prefs(c).getInt(SysBVersions.KEY_DISMISSED, 0) } catch (e: Throwable) { 0 }

    fun dismiss(c: Context, version: Int) { try { S.prefs(c).putInt(SysBVersions.KEY_DISMISSED, version) } catch (e: Throwable) { } }

    /** الإصدار المثبّت محتاج جولة؟ */
    fun pending(c: Context): Boolean {
        val act = SysBVersions.active(c) ?: return false
        return act.optInt("version", 0) > dismissedFor(c)
    }

    class Diff(val added: List<String>, val removed: List<String>, val version: Int)

    fun diff(c: Context): Diff {
        val act = SysBVersions.active(c) ?: return Diff(emptyList(), emptyList(), 0)
        val prev = SysBVersions.previous(c)
        val now = SysBVersions.items(act.optString("body", ""))
        val before = if (prev == null) emptyList() else SysBVersions.items(prev.optString("body", ""))
        val added = now.filter { it !in before }
        val removed = before.filter { it !in now }
        return Diff(added, removed, act.optInt("version", 0))
    }
}

class Itm625 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val act = SysBVersions.active(c)
        val d = SysBTour.diff(c)
        val pending = SysBTour.pending(c)

        SB.banner(
            c, col,
            if (act == null) "مفيش حزمة — الجولة بتظهر بعد أول تبديل"
            else if (pending) "فيه جولة «ما الجديد» مستنية للإصدار " + SB.n(c, d.version.toLong())
            else "الجولة اتشافت للإصدار " + SB.n(c, d.version.toLong()),
            if (pending) B4.gold(c) else B4.muted(c, B4.Pal.NEW)
        )

        val s = S.section(c, col, "ما الجديد", "الفرق بين آخر إصدارين", "✦")
        if (act == null) {
            S.empty(c, s, "مفيش إصدار مثبّت. ثبّت حزمة من شاشة «حزم المحتوى المرقّمة».")
        } else {
            SB.kv(c, s, "الإصدار", SB.n(c, d.version.toLong()), B4.gold(c))
            if (d.added.isEmpty() && d.removed.isEmpty()) {
                S.empty(c, s, "مفيش فرق في البنود — يمكن التغيير في نص البند نفسه.")
            }
            for (a in d.added) s.addView(B4.text(c, "＋  " + a, 12.5f, B4.ok(c)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
            for (r in d.removed) s.addView(B4.text(c, "－  " + r, 12.5f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
            if (pending) SB.action(c, s, "شفت الجولة — اقفلها", true) {
                SysBTour.dismiss(c, d.version)
                note = "اتقفلت جولة الإصدار " + SB.n(c, d.version.toLong())
                reload()
            }
        }

        val w = S.section(c, col, "التبديل", "حزمة جديدة مكان القديمة", "⇄")
        SB.kv(c, w, "المثبّت", if (act == null) "مفيش" else "الإصدار " + SB.n(c, act.optInt("version", 0).toLong()))
        SB.kv(c, w, "السجل", SB.n(c, SysBVersions.history(c).size.toLong()) + " إصدار")
        SB.action(c, w, "افتح شاشة الحزم", false) {
            note = "التبديل نفسه في «حزم المحتوى المرقّمة» (ITM-0345) — نفس السجل، مش سجل تاني"
            reload()
        }

        val r = S.section(c, col, "الترجيع", "ترجع للإصدار اللي قبله", "↺")
        val prev = SysBVersions.previous(c)
        SB.kv(c, r, "هترجع له", if (prev == null) "مفيش" else "الإصدار " + SB.n(c, prev.optInt("version", 0).toLong()))
        SB.action(c, r, "رجّع الإصدار السابق", false) {
            val (ok, msg) = SysBVersions.rollback(c)
            note = msg
            reload()
        }

        val t = S.section(c, col, "قاعدة الجولة", "عشان ما تبقاش إزعاج", "⌘")
        S.note(c, t, "الجولة بتظهر مرة واحدة لكل إصدار — بعد ما تقفلها، مفتاح sysb_new_seen بيتسجل برقم الإصدار.")
        S.note(c, t, "لو رجعت لإصدار أقدم، رقمه أقل من المفتاح، فالجولة ما بتظهرش تاني — وده مقصود.")
        B4.footer(c, col, "تبديل · ترجيع · جولة ما الجديد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حزمة · تبديل · ما الجديد", "جولة بعد كل تبديل، مرة واحدة")
        col = c0; reload(); return sv
    }
}
