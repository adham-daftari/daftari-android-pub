package com.daftari.app.quran

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.OrnamentView
import com.daftari.app.ui.design.Ui

/** إعدادات «ختمة عند فتح القفل»: تشغيل، تقدّم، عدد الختمات، بدء من موضع، وخطوات صريحة. */
class KhatmaFragment : Fragment() {
    private val paletteActions = mutableListOf<(Boolean) -> Unit>()

    private fun paletteButton(ctx: android.content.Context, label: String, action: () -> Unit) =
        Ui.button(ctx, label, action).apply {
            val original = background
            val originalText = textColors
            val scoped = original.constantState?.newDrawable(resources)?.mutate() as? android.graphics.drawable.GradientDrawable
            scoped?.apply {
                colors = intArrayOf(ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.NAVY)
                setStroke((resources.displayMetrics.density + 0.5f).toInt(), ScopedPalette.GOLD)
            }
            paletteActions.add { on ->
                background = if (on && scoped != null) scoped else original
                if (on) setTextColor(ScopedPalette.CREAM) else setTextColor(originalText)
            }
        }

    private var prog: android.widget.TextView? = null
    private var warn: android.widget.TextView? = null
    private var ov: android.widget.TextView? = null
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext(); val p = Prefs(ctx)
        paletteActions.clear()
        val (sv, col) = Ui.page(ctx)
        col.addView(Ui.title(ctx, "ختمة عند فتح القفل")); col.addView(Ui.star(ctx))
        val c1 = Ui.card(ctx, true)
        c1.addView(Ui.body(ctx, "كل مرة تفتح فيها قفل الهاتف تظهر آية جديدة بالترتيب في وسط الشاشة بخط كبير (أو إشعار لو لم تمنح إذن العرض فوق التطبيقات): من الفاتحة إلى الناس، ثم تبدأ ختمة جديدة. التقدم محفوظ ويبقى بعد إعادة التشغيل.", 14f))
        c1.addView(Ui.check(ctx, "فعّل الختمة عند فتح القفل", p.khatmaOn) { on ->
            p.khatmaOn = on
            if (on) { if (!Khatma.start(ctx)) Toast.makeText(ctx, "تعذّر تشغيل الخدمة الآن. افتح التطبيق مرة أخرى وجرّب", Toast.LENGTH_LONG).show() } else Khatma.stop(ctx)
            refresh()
        })
        col.addView(c1)
        val cc = Ui.card(ctx); cc.addView(Ui.heading(ctx, "بطاقة الآية في وسط الشاشة"))
        cc.addView(Ui.check(ctx, "اعرض الآية كبطاقة كبيرة عند فتح القفل", p.khatmaCard) { p.khatmaCard = it; refresh() })
        ov = Ui.body(ctx, "", 14f); cc.addView(ov)
        cc.addView(paletteButton(ctx, "خطوات تفعيل «العرض فوق التطبيقات»") { overlayHelp() })
        cc.addView(paletteButton(ctx, "مدة ظهور البطاقة: " + U.digits("${p.khatmaSecs}") + " ثوانٍ (اضغط للتغيير)") { secs() })
        col.addView(cc)
        val c2 = Ui.card(ctx); c2.addView(Ui.heading(ctx, "تقدّمك"))
        prog = Ui.body(ctx, "", 15f); c2.addView(prog)
        warn = Ui.muted(ctx, ""); c2.addView(warn)
        c2.addView(paletteButton(ctx, "اعرض الآية التالية الآن (تجربة بلا تقديم)") {
            Khatma.onUnlock(ctx, advance = false); Toast.makeText(ctx, "عُرضت الآية التالية للتجربة، ولم يتقدّم الورد", Toast.LENGTH_SHORT).show() })
        c2.addView(paletteButton(ctx, "ابدأ من سورة وآية أحددها") { pick() })
        c2.addView(paletteButton(ctx, "صفّر التقدم (ابدأ من الفاتحة)") {
            AlertDialog.Builder(ctx).setMessage("تبدأ من الفاتحة، الآية 1، ويُصفَّر عدد الختمات. هل أنت متأكد؟").setPositiveButton("نعم") { _, _ ->
                p.khatmaSura = 1; p.khatmaAyah = 1; p.khatmaCount = 0; p.khatmaShown = 0; refresh() }.setNegativeButton("لا", null).show() })
        col.addView(c2)
        val c3 = Ui.card(ctx); c3.addView(Ui.heading(ctx, "كيف يعمل، بصراحة"))
        c3.addView(Ui.body(ctx,
            "• لا يوجد في أندرويد إشعار فتح القفل بدون خدمة شغّالة: التطبيق يشغّل خدمة صغيرة (إشعارها دائم وهادئ) تسمع حدث «فتح القفل».\n" +
            "• الأذونات: «العرض فوق التطبيقات» (اختياري، تمنحه أنت يدويًا من الإعدادات، وبدونه تصلك الآية كإشعار) والإشعارات. لا نستعمل «إمكانية الوصول» ولا أي إذن آخر خطر. أندرويد 10 فما فوق يمنع فتح شاشة من الخلفية، لذلك هذا هو الطريق العملي الوحيد.\n• التطبيق لا يعرض شيئًا فوق تطبيقات أخرى إلا هذه البطاقة، وتغلق باللمس أو تلقائيًا.\n" +
            "• بعض الهواتف (شاومي، أوبو، فيفو، سامسونج، هواوي) توقف الخدمات في الخلفية لتوفير البطارية. إذا توقفت الآيات: الإعدادات ← التطبيقات ← دفتري ← البطارية ← «غير مقيَّد» (أو «السماح بالتشغيل في الخلفية»)، وفعّل «التشغيل التلقائي» إن وُجد.\n" +
            "• لو أغلقت التطبيق بالسحب من الشاشة وأوقفه الهاتف، يعود عمله عند أول فتح للتطبيق أو إعادة التشغيل.\n" +
            "• هذه الميزة لم تُجرَّب على جهاز حقيقي : المنطق (الترتيب، الانتقال بين السور، إكمال الختمة، الحفظ) مُختبَر آليًا، لكن ظهور الإشعار عند فتح القفل على هاتفك يحتاج تجربة على جهاز فعلي.", 13f))
        col.addView(c3)
        refresh(); return sv
    }
    private fun refresh() {
        val ctx = context ?: return; val p = Prefs(ctx)
        paletteActions.forEach { it(p.khatmaOn && p.khatmaCard) }
        val s = p.khatmaSura; val a = p.khatmaAyah
        val idx = Khatma.indexOf(s, a) - 1
        prog?.text = "الآية التالية: سورة " + QuranDb.SURA_NAMES[s - 1] + " آية " + U.digits("$a") + "\n" +
            "المقروء: " + U.digits("$idx") + " من " + U.digits("${Khatma.TOTAL}") + " آية\n" +
            "الختمات المكتملة: " + U.digits("${p.khatmaCount}") + " • الآيات التي ظهرت: " + U.digits("${p.khatmaShown}")
        val notif = android.os.Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ov?.text = if (!p.khatmaCard) "البطاقة متوقفة: ستصلك الآية كإشعار عادي."
            else if (AyahCard.canOverlay(ctx)) "إذن «العرض فوق التطبيقات» مفعّل: ستظهر البطاقة في وسط الشاشة عند فتح القفل."
            else "إذن «العرض فوق التطبيقات» غير مفعّل بعد: حتى تفعّله ستصلك الآية كإشعار بملء الشاشة إن سمح الهاتف، وإلا كإشعار عادي."
        warn?.text = if (!notif) "إذن الإشعارات غير مفعّل: فعّله من إعدادات الهاتف حتى تظهر الآيات." else if (p.khatmaOn) "الورد مفعّل." else "الورد غير مفعّل."
    }
    override fun onResume() { super.onResume(); refresh() }
    private fun overlayHelp() {
        val ctx = requireContext()
        AlertDialog.Builder(ctx).setTitle("تفعيل العرض فوق التطبيقات").setMessage(
            "1. اضغط «فتح الإعدادات» أدناه.\n2. ستجد قائمة التطبيقات، اختر «دفتري».\n3. فعّل «السماح بالعرض فوق التطبيقات الأخرى».\n4. ارجع إلى التطبيق، وسيتغير السطر أعلاه إلى «مفعّل».\n\n" +
            "لو ظهر الإذن رماديًا أو لم تجد الصفحة: الإعدادات ← التطبيقات ← دفتري ← (متقدم) ← العرض فوق التطبيقات. وبعض الهواتف تسميه «النوافذ المنبثقة» أو «الظهور في الأعلى».\n" +
            "لو قال أندرويد «إعدادات مقيّدة» لأن التطبيق مثبّت من ملف: افتح معلومات التطبيق ← القائمة ⋮ ← «السماح بالإعدادات المقيّدة» ثم أعد الخطوات.")
            .setPositiveButton("فتح الإعدادات") { _, _ ->
                try { startActivity(AyahCard.overlaySettingsIntent(ctx)) } catch (e: Throwable) {
                    CrashGuard.log(e); try { startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (e2: Throwable) { CrashGuard.log(e2) } } }
            .setNegativeButton("لاحقًا", null).show()
    }
    private fun secs() {
        val ctx = requireContext(); val p = Prefs(ctx); val opts = intArrayOf(4, 6, 8, 12, 20)
        AlertDialog.Builder(ctx).setTitle("مدة ظهور البطاقة").setItems(opts.map { U.digits("$it") + " ثوانٍ" }.toTypedArray()) { _, w -> p.khatmaSecs = opts[w]; refresh() }.show()
    }
    private fun pick() {
        val ctx = requireContext(); val p = Prefs(ctx)
        val l = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 20, 40, 10) }
        val sp = Spinner(ctx).apply { adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, (1..114).map { U.digits("$it") + ". " + QuranDb.SURA_NAMES[it - 1] }); setSelection(p.khatmaSura - 1) }
        val et = EditText(ctx).apply { hint = "رقم الآية"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(U.digits("${p.khatmaAyah}")) }
        l.addView(sp); l.addView(et)
        AlertDialog.Builder(ctx).setTitle("ابدأ من").setView(l).setPositiveButton("حفظ") { _, _ ->
            val s = sp.selectedItemPosition + 1; val a = U.parseInt(et.text.toString()) ?: 1
            if (a !in 1..QuranDb.SURA_AYAH_COUNTS[s - 1]) Toast.makeText(ctx, "رقم الآية خارج السورة (" + U.digits("1") + " إلى " + U.digits("${QuranDb.SURA_AYAH_COUNTS[s - 1]}") + ")", Toast.LENGTH_LONG).show()
            else { p.khatmaSura = s; p.khatmaAyah = a; refresh() }
        }.setNegativeButton("إلغاء", null).show()
    }
    override fun onDestroyView() { prog = null; warn = null; ov = null; paletteActions.clear(); super.onDestroyView() }
}
