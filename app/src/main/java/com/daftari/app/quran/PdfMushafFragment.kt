package com.daftari.app.quran

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.OrnamentView
import com.daftari.app.ui.design.Ui
import java.util.concurrent.Executors

/**
 * «المصحف من ملف PDF»: المستخدم يختار بنفسه ملف PDF من جهازه (مثل مصحف التجويد الذي يملكه).
 * لا ننسخ الملف ولا نرفعه ولا نضمّن شيئًا منه: يُقرأ في مكانه عبر PdfRenderer الخاص بأندرويد.
 */
class PdfMushafFragment : Fragment() {
    private lateinit var prefs: Prefs
    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null
    private var rv: RecyclerView? = null
    private var titleTv: TextView? = null
    private var host: FrameLayout? = null
    private val exec = Executors.newSingleThreadExecutor()
    private val cache = object : android.util.LruCache<Int, Bitmap>(4) {}
    @Volatile private var alive = true
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            try { requireContext().contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Throwable) { CrashGuard.log(e) }
            prefs.pdfUri = uri.toString(); prefs.pdfPage = 0
            render()
        } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(requireContext(), "تعذّر اختيار الملف، أعد المحاولة.", Toast.LENGTH_LONG).show() }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext(); prefs = Prefs(ctx)
        val fr = FrameLayout(ctx).apply { setBackgroundColor(resources.getColor(R.color.cream, null)) }
        host = fr; render(); return fr
    }

    private fun closeDoc() { try { renderer?.close() } catch (e: Throwable) {}; try { pfd?.close() } catch (e: Throwable) {}; renderer = null; pfd = null; cache.evictAll() }

    private fun render() {
        val h = host ?: return; h.removeAllViews(); closeDoc()
        val ctx = requireContext()
        val uriStr = prefs.pdfUri
        if (uriStr.isBlank()) { h.addView(intro(null)); return }
        try {
            val d = ctx.contentResolver.openFileDescriptor(Uri.parse(uriStr), "r") ?: throw IllegalStateException("no fd")
            pfd = d; renderer = PdfRenderer(d)
        } catch (e: Throwable) {
            CrashGuard.log(e); closeDoc()
            h.addView(intro("تعذّر فتح الملف المحفوظ (ربما نُقل أو حُذف أو ليس PDF سليمًا). اختر الملف من جديد.")); return
        }
        val n = renderer?.pageCount ?: 0
        if (n <= 0) { closeDoc(); h.addView(intro("الملف لا يحتوي صفحات.")); return }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val t = TextView(ctx).apply { textSize = 15f; gravity = Gravity.CENTER; setTextColor(resources.getColor(R.color.heading, null)); setPadding(0, 10, 0, 4)
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        titleTv = t; col.addView(t)
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(6, 4, 6, 6) }
        // الحشو 26 -> 12 زي MushafFragment: 68dp لكل زرار قبل اي كلمة.
        fun chip(l: String, f: () -> Unit) = TextView(ctx).apply { text = l; textSize = 13f; setTextColor(resources.getColor(R.color.heading, null)); setPadding(12, 12, 12, 12)
            background = resources.getDrawable(R.drawable.bg_chip, null); isClickable = true
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = 8; marginEnd = 8 }; setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e) } } }
        bar.addView(chip("اذهب لصفحة") { goTo(n) })
        bar.addView(chip(if (prefs.pdfNight) "الوضع: ليلي" else "الوضع: نهاري") { prefs.pdfNight = !prefs.pdfNight; render() })
        bar.addView(chip("اختيار ملف آخر") { picker.launch(arrayOf("application/pdf")) })
        // نفس شكل شريط المصحف النصي: الشريط في HorizontalScrollView عشان اي
        // زرار يتضاف بعدين ما يتقصش في صمت.
        val barScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false; addView(bar)
        }
        col.addView(barScroll)
        val list = RecyclerView(ctx).apply { layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false); setHasFixedSize(true) }
        PagerSnapHelper().attachToRecyclerView(list); rv = list
        list.adapter = PdfAdapter(n)
        col.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        h.addView(col, FrameLayout.LayoutParams(-1, -1))
        val start = prefs.pdfPage.coerceIn(0, n - 1); list.scrollToPosition(start); show(start, n)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(r: RecyclerView, st: Int) {
                if (st == RecyclerView.SCROLL_STATE_IDLE) { val p = (r.layoutManager as LinearLayoutManager).findFirstCompletelyVisibleItemPosition(); if (p >= 0) show(p, n) }
            }
        })
    }

    private fun show(p: Int, n: Int) { prefs.pdfPage = p; titleTv?.text = "صفحة " + U.digits("${p + 1}") + " من " + U.digits("$n") }
    private fun goTo(n: Int) {
        val et = EditText(requireContext()).apply { hint = "رقم الصفحة من 1 إلى $n"; inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(requireContext()).setTitle("اذهب لصفحة").setView(et).setPositiveButton("اذهب") { _, _ ->
            val x = et.text.toString().trim().toIntOrNull()
            if (x == null || x !in 1..n) Toast.makeText(requireContext(), "اكتب رقمًا من " + com.daftari.app.U.digits("1") + " إلى " + com.daftari.app.U.digits("$n"), Toast.LENGTH_SHORT).show() else { rv?.scrollToPosition(x - 1); show(x - 1, n) }
        }.setNegativeButton("إلغاء", null).show()
    }

    /** شاشة الشرح واختيار الملف */
    private fun intro(error: String?): View {
        val ctx = requireContext()
        val (sv, col) = Ui.page(ctx)
        col.addView(Ui.title(ctx, "المصحف من ملف PDF")); col.addView(OrnamentView(ctx))
        if (error != null) { val e = Ui.card(ctx, true); e.addView(Ui.body(ctx, error, 14f)); col.addView(e) }
        val c1 = Ui.card(ctx, true)
        c1.addView(Ui.body(ctx, "عندك مصحف بصيغة PDF (مثل مصحف التجويد الملوّن)؟ اقرأه هنا صفحة صفحة بنفس شكله، من غير ما ينتقل الملف خارج هاتفك.", 15f))
        c1.addView(Ui.button(ctx, "اختر ملف المصحف من جهازك") { picker.launch(arrayOf("application/pdf")) })
        col.addView(c1)
        val c2 = Ui.card(ctx); c2.addView(Ui.heading(ctx, "الخطوات"))
        c2.addView(Ui.body(ctx,
            "1. نزّل ملف المصحف (PDF) إلى هاتفك من مصدر يسمح بتحميله، فيحفظه المتصفح في «التنزيلات».\n" +
            "2. اضغط «اختر ملف المصحف من جهازك».\n" +
            "3. من النافذة التي تظهر اذهب إلى «التنزيلات» (أو مكان الملف) واختر الملف.\n" +
            "4. يُفتح المصحف: مرّر يمينًا ويسارًا بين الصفحات، «اذهب لصفحة» للقفز، والوضع الليلي يقلب الألوان لراحة العين.\n" +
            "5. يتذكر التطبيق آخر صفحة وصلت إليها.", 14f))
        col.addView(c2)
        val c3 = Ui.card(ctx); c3.addView(Ui.heading(ctx, "ملاحظات صريحة"))
        c3.addView(Ui.body(ctx,
            "• التطبيق لا يحتوي أي صفحة من هذا المصحف ولا يرفع ملفك لأي مكان: أنت من يختاره، ويُقرأ في مكانه على جهازك.\n" +
            "• الملفات الكبيرة (مئات الميجابايت) قد تُفتح ببطء أول مرة. التطبيق يعرض صفحة واحدة في كل مرة ليبقى خفيفًا.\n" +
            "• لو نقلت الملف أو حذفته سيطلب منك اختياره من جديد.\n", 13f))
        col.addView(c3)
        return sv
    }

    private inner class PdfAdapter(val n: Int) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = n
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val iv = ImageView(p.context).apply { layoutParams = RecyclerView.LayoutParams(-1, -1); scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(8, 8, 8, 8); contentDescription = "صفحة المصحف" }
            return object : RecyclerView.ViewHolder(iv) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
            val iv = h.itemView as ImageView
            iv.setBackgroundColor(if (prefs.pdfNight) Color.BLACK else Color.WHITE)
            iv.colorFilter = if (prefs.pdfNight) ColorMatrixColorFilter(ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))) else null
            val c = cache.get(pos)
            if (c != null) { iv.setImageBitmap(c); return }
            iv.setImageBitmap(null); iv.tag = pos
            val wpx = (iv.resources.displayMetrics.widthPixels).coerceAtMost(1400)
            exec.execute {
                val bmp: Bitmap? = try {
                    synchronized(this@PdfMushafFragment) {
                        val r = renderer ?: return@execute
                        val pg = r.openPage(pos)
                        try {
                            val hpx = (wpx.toFloat() * pg.height / pg.width).toInt().coerceAtLeast(1)
                            val b = Bitmap.createBitmap(wpx, hpx, Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE)
                            pg.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b
                        } finally { pg.close() }
                    }
                } catch (e: Throwable) { CrashGuard.log(e); null }
                if (alive) iv.post { if (iv.tag == pos && alive) { if (bmp != null) { cache.put(pos, bmp); iv.setImageBitmap(bmp) } } }
            }
        }
    }
    override fun onDestroyView() { alive = false; rv?.adapter = null; rv = null; titleTv = null; host = null; synchronized(this) { closeDoc() }; super.onDestroyView() }
}
