package com.daftari.app.build.blk6

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.money.M
import com.daftari.app.tools.T
import com.daftari.app.ui.design.StateView
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * MONEY-24: مكتبة النماذج والوثائق (إقرار دين · وكالة · وقف · وصية).
 *
 * الشاشة: اختيار النموذج ← تعبئة الحقول ← معاينة ← تصدير PDF ← حفظ نسخة.
 * الحقول المطلوبة معلّمة بـ`*`، وغير المطلوبة مكتوب جنبها «اختياري» بالنص مش بلون بس.
 * الورقة بتحمل حالتها (مسودة/معتمد) واسم المراجع، وده اللي MONEY-24 طلبه صريح.
 */
class DocsLibrary : Fragment() {

    private lateinit var col: LinearLayout

    private var selected: DocTemplate? = null
    private val values = HashMap<String, String>()
    private var approved = false
    private var reviewer = ""
    private var place = ""
    private var date = ""
    private var preview = false
    private var problems: List<String> = emptyList()
    private var lastPdf: File? = null
    private var storeError: String? = null

    private fun store() = M.store(requireContext(), "docs")

    override fun onCreateView(i: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مكتبة النماذج والوثائق", "إقرار دين · وكالة · وقف · وصية")
        col = c0
        date = B6.today(c)
        render()
        return sv
    }

    // ── الرسم ────────────────────────────────────────────────────────────────────────────
    private fun render() {
        if (!isAdded) return
        val c = requireContext()
        col.removeAllViews()
        storeError?.let { msg ->
            StateView.show(
                c, col, StateView.Kind.ERROR, "تعذّر فتح النسخ المحفوظة", msg,
                "حاول تاني" to { storeError = null; render() }
            )
        }
        val t = selected
        if (t == null) {
            templatesList(c)
            savedList(c)
        } else {
            form(c, t)
        }
    }

