package com.daftari.app.prayer

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.OrnamentView
import java.io.File

/** اختيار صوت الأذان لكل صلاة من ملفات يضيفها المستخدم (عدة مشايخ، وأذان خاص للفجر). */
class AdhanSettingsFragment : Fragment() {
    private var box: LinearLayout? = null
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) askName(uri)
    }
    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null)); setLineSpacing(0f, 1.3f)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val (sv, col) = com.daftari.app.ui.design.Ui.page(ctx)
        col.addView(com.daftari.app.ui.design.Ui.title(ctx, "أصوات الأذان")); col.addView(OrnamentView(ctx))
        val intro = com.daftari.app.ui.design.Ui.card(ctx)
        intro.addView(com.daftari.app.ui.design.Ui.body(ctx, "أضف ملف أذان (mp3 أو m4a أو ogg) لكل شيخ تحبّ، ثم اختر لكل صلاة الصوت الذي تريده، ولصلاة الفجر اختيار مستقل. التطبيق يضمّن تسجيلين بترخيص مفتوح فقط (مفصّلان أدناه)؛ الملفات التي تضيفها تبقى على جهازك وأنت المسؤول عن حقوقها. عند اختيار «الأذان الافتراضي» يعمل الأذان المضمّن بحسب وضع الصلاة.", 13f))
        col.addView(intro)
        val b = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; box = b; col.addView(b)
        render(); return sv
    }
    private fun render() {
        val ctx = requireContext(); val b = box ?: return; b.removeAllViews()
        b.addView(ScopedPalette.uiButton(ctx, "+ إضافة صوت أذان") { try { picker.launch(arrayOf("audio/*")) } catch (e: Throwable) { CrashGuard.log(e) } })
        val sh = AdhanStore.sheikhs(ctx)
        b.addView(com.daftari.app.ui.design.Ui.heading(ctx, "تسجيلات مضمّنة بترخيص مفتوح").apply { setPadding(0, 16, 0, 6) })
        b.addView(com.daftari.app.ui.design.Ui.muted(ctx, "اسم المؤذن غير مذكور في المصدر إلا حيث ورد. لا نضمّن تسجيلات المشايخ المعروفين لأن حقوقها محفوظة، ويمكنك إضافة ملفاتك أدناه."))
        sh.filter { it.builtin }.forEach { s ->
            val card = com.daftari.app.ui.design.Ui.card(ctx)
            val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            top.addView(tv(s.name, 16f, R.color.scoped_ink_on_surface, true), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(ScopedPalette.uiButton(ctx, "تجربة") { AdhanPlayService.play(ctx, s.path, s.name) }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = 12 } })
            card.addView(top)
            val parts = s.credit.split(" | ")
            card.addView(tv("المؤلف/الرافع: " + parts.getOrElse(0) { "" }, 12f, R.color.scoped_secondary_on_surface))
            card.addView(tv("الترخيص: " + parts.getOrElse(1) { "" } + " (يلزم الإسناد)", 12f, R.color.scoped_secondary_on_surface))
            card.addView(tv("المصدر: " + parts.getOrElse(2) { "" }, 11f, R.color.scoped_secondary_on_surface))
            b.addView(card)
        }
        b.addView(tv("الأصوات التي أضفتها أنت", 17f, R.color.scoped_ink_on_window, true).apply { setPadding(0, 16, 0, 6) })
        if (sh.none { !it.builtin }) b.addView(tv("لا أصوات بعد.", 13f, R.color.scoped_secondary_on_surface))
        sh.filter { !it.builtin }.forEach { s ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
                background = resources.getDrawable(R.drawable.bg_card, null); setPadding(24, 12, 24, 12)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 } }
            row.addView(tv(s.name, 16f, R.color.scoped_ink_on_surface, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(ScopedPalette.uiButton(ctx, "تجربة") { AdhanPlayService.play(ctx, s.path, s.name) }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = 12 } })
            row.addView(ScopedPalette.uiButton(ctx, "حذف") {
                AlertDialog.Builder(ctx).setMessage("حذف «${s.name}»؟").setPositiveButton("حذف") { _, _ -> AdhanStore.remove(ctx, s.id); AdhanScheduler.reschedule(ctx); render() }.setNegativeButton("إلغاء", null).show() }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = 12 } })
            b.addView(row)
        }
        b.addView(ScopedPalette.uiButton(ctx, "إيقاف الصوت") { AdhanPlayService.stop(ctx) })
        b.addView(tv("الاختيار لكل صلاة", 17f, R.color.scoped_ink_on_window, true).apply { setPadding(0, 16, 0, 6) })
        val p = Prefs(ctx)
        for (pr in PrayerEngine.FIVE) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(0, 4, 0, 4) }
            row.addView(tv(pr, 16f, R.color.scoped_ink_on_surface, true), LinearLayout.LayoutParams(0, -2, 1f))
            val cur = p.adhanChoice(pr)
            val label = when (cur) { "default" -> "الأذان الافتراضي"; "silent" -> "بلا صوت"; else -> sh.firstOrNull { it.id == cur }?.name ?: "الأذان الافتراضي" }
            row.addView(ScopedPalette.uiButton(ctx, label) { choose(pr, sh) }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2) })
            b.addView(row)
        }
        b.addView(tv("مستوى الصوت", 17f, R.color.scoped_ink_on_window, true).apply { setPadding(0, 16, 0, 6) })
        b.addView(SeekBar(ctx).apply { max = 100; progress = p.adhanVolume
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) { if (u) p.adhanVolume = v }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            }) })
        b.addView(tv("يسري مستوى الصوت على التشغيل القادم. لضمان سماع الأذان اسمح للتطبيق بالإشعارات واستثنه من توفير البطارية.", 12f, R.color.scoped_secondary_on_surface))

        // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الأذان بيحترم الصامت وعدم الإزعاج افتراضيًا.
        // الشاشة والإشعار بيوصلوا في كل الأحوال؛ الصوت بس هو اللي بيتكتم.
        b.addView(tv("الصوت والصامت", 17f, R.color.scoped_ink_on_window, true).apply { setPadding(0, 18, 0, 6) })
        val ringCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = resources.getDrawable(R.drawable.bg_card, null); setPadding(24, 14, 24, 14)
        }
        val cb = android.widget.CheckBox(ctx).apply {
            text = "الأذان يرن حتى لو الموبايل مكتوم"
            isChecked = AdhanRing.bypassOn(p)
            setTextColor(resources.getColor(R.color.scoped_ink_on_surface, null))
        }
        ringCard.addView(cb)
        ringCard.addView(tv("مقفول افتراضيًا: لو الموبايل على الصامت أو عدم الإزعاج، شاشة الأذان والإشعار بيوصلوا بس الصوت مابيشتغلش. لو فتحت الإعداد ده، التطبيق بيطلب صلاحية عدم الإزعاج ويحاول يرنّ رغم الكتم.", 12f, R.color.scoped_secondary_on_surface))
        cb.setOnCheckedChangeListener { _, on ->
            AdhanRing.setBypass(ctx, on)
            if (on) {
                val applied = AdhanRing.applyChannels(ctx, true)
                if (!applied) {
                    Toast.makeText(ctx, "لسه محتاج صلاحية عدم الإزعاج: الأذان مش هيرن في عدم الإزعاج لحد ما تمنحها", Toast.LENGTH_LONG).show()
                    try { startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                    catch (e: Throwable) { CrashGuard.log(e) }
                }
            } else {
                AdhanRing.applyChannels(ctx, false)
            }
        }
        b.addView(ringCard)
    }
    private fun choose(pr: String, sh: List<Sheikh>) {
        val ctx = requireContext()
        val names = mutableListOf("الأذان الافتراضي", "بلا صوت"); val ids = mutableListOf("default", "silent")
        sh.forEach { names.add(it.name); ids.add(it.id) }
        AlertDialog.Builder(ctx).setTitle("صوت أذان $pr").setItems(names.toTypedArray()) { _, w -> Prefs(ctx).setAdhanChoice(pr, ids[w]); render() }.show()
    }
    private fun askName(uri: Uri) {
        val ctx = requireContext()
        val et = EditText(ctx).apply { hint = "اسم الشيخ أو التسمية" }
        AlertDialog.Builder(ctx).setTitle("اسم هذا الصوت").setView(et).setPositiveButton("حفظ") { _, _ ->
            val name = et.text.toString().trim().ifBlank { "أذان" }
            try {
                val dir = File(ctx.filesDir, "adhan"); dir.mkdirs()
                val out = File(dir, System.currentTimeMillis().toString() + ".aud")
                ctx.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                AdhanStore.add(ctx, name, out.absolutePath); render()
            } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(ctx, "تعذّر نسخ الملف", Toast.LENGTH_SHORT).show() }
        }.setNegativeButton("إلغاء", null).show()
    }
    /** الرجوع من شاشة صلاحية عدم الإزعاج: لو الإعداد مفتوح والصلاحية اتمنحت، نطبّقها على القنوات. */
    override fun onResume() {
        super.onResume()
        try {
            val c = context ?: return
            if (AdhanRing.bypassOn(Prefs(c)) && AdhanRing.hasPolicyAccess(c)) AdhanRing.applyChannels(c, true)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onDestroyView() { box = null; super.onDestroyView() }
}
