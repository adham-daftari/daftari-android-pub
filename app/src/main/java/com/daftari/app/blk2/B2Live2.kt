package com.daftari.app.blk2

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import org.json.JSONObject

/** ٤٨ · ٤٥ · ٤٣ · ٤٤ — حلقة التعلّم: مهام، ممارسة، دروس، مسارات. */

/** ٤٨ — المهام والأوراد */
class S48Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "المهام والأوراد")
        val col = sc.col
        val st = L.store(ctx, "s48_tasks")
        val all = st.list()
        val done = all.count { it.optBoolean("done") }
        col.addView(B2.tabbar(ctx, listOf("اليوم", "الأسبوع", "الأوراد", "المكتمل"), 0))

        val ward = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        ward.addView(B2.t(ctx, "ورد اليوم · " + Ar.ratio(done, all.size), 11f, B2.SUB))
        ward.addView(B2.segments(ctx, all.size.coerceAtLeast(1), done, 4))
        col.addView(ward)

        col.addView(B2.section(ctx, "مهام اليوم", Ar.count(all.size, "مهمة"), onDark = true))
        if (all.isEmpty()) {
            col.addView(B2.emptyState(ctx, GlyphKind.CHECK, "مفيش مهام", "أضف أول مهمة أو ورد", "إضافة مهمة +", onAction = { add(f) }))
        }
        all.forEach { o ->
            val isDone = o.optBoolean("done")
            col.addView(B2.row(ctx, GlyphKind.CHECK, o.optString("title"), o.optString("sub"),
                chip = if (isDone) "تم" else "لسه", chipDark = isDone).apply {
                isClickable = true
                setOnClickListener {
                    st.update(o.optString("id")) { it.put("done", !isDone) }
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
                setOnLongClickListener {
                    L.confirm(ctx, "تحذف «" + o.optString("title") + "»؟") {
                        st.remove(o.optString("id"))
                        (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                    }
                    true
                }
            })
        }
        // زر واحد بس: في الحالة الفاضية الزر جوه emptyState.
        if (all.isNotEmpty()) col.addView(B2.button(ctx, "إضافة مهمة +") { add(f) })
        col.addView(B2.note(ctx, "المهام محفوظة على الجهاز · مكتمل " + Ar.ratio(done, all.size)))
        return sc.root
    }
    private fun add(f: Fragment) {
        val ctx = f.requireContext()
        L.ask(ctx, "مهمة جديدة", listOf("العنوان" to "", "الوقت/الوصف" to "")) { v ->
            if (v[0].isNotBlank()) {
                L.store(ctx, "s48_tasks").add(JSONObject().put("title", v[0]).put("sub", v[1]).put("done", false))
                (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
            }
        }
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}

/** ٤٥ — الممارسة (بطاقات سؤال/جواب + نتيجة محفوظة) */
class S45Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "الممارسة", "بطاقات المراجعة")
        val col = sc.col
        val st = L.store(ctx, "s45_cards")
        val all = st.list()
        // `s45_asked` · `s45_right` اتشالوا (١٦ ديسمبر ٢٠٢٦): عدّادات مخترعة — مفيش نص في السبيك
        // بيطلب نتيجة ولا دقة. البطاقات والسؤال والجواب بيفضلوا زي ما هما.

        if (all.isEmpty()) {
            col.addView(B2.emptyState(ctx, GlyphKind.TARGET, "مفيش بطاقات", "ضيف سؤال وجواب، والبطاقات بتتسأل عشوائي", "بطاقة جديدة +", onAction = { add(f) }))
            return sc.root
        }
        val card = all[(Math.random() * all.size).toInt()]
        val hero = B2.card(ctx, 12, 14, 16)
        hero.addView(B2.t(ctx, "سؤال", 10f, B2.SUB))
        hero.addView(B2.t(ctx, card.optString("q"), 15f, B2.INK, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B2.dp(ctx, 6) }
        })
        col.addView(hero)
        col.addView(B2.button(ctx, "إظهار الجواب") {
            L.say(ctx, card.optString("q"), card.optString("a").ifBlank { "مفيش جواب مسجّل." })
        })
        col.addView(B2.row(ctx, GlyphKind.CHECK, "عرفت", "تحسب صح", chevron = true).apply {
            isClickable = true
            setOnClickListener {
                (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
            }
        })
        col.addView(B2.row(ctx, GlyphKind.REFRESH, "مش فاكر", "تحسب غلط وتعيد", chevron = true).apply {
            isClickable = true
            setOnClickListener {
                (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
            }
        })
        col.addView(B2.button(ctx, "بطاقة جديدة +", primary = false) { add(f) })
        col.addView(B2.note(ctx, "بطاقاتك إنت · محفوظة على الجهاز"))
        return sc.root
    }
    private fun add(f: Fragment) {
        val ctx = f.requireContext()
        L.ask(ctx, "بطاقة", listOf("السؤال" to "", "الجواب" to "")) { v ->
            if (v[0].isNotBlank()) {
                L.store(ctx, "s45_cards").add(JSONObject().put("q", v[0]).put("a", v[1]))
                (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
            }
        }
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}

/** ٤٣ — الدروس (تقدّم محسوب) */
class S43Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "الدروس", "دروس التجويد")
        val col = sc.col
        val st = L.store(ctx, "s43_lessons")
        val all = st.list()
        val done = all.count { it.optBoolean("done") }
        val pct = if (all.isEmpty()) 0f else done.toFloat() / all.size

        val hero = B2.card(ctx, 12, 12, 14)
        hero.addView(B2.t(ctx, "الدرس الحالي", 11f, B2.SUB))
        val current = all.firstOrNull { !it.optBoolean("done") }
        hero.addView(B2.t(ctx, current?.optString("title") ?: "خلصت كل الدروس", 15f, B2.INK, bold = true))
        hero.addView(B2.progress(ctx, pct, 6))
        hero.addView(B2.t(ctx, "خلّصت " + Ar.n(done) + " من " + Ar.n(all.size) + " · " + Ar.pct((pct * 100f).toDouble()), 10.5f, B2.MUTED))
        col.addView(hero)

        val addLesson: () -> Unit = {
            L.ask(ctx, "درس", listOf("العنوان" to "", "الوصف" to "")) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("title", v[0]).put("sub", v[1]).put("done", false))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }
        }
        col.addView(B2.section(ctx, "الدروس", Ar.count(all.size, "درس"), onDark = true))
        if (all.isEmpty()) col.addView(B2.emptyState(ctx, GlyphKind.BOOK, "مفيش دروس", "ضيف الدروس وحدد اللي خلص", "درس جديد +", onAction = addLesson))
        all.forEach { o ->
            val isDone = o.optBoolean("done")
            col.addView(B2.row(ctx, GlyphKind.BOOK, o.optString("title"), o.optString("sub"),
                chip = if (isDone) "خلصت" else "لسه", chipDark = isDone).apply {
                isClickable = true
                setOnClickListener {
                    st.update(o.optString("id")) { it.put("done", !isDone) }
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
                setOnLongClickListener {
                    L.confirm(ctx, "تحذف الدرس؟") {
                        st.remove(o.optString("id"))
                        (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                    }
                    true
                }
            })
        }
        if (all.isNotEmpty()) col.addView(B2.button(ctx, "درس جديد +", onClick = addLesson))
        return sc.root
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}

/** ٤٤ — المسارات (خطوات وتقدّم محسوب) */
class S44Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "المسارات")
        val col = sc.col
        val st = L.store(ctx, "s44_paths")
        val all = st.list()

        val addPath: () -> Unit = {
            L.ask(ctx, "مسار", listOf("الاسم" to "", "عدد الخطوات" to ""), setOf(1)) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("title", v[0]).put("steps", v[1].toIntOrNull() ?: 0).put("done", 0))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }
        }
        col.addView(B2.section(ctx, "مسارك الحالي", Ar.count(all.size, "مسار"), onDark = true))
        if (all.isEmpty()) col.addView(B2.emptyState(ctx, GlyphKind.TARGET, "مفيش مسارات", "المسار = خطوات بالترتيب", "مسار جديد +", onAction = addPath))
        all.forEach { o ->
            val steps = o.optInt("steps", 0)
            val done = o.optInt("done", 0)
            val pct = if (steps > 0) done.toFloat() / steps else 0f
            col.addView(B2.row(ctx, GlyphKind.TARGET, o.optString("title"),
                "خطوة " + Ar.n(done) + " من " + Ar.n(steps), chip = Ar.pct((pct * 100f).toDouble()), chipDark = pct >= 1f).apply {
                isClickable = true
                setOnClickListener {
                    if (done < steps) st.update(o.optString("id")) { it.put("done", done + 1) }
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
                setOnLongClickListener {
                    L.confirm(ctx, "تحذف المسار؟") {
                        st.remove(o.optString("id"))
                        (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                    }
                    true
                }
            })
            val bar = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            bar.addView(B2.progress(ctx, pct, 4))
            col.addView(bar)
        }
        if (all.isNotEmpty()) col.addView(B2.button(ctx, "مسار جديد +", onClick = addPath))
        col.addView(B2.note(ctx, "ضغطة على المسار تخلّص خطوة · التقدّم محسوب من الخطوات"))
        return sc.root
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}