    private fun templatesList(c: Context) {
        val card = B4.card(c, col)
        B4.cardHead(c, card, "النماذج", "أربع ورقات، كل واحدة بحقولها", "▤")
        Docs.all.forEach { t ->
            B4.hr(c, card, 4, 4)
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)) }
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(B4.text(c, t.title, 15f, B4.ink(c), bold = true))
            texts.addView(B4.text(c, t.summary, 11.5f, B4.muted(c)))
            val fields = B6.join(
                B6.num(c, t.fields.count { it.required }) + " حقل مطلوب",
                B6.num(c, t.fields.count { !it.required }) + " اختياري"
            )
            texts.addView(B4.text(c, fields, 11f, B4.muted(c)))
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "افتح", 12.5f, B4.blue(c), bold = true))
            row.isClickable = true
            row.setOnClickListener { openTemplate(t) }
            card.addView(row)
        }
        B4.footer(c, col, Docs.NOTE)
    }

    private fun openTemplate(t: DocTemplate) {
        selected = t
        values.clear()
        approved = false
        reviewer = ""
        place = ""
        date = B6.today(requireContext())
        preview = false
        problems = emptyList()
        lastPdf = null
        render()
    }

    private fun form(c: Context, t: DocTemplate) {
        val head = B4.card(c, col)
        val row = B4.hrow(c)
        val back = B4.text(c, "→ رجوع", 12.5f, B4.blue(c), bold = true).apply {
            setPadding(0, B4.dp(c, 4), B4.dp(c, 10), B4.dp(c, 4)); isClickable = true
            setOnClickListener { selected = null; render() }
        }
        row.addView(back)
        row.addView(B4.text(c, t.title, 17f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(row)
        head.addView(B4.text(c, Docs.legend(), 10.5f, B4.muted(c)))

        // الحقول
        t.fields.forEach { f ->
            B4.hr(c, head, 5, 5)
            val label = B4.text(c, Docs.fieldLabel(f), 12f, if (f.required) B4.ink(c) else B4.muted(c), bold = f.required)
            head.addView(label)
            val e = EditText(c).apply {
                setText(values[f.key] ?: "")
                textSize = 14f
                hint = if (f.hint.isBlank()) f.label else f.hint
                setTextColor(B4.ink(c))
                setHintTextColor(B4.muted(c))
                if (f.numeric) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                else if (f.multiline) { minLines = 3; gravity = Gravity.START or Gravity.TOP }
                setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 6))
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun afterTextChanged(s: android.text.Editable?) { values[f.key] = s?.toString() ?: "" }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                })
            }
            if (problems.contains(f.label)) {
                e.setBackgroundColor(0x14C0392B)
            }
            head.addView(e, LinearLayout.LayoutParams(-1, -2))
        }

        // الحالة والمراجع
        B4.hr(c, head, 8, 4)
        head.addView(B4.text(c, "حالة الورقة", 12f, B4.ink(c), bold = true))
        val seg = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 2)) }
        listOf("مسودة" to false, "معتمد" to true).forEach { (label, value) ->
            val on = approved == value
            seg.addView(B4.text(c, label, 12.5f, if (on) B4.fgOn(c, B4.blue(c), B4.cream(c)) else B4.muted(c), bold = on).apply {
                gravity = Gravity.CENTER
                background = if (on) B4.rounded(c, B4.blue(c), 14) else B4.rounded(c, B4.soft(c), 14)
                setPadding(B4.dp(c, 16), B4.dp(c, 7), B4.dp(c, 16), B4.dp(c, 7))
                isClickable = true
                setOnClickListener { approved = value; render() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 8) })
        }
        head.addView(seg)
        if (approved) {
            head.addView(B4.text(c, "اسم المراجع *", 12f, B4.ink(c), bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            head.addView(editText(c, reviewer, "اللي راجع الورقة واعتمدها") { reviewer = it })
        } else {
            head.addView(B4.text(c, "المسودة مش محتاجة مراجع. لما تحوّلها لمعتمد هيطلب اسم المراجع.", 10.5f, B4.muted(c))
                .apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        }
        head.addView(B4.text(c, "مكان التحرير (اختياري)", 12f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        head.addView(editText(c, place, "المدينة") { place = it })
        head.addView(B4.text(c, "تاريخ التحرير *", 12f, B4.ink(c), bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        head.addView(editText(c, date, "مثال: 2026-12-23") { date = it })

        if (problems.isNotEmpty()) {
            val card = B4.card(c, col)
            B4.cardHead(c, card, "ناقص قبل ما تكمّل", "الحقول دي مطلوبة", "!")
            problems.forEach { p -> B4.row(c, card, p, "", B4.text(c, "ناقص", 12f, B4.bad(c), bold = true)) }
        }

        val actions = B4.card(c, col)
        actions.addView(B4.button(c, "معاينة") { preview = true; render() })
        actions.addView(B4.button(c, "تصدير PDF") { validateThen { exportPdf(c, t) } })
        actions.addView(B4.button(c, "حفظ نسخة", filled = false) { validateThen { saveCopy(t) } })
        if (lastPdf != null) {
            actions.addView(B4.text(c, "آخر ملف: " + (lastPdf?.name ?: ""), 11f, B4.muted(c))
                .apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            actions.addView(B4.button(c, "فتح الملف", filled = false) { openPdf(lastPdf) })
        }

        if (preview) previewCard(c, t)
    }

    private fun editText(c: Context, initial: String, hintText: String, onChange: (String) -> Unit): EditText =
        EditText(c).apply {
            setText(initial)
            textSize = 14f
            hint = hintText
            setTextColor(B4.ink(c))
            setHintTextColor(B4.muted(c))
            setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 6))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) { onChange(s?.toString() ?: "") }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            })
        }


    private fun confirm(msg: String, ok: () -> Unit) {
        try {
            com.daftari.app.ui.design.Dlg.build(requireContext()).setMessage(msg)
                .setPositiveButton("نعم") { _, _ -> ok() }
                .setNegativeButton("لا", null).show()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun meta() = DocMeta(approved, reviewer.trim(), date.trim(), place.trim())

    private fun previewCard(c: Context, t: DocTemplate) {
        val card = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, card, "معاينة", "اللي هيطلع في الـPDF بالحرف", "◉")
        val paper = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, 0xFFFFFFFF.toInt(), 10, B4.line(c))
            setPadding(B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        paper.addView(B4.text(c, t.title, 16f, B4.ink(c), bold = true, amiri = true).apply { gravity = Gravity.CENTER })
        Docs.lines(t, values, meta()).forEach { (k, v) ->
            val r = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, B4.dp(c, 5), 0, 0) }
            r.addView(B4.text(c, k, 10.5f, B4.muted(c), bold = true))
            r.addView(B4.text(c, v, 13f, B4.ink(c), amiri = true))
            paper.addView(r)
        }
        if (t.clauses.isNotEmpty()) {
            paper.addView(B4.text(c, "البنود", 10.5f, B4.muted(c), bold = true).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
            t.clauses.forEachIndexed { i, clause ->
                paper.addView(B4.text(c, B6.num(c, i + 1) + ". " + clause, 12.5f, B4.ink(c), amiri = true)
                    .apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            }
        }
        paper.addView(B4.text(c, t.signatures, 12.5f, B4.ink(c), amiri = true).apply { setPadding(0, B4.dp(c, 14), 0, 0) })
        paper.addView(B4.text(c, Docs.NOTE, 10f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        card.addView(paper)
    }

    // ── الأفعال ──────────────────────────────────────────────────────────────────────────
    private fun validateThen(block: () -> Unit) {
        val t = selected ?: return
        val missing = Docs.missingFor(t, values, meta())
        problems = missing
        if (missing.isEmpty()) {
            render()
            block()
        } else {
            render()
            T.toast(requireContext(), "ناقص: " + missing.joinToString("، "))
        }
    }

    private fun exportPdf(c: Context, t: DocTemplate) {
        try {
            val dir = File(c.cacheDir, "shares").apply { mkdirs() }
            val f = File(dir, "doc-" + t.id + "-" + System.currentTimeMillis() + ".pdf")
            FileOutputStream(f).use { out ->
                DocPdf.export(
                    c, out, t.title,
                    Docs.lines(t, values, meta()),
                    t.clauses, t.signatures,
                    "نموذج من دفتري · " + meta().statusLabel + " · " + date.trim()
                )
            }
            lastPdf = f
            render()
            sharePdf(f, t.title)
        } catch (e: Throwable) {
            CrashGuard.log(e)
            T.toast(c, "تعذّر إنشاء الملف: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    private fun sharePdf(f: File, title: String) {
        try {
            val ctx = requireContext()
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = android.content.Intent.createChooser(send, title)
            chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(chooser)
        } catch (e: Throwable) { CrashGuard.log(e); T.toast(requireContext(), "تعذّرت المشاركة") }
    }

    private fun openPdf(f: File?) {
        if (f == null || !f.exists()) { T.toast(requireContext(), "الملف مش موجود، صدّره تاني"); return }
        try {
            val ctx = requireContext()
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val view = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            view.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(view)
        } catch (e: Throwable) { CrashGuard.log(e); T.toast(requireContext(), "مفيش تطبيق بيفتح PDF") }
    }

    private fun saveCopy(t: DocTemplate) {
        try {
            val o = JSONObject()
            o.put("template", t.id)
            o.put("title", t.title)
            val v = JSONObject()
            values.forEach { (k, value) -> v.put(k, value) }
            o.put("values", v.toString())
            o.put("approved", approved)
            o.put("reviewer", reviewer.trim())
            o.put("place", place.trim())
            o.put("date", date.trim())
            o.put("savedAt", System.currentTimeMillis())
            store().add(o)
            T.toast(requireContext(), "اتحفظت نسخة")
            render()
        } catch (e: Throwable) {
            CrashGuard.log(e)
            T.toast(requireContext(), "تعذّر الحفظ: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    private fun savedList(c: Context) {
        val items = try {
            store().list()
        } catch (e: Throwable) {
            storeError = e.message ?: e.javaClass.simpleName
            return
        }
        if (items.isEmpty()) {
            StateView.show(
                c, col, StateView.Kind.EMPTY, "لسه مفيش نسخ محفوظة",
                "أي ورقة تحفظها هتظهر هنا، وتقدر تفتحها وتعدّلها وتصدّرها تاني."
            )
            return
        }
        val card = B4.card(c, col)
        B4.cardHead(c, card, "النسخ المحفوظة", B6.num(c, items.size) + " ورقة", "▦")
        items.sortedByDescending { it.optLong("savedAt") }.forEach { o ->
            B4.hr(c, card, 4, 4)
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(B4.text(c, o.optString("title", "ورقة"), 14f, B4.ink(c), bold = true))
            val isApproved = o.optBoolean("approved", false)
            val sub = B6.join(
                if (isApproved) "معتمد" else "مسودة",
                o.optString("date", ""),
                if (isApproved) o.optString("reviewer", "") else ""
            )
            texts.addView(B4.text(c, sub, 11f, if (isApproved) B4.ok(c) else B4.muted(c)))
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "افتح", 12.5f, B4.blue(c), bold = true))
            row.isClickable = true
            row.setOnClickListener { loadSaved(o) }
            card.addView(row)
            val actions = B4.hrow(c)
            actions.addView(B4.button(c, "تصدير", filled = false) { exportSaved(o) }, LinearLayout.LayoutParams(0, -2, 1f))
            actions.addView(B4.button(c, "حذف", filled = false) {
                confirm("حذف النسخة «" + o.optString("title") + "»؟") {
                    try { store().remove(o.optString("id")) } catch (e: Throwable) { CrashGuard.log(e) }
                    render()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 8) })
            card.addView(actions)
        }
    }

    private fun loadSaved(o: JSONObject) {
        val t = Docs.byId(o.optString("template")) ?: return
        selected = t
        values.clear()
        runCatching {
            val v = JSONObject(o.optString("values", "{}"))
            v.keys().forEach { k -> values[k] = v.optString(k) }
        }
        approved = o.optBoolean("approved", false)
        reviewer = o.optString("reviewer", "")
        place = o.optString("place", "")
        date = o.optString("date", B6.today(requireContext()))
        preview = true
        problems = emptyList()
        lastPdf = null
        render()
    }

    private fun exportSaved(o: JSONObject) {
        val t = Docs.byId(o.optString("template")) ?: return
        selected = t
        values.clear()
        runCatching {
            val v = JSONObject(o.optString("values", "{}"))
            v.keys().forEach { k -> values[k] = v.optString(k) }
        }
        approved = o.optBoolean("approved", false)
        reviewer = o.optString("reviewer", "")
        place = o.optString("place", "")
        date = o.optString("date", B6.today(requireContext()))
        exportPdf(requireContext(), t)
    }
}
