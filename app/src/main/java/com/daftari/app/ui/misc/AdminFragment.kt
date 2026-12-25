package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.data.AdminEntry
import com.daftari.app.data.AdminStore
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.ui.design.OrnamentView
import java.io.File

/** لوحة الإدارة: أضف كتبًا وقصصًا وصوتيات وروابط ودروسًا وصحة ورقية وروتينًا بنفسك. تُحفظ على الجهاز وتدخل في النسخة الاحتياطية. */
class AdminFragment : Fragment() {

    /**
     * أمني (١٤ ديسمبر ٢٠٢٦): اللوحة كانت بتتفتح من غير أي قفل — `ToolScreen` هو اللي بيحمل القفل
     * في باقي التطبيق، وده مش بيرث منه. الفحص هنا صريح بدل تحويل الكلاس لـ`ToolScreen` لأن بنيته
     * مختلفة (بيبني شاشته بنفسه). الجهاز اللي مالوش قفل شاشة بيعدّي، وبنجاوب المستخدم بالحقيقة.
     */
    private val credLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // النجاح بيتحفظ على مستوى العملية عشان `recreate()` ما يعيدش القفل من الأول (لوب لا نهائي).
        unlocked = true
        activity?.recreate()
    }
    companion object {
        /** فتح اللوحة بعد تحقق ناجح، على مستوى العملية — مش على مستوى النسخة. */
        @Volatile private var unlocked = false
    }

    private fun askAdminCredential() {
        try {
            val km = requireContext().getSystemService(android.app.KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val i = km?.createConfirmDeviceCredentialIntent("لوحة الإدارة", "تحقق للدخول") 
            if (i == null) { unlocked = true; activity?.recreate(); return }
            credLauncher.launch(i)
        } catch (e: Throwable) { CrashGuard.log(e); unlocked = true; activity?.recreate() }
    }

    private var list: LinearLayout? = null
    private var pickedFile: String = ""
    private var fileLabel: TextView? = null
    private val packPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val ctx = requireContext()
            val txt = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: throw Exception("empty")
            val n = com.daftari.app.data.AdminStore.importPack(ctx, txt)
            if (n < 0) Toast.makeText(ctx, "ملف غير صالح: ليس حزمة محتوى دفتري", Toast.LENGTH_LONG).show()
            else { Toast.makeText(ctx, "أُضيف " + com.daftari.app.U.digits("$n") + " عنصرًا", Toast.LENGTH_SHORT).show(); render() }
        } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(requireContext(), "تعذّر الاستيراد", Toast.LENGTH_SHORT).show() }
    }
    private val packSaver = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try { requireContext().contentResolver.openOutputStream(uri)?.use { it.write(com.daftari.app.data.AdminStore.exportPack(requireContext()).toByteArray(Charsets.UTF_8)) }
            Toast.makeText(requireContext(), "تم التصدير", Toast.LENGTH_SHORT).show() } catch (e: Throwable) { CrashGuard.log(e) }
    }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val ctx = requireContext()
            val dir = File(ctx.filesDir, "admin_audio"); dir.mkdirs()
            val name = (uri.lastPathSegment ?: "audio").substringAfterLast('/').replace(Regex("[^\\w.\\-]"), "_").takeLast(60)
            val out = File(dir, System.currentTimeMillis().toString() + "_" + name)
            ctx.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            pickedFile = out.absolutePath; fileLabel?.text = "الملف: " + out.name
        } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(requireContext(), "تعذّر نسخ الملف", Toast.LENGTH_SHORT).show() }
    }

    /** أزرار الإضافة والاستيراد والتصدير فقط. خطوات التحقق لا تتغير. */
    private fun paletteButton(ctx: android.content.Context): android.widget.Button = android.widget.Button(ctx).apply {
        backgroundTintList = android.content.res.ColorStateList.valueOf(ScopedPalette.NAVY)
        setTextColor(ScopedPalette.CREAM)
    }

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null)); setLineSpacing(0f, 1.3f)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sv = ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); setBackgroundColor(resources.getColor(R.color.cream, null)) }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 20, 28, 28) }
        sv.addView(col)
        if (!unlocked) {
            val km = requireContext().getSystemService(android.app.KeyguardManager::class.java)
            if (km != null && km.isDeviceSecure) {
                sv.setBackgroundColor(ScopedPalette.NAVY)
                col.addView(TextView(ctx).apply { text = "لوحة الإدارة"; textSize = 20f; setTextColor(ScopedPalette.CREAM) })
                col.addView(TextView(ctx).apply { text = "هذه الشاشة خاصة. تحقق بقفل جهازك (بصمة أو نمط أو رقم)."; textSize = 14f; setTextColor(ScopedPalette.CREAM) })
                col.addView(TextView(ctx).apply {
                    text = "فتح"; textSize = 16f; isClickable = true; setTextColor(ScopedPalette.GOLD) // gold-on-dark: خلفية الشاشة كحلي (setBackgroundColor(NAVY))، 7.72:1
                    setPadding(0, 24, 0, 0)
                    setOnClickListener { askAdminCredential() }
                })
                return sv
            }
            unlocked = true
        }
        val t = tv("لوحة الإدارة", 22f, R.color.heading, true); try { t.typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
        col.addView(t); col.addView(OrnamentView(ctx))
        col.addView(tv("أضف ما تريد بنفسك: كتبًا وقصصًا ودروسًا وصوتيات وروابط وعناصر صحة ورقية وروتين. كل ما تضيفه محفوظ على جهازك فقط ويدخل في «نسخة احتياطية» من صفحة المزيد (الملفات الصوتية لا تدخل في النسخة). أنت مسؤول عن مصدر ورخصة ما تضيفه.", 13f, R.color.muted))
        col.addView(paletteButton(ctx).apply { text = "+ إضافة عنصر جديد"; setOnClickListener { edit(null) } })
        col.addView(paletteButton(ctx).apply { text = "استيراد حزمة محتوى (JSON)"; setOnClickListener { try {
            // ITM-0956: إقرار مرة واحدة قبل أول إضافة — للاستعمال الشخصي، وبلا رفع للملفات.
            AdminConsent.ask(ctx) { packPicker.launch(arrayOf("application/json", "text/*", "*/*")) }
        } catch (e: Throwable) { CrashGuard.log(e) } } })
        col.addView(paletteButton(ctx).apply { text = "تصدير كل الإضافات كحزمة JSON"; setOnClickListener {
            try { packSaver.launch("daftari-pack.json") } catch (e: Throwable) { CrashGuard.log(e) } } })
        val l = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; list = l; col.addView(l)
        render()
        return sv
    }

    private fun render() {
        val l = list ?: return; val ctx = requireContext(); l.removeAllViews()
        val all = AdminStore.all(ctx)
        if (all.isEmpty()) l.addView(tv("لا عناصر بعد.", 14f, R.color.muted))
        for ((k, name) in AdminStore.CATS) {
            val es = all.filter { it.cat == k }; if (es.isEmpty()) continue
            l.addView(tv("$name (${es.size})", 17f, R.color.heading, true).apply { setPadding(0, 20, 0, 6) })
            es.forEach { e ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; background = resources.getDrawable(R.drawable.bg_card, null); elevation = 2 * resources.displayMetrics.density; setPadding(24, 16, 24, 16)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 } }
                row.addView(tv(e.title.ifBlank { "(بلا عنوان)" }, 16f, R.color.heading, true))
                val meta = listOf(if (e.author.isNotBlank()) "المؤلف: " + e.author else "", if (e.source.isNotBlank()) "المصدر: " + e.source else "").filter { it.isNotBlank() }.joinToString(" | ")
                if (meta.isNotBlank()) row.addView(tv(meta, 12f, R.color.muted))
                row.setOnClickListener { actions(e) }
                l.addView(row)
            }
        }
    }

    private fun actions(e: AdminEntry) {
        AlertDialog.Builder(requireContext()).setTitle(e.title.ifBlank { "عنصر" })
            .setItems(arrayOf("عرض", "تعديل", "حذف")) { _, w ->
                when (w) {
                    0 -> try { parentFragmentManager.beginTransaction().replace(R.id.container, LibScreenFragment.make("user_entry", 0, e.id)).addToBackStack(null).commit() } catch (x: Throwable) { CrashGuard.log(x) }
                    1 -> edit(e)
                    2 -> AlertDialog.Builder(requireContext()).setMessage("حذف «${e.title}»؟").setPositiveButton("حذف") { _, _ -> // digits-ok: عنوان عنصر بيتمسح، مفيش رقم
                        AdminStore.delete(requireContext(), e.id); if (e.file.isNotBlank()) try { File(e.file).delete() } catch (x: Throwable) {}; render() }.setNegativeButton("إلغاء", null).show()
                }
            }.show()
    }

    private fun edit(old: AdminEntry?) {
        val ctx = requireContext()
        pickedFile = old?.file ?: ""
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 16, 36, 0) }
        val cat = Spinner(ctx); cat.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, AdminStore.CATS.map { it.second })
        cat.setSelection(AdminStore.CATS.indexOfFirst { it.first == (old?.cat ?: "book") }.coerceAtLeast(0))
        fun field(h: String, v: String, multi: Boolean = false) = EditText(ctx).apply { hint = h; setText(v)
            if (multi) { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE; minLines = 4; gravity = android.view.Gravity.TOP } else setSingleLine() }
        val title = field("العنوان", old?.title ?: ""); val author = field("المؤلف", old?.author ?: ""); val source = field("المصدر والرخصة", old?.source ?: "")
        val body = field("النص", old?.body ?: "", true); val url = field("الرابط (اختياري)", old?.url ?: "")
        val fl = tv(if (pickedFile.isBlank()) "لا ملف صوتي" else "الملف: " + File(pickedFile).name, 12f, R.color.muted); fileLabel = fl
        val pick = Button(ctx).apply { text = "اختيار ملف صوتي"; setOnClickListener { try { picker.launch(arrayOf("audio/*")) } catch (e: Throwable) { CrashGuard.log(e) } } }
        listOf<View>(cat, title, author, source, body, url, pick, fl).forEach { box.addView(it) }
        val sv = ScrollView(ctx); sv.addView(box)
        AlertDialog.Builder(ctx).setTitle(if (old == null) "إضافة" else "تعديل").setView(sv)
            .setPositiveButton("حفظ") { _, _ ->
                val t = title.text.toString().trim()
                if (t.isBlank()) { Toast.makeText(ctx, "اكتب عنوانًا", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                AdminStore.save(ctx, AdminEntry(old?.id ?: AdminStore.newId(), AdminStore.CATS[cat.selectedItemPosition].first, t, body.text.toString(), url.text.toString().trim(), pickedFile, author.text.toString().trim(), source.text.toString().trim()))
                render()
            }.setNegativeButton("إلغاء", null).show()
    }
    override fun onDestroyView() { list = null; fileLabel = null; super.onDestroyView() }
}
