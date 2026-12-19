package com.daftari.app.prayer

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.HadithStore
import com.daftari.app.ui.design.OrnamentView
import com.daftari.app.ui.design.Ui

/** إعدادات تنبيهات الصلاة: قبل الأذان، الإقامة، كتم أثناء الصلاة، ذكر دوري، شريط الوقت، الجمعة، صيام الاثنين والخميس. */
class PrayerPlusFragment : Fragment() {
    private var holder: android.widget.FrameLayout? = null
    private var pendingKind: String? = null
    private val picker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: android.net.Uri? ->
        val k = pendingKind; if (uri != null && k != null) {
            val ok = ReminderSound.setFile(requireContext(), k, uri)
            Toast.makeText(requireContext(), if (ok) "سُجّل الصوت لهذا التذكير" else "تعذّر نسخ الملف", Toast.LENGTH_SHORT).show(); rebuild() }
    }
    private fun pick(kind: String) { pendingKind = kind; try { picker.launch(arrayOf("audio/*")) } catch (e: Throwable) { CrashGuard.log(e) } }
    /** صف صوت لتنبيه: اسم الملف الحالي أو الافتراضي، واختيار وتجربة وإزالة */
    private fun soundRow(ctx: android.content.Context, box: android.widget.LinearLayout, kind: String, extra: String? = null) {
        val name = ReminderSound.userName(ctx, kind)
        box.addView(Ui.muted(ctx, "الصوت: " + (name ?: extra ?: (if (kind in ReminderSound.OPENDUA) "تسجيل OpenDua (محمد جمعة)" else if (ReminderSound.hasBundled(kind)) "صوتك المضمّن (الافتراضي)" else "بلا صوت مسجَّل (الإشعار فقط)"))))
        if (name == null && kind in ReminderSound.OPENDUA) box.addView(Ui.muted(ctx, ReminderSound.CREDIT_LINE))
        val bn = ReminderSound.chosenBundledName(ctx, kind)
        if (bn != null) box.addView(Ui.muted(ctx, "المختار من الأصوات المضمّنة: " + bn))
        // 2026-12-13: مكتبة الأصوات المضمّنة خرجت من الحزمة (قرار تراخيص)، فالاختيار منها مش معروض خالص.
        val lib = ReminderSound.library(ctx)
        if (lib.isNotEmpty()) {
            box.addView(ScopedPalette.uiButton(ctx, "اختر من الأصوات المضمّنة") {
                AlertDialog.Builder(ctx).setTitle("الأصوات المضمّنة")
                    .setItems(lib.map { it.name }.toTypedArray()) { _, w -> ReminderSound.setBundled(ctx, kind, lib[w].id); rebuild() }
                    .setNegativeButton("إلغاء", null).show()
            })
        }
        if (bn != null) box.addView(ScopedPalette.uiButton(ctx, "أزل الصوت المضمّن المختار") { ReminderSound.setBundled(ctx, kind, null); rebuild() })
        box.addView(ScopedPalette.uiButton(ctx, "اختر ملفًا صوتيًا من هاتفك") { pick(kind) })
        box.addView(ScopedPalette.uiButton(ctx, "تجربة الصوت") { ReminderSound.test(ctx, kind) { m -> Toast.makeText(ctx, m, Toast.LENGTH_LONG).show() } })
        if (name != null) box.addView(ScopedPalette.uiButton(ctx, "أزل الملف (عودة للصوت الافتراضي)") { ReminderSound.clear(ctx, kind); rebuild() })
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val h = android.widget.FrameLayout(requireContext()); holder = h; h.addView(build()); return h
    }
    override fun onResume() { super.onResume(); if (holder?.childCount ?: 0 > 0) rebuild() }
    /**
     * إعادة البناء بعد أي حوار كانت بترجّع السكرول لأول الصفحة — والشاشة طويلة
     * (٧ كروت + ٥ أنواع صوت + الأذكار)، فالمستخدم كان بيرجع للأول بعد كل تعديل.
     * بقى بيحفظ موضع السكرول ويرجّعه بعد إعادة البناء.
     */
    private fun rebuild() {
        val h = holder ?: return
        var sv: android.widget.ScrollView? = null
        var v: android.view.View? = h
        while (v != null) {
            if (v is android.widget.ScrollView) { sv = v; break }
            v = v.parent as? android.view.View
        }
        val y = sv?.scrollY ?: 0
        h.removeAllViews(); h.addView(build())
        if (sv != null) sv.post { try { sv.scrollTo(0, y) } catch (e: Throwable) { CrashGuard.log(e) } }
    }

    private fun mm(m: Int) = U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    private fun d(n: Int) = U.digits("$n")
    private fun apply() { try { AdhanScheduler.reschedule(requireContext()) } catch (e: Throwable) { CrashGuard.log(e) } }

    private fun pickNumber(title: String, vals: IntArray, unit: String, cur: Int, set: (Int) -> Unit) {
        val labels = vals.map { d(it) + " " + unit }.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle(title).setSingleChoiceItems(labels, vals.indexOf(cur)) { dlg, w -> set(vals[w]); apply(); dlg.dismiss(); rebuild() }.setNegativeButton("إلغاء", null).show()
    }
    private fun pickTime(cur: Int, set: (Int) -> Unit) {
        TimePickerDialog(requireContext(), { _, h, m -> set(h * 60 + m); apply(); rebuild() }, cur / 60, cur % 60, true).show()
    }

    private fun build(): View {
        val ctx = requireContext(); val p = Prefs(ctx)
        val (sv, col) = Ui.page(ctx)
        col.addView(Ui.title(ctx, "تذكيرات الصلاة والذكر")); col.addView(OrnamentView(ctx))

        col.addView(soundsCard(ctx, p))
        col.addView(phrasesCard(ctx, p))
        // قبل الأذان
        val c1 = Ui.card(ctx, true); c1.addView(Ui.heading(ctx, "قبل الأذان"))
        c1.addView(Ui.body(ctx, "إشعار «الصلاة قريبة» قبل كل أذان بالمدة التي تختارها.", 13f))
        c1.addView(Ui.button(ctx, if (p.preReminderMin == 0) "مغلق (اضغط للتغيير)" else "قبل الأذان بـ " + com.daftari.app.ArCount.count(p.preReminderMin.toLong(), "دقيقة واحدة", "دقيقتين", "دقائق", "دقيقة")) {
            pickNumber("التذكير قبل الأذان", intArrayOf(0, 5, 10, 15, 20, 30), "دقيقة", p.preReminderMin) { p.preReminderMin = it } })
        col.addView(c1)

        // الإقامة والكتم
        val c2 = Ui.card(ctx); c2.addView(Ui.heading(ctx, "الإقامة والكتم أثناء الصلاة"))
        c2.addView(Ui.check(ctx, "إشعار «قامت الصلاة» بعد الأذان بمدة", p.iqamaOn) { p.iqamaOn = it; apply() })
        c2.addView(Ui.button(ctx, "الفاصل بين الأذان والإقامة: " + com.daftari.app.ArCount.count(p.iqamaGapMin.toLong(), "دقيقة واحدة", "دقيقتان", "دقائق", "دقيقة")) { pickNumber("الفاصل بين الأذان والإقامة", intArrayOf(5, 10, 15, 20, 25, 30, 40), "دقيقة", p.iqamaGapMin) { p.iqamaGapMin = it } })
        c2.addView(Ui.divider(ctx))
        val granted = PrayerPlus.canSilence(ctx)
        c2.addView(Ui.check(ctx, "اكتم الهاتف وقت الإقامة ثم أعده لوضعه", p.silenceOn) { on ->
            p.silenceOn = on; apply()
            if (on && !PrayerPlus.canSilence(ctx)) AlertDialog.Builder(ctx).setTitle("يلزم إذن «عدم الإزعاج»").setMessage("لكتم الهاتف يجب أن تسمح لدفتري من إعدادات النظام ثم ترجع. هذا اختياري، وبدونه تعمل الإشعارات كلها عدا الكتم.")
                .setPositiveButton("افتح الإعدادات") { _, _ -> openPolicy() }.setNegativeButton("لاحقًا", null).show() })
        c2.addView(Ui.button(ctx, "مدة الكتم: " + com.daftari.app.ArCount.count(p.silenceMin.toLong(), "دقيقة واحدة", "دقيقتان", "دقائق", "دقيقة")) { pickNumber("مدة الكتم أثناء الصلاة", intArrayOf(10, 15, 20, 30, 45, 60), "دقيقة", p.silenceMin) { p.silenceMin = it } })
        c2.addView(Ui.muted(ctx, if (granted) "إذن عدم الإزعاج: ممنوح." else "إذن عدم الإزعاج: غير ممنوح (الكتم لن يعمل حتى تمنحه)."))
        if (!granted) c2.addView(Ui.button(ctx, "منح إذن عدم الإزعاج") { openPolicy() })
        c2.addView(Ui.muted(ctx, "الكتم يستعمل وضع «المنبّهات فقط»: تصمت المكالمات والإشعارات وتبقى المنبّهات، وعند انتهاء المدة يعود وضعك السابق. لو غيّرتَ الوضع بيدك أثناء الكتم لا نمسّه."))
        c2.addView(Ui.button(ctx, "تجربة إشعار الإقامة (بلا كتم)") { PrayerPlus.preview(ctx, "iqama") })
        col.addView(c2)

        // الذكر
        val c3 = Ui.card(ctx); c3.addView(Ui.heading(ctx, "تذكير الذكر والصلاة على النبي ﷺ"))
        c3.addView(Ui.check(ctx, "تذكير دوري بالذكر", p.dhikrOn) { p.dhikrOn = it; apply() })
        c3.addView(Ui.button(ctx, "كل " + com.daftari.app.ArCount.count(p.dhikrIntervalMin.toLong(), "دقيقة", "دقيقتين", "دقائق", "دقيقة")) { pickNumber("الفاصل بين التذكيرات", intArrayOf(5, 10, 15, 20, 30, 45, 60, 120), "دقيقة", p.dhikrIntervalMin) { p.dhikrIntervalMin = it } })
        c3.addView(Ui.button(ctx, "ساعات الهدوء: من " + mm(p.quietFrom) + " إلى " + mm(p.quietTo)) { pickTime(p.quietFrom) { f -> p.quietFrom = f; pickTime(p.quietTo) { t -> p.quietTo = t } } })
        c3.addView(Ui.muted(ctx, "لا تصل تذكيرات في ساعات الهدوء. الصيغ كلها من مصادر مضمّنة موثّقة: آيات (نص Tanzil) وعبارات وردت بنصها في أحاديث من بيانات الصحيحين، ويظهر المصدر تحت كل تذكير."))
        c3.addView(Ui.button(ctx, "تجربة تذكير الآن") { PrayerPlus.preview(ctx, "dhikr") })
        col.addView(c3)

        // الشريط
        val c4 = Ui.card(ctx); c4.addView(Ui.heading(ctx, "شريط الوقت المتبقي للصلاة"))
        c4.addView(Ui.check(ctx, "أظهر شريطًا دائمًا في الإشعارات", p.barOn) { p.barOn = it; apply() })
        c4.addView(Ui.muted(ctx, "شريط أزرق يقصر كلما اقترب وقت الصلاة، وعدّاد تنازلي يتحرك وحده، ويتحدّث كل 5 دقائق وعند كل أذان وإقامة، فلا يستهلك بطارية تُذكر. بعد الأذان يعدّ للإقامة. من أندرويد 14 يستطيع المستخدم إزالة الإشعارات الدائمة بالسحب، وبعض الهواتف توقف الخلفية: اسمح للتطبيق بالعمل في الخلفية."))
        col.addView(c4)

        // الجمعة والصيام
        val c5 = Ui.card(ctx); c5.addView(Ui.heading(ctx, "الجمعة، وصيام الاثنين والخميس"))
        c5.addView(Ui.check(ctx, "تذكير يوم الجمعة", p.jumuahOn) { p.jumuahOn = it; apply() })
        c5.addView(Ui.button(ctx, "وقت تذكير الجمعة: " + mm(p.jumuahAt)) { pickTime(p.jumuahAt) { p.jumuahAt = it } })
        c5.addView(Ui.muted(ctx, "التذكير: سورة الكهف، الإكثار من الصلاة على النبي ﷺ، الاغتسال والتبكير. نصّ الحديث في الغسل والتبكير (بيانات الصحيحين):"))
        val h881 = try { HadithStore.find(ctx, "bukhari", "881")?.second } catch (e: Throwable) { null }
        c5.addView(Ui.body(ctx, (h881 ?: "نص الحديث غير متاح الآن") + "\n(البخاري، رقم 881 بترقيم مصدر البيانات)", 13f))
        c5.addView(Ui.muted(ctx, "الصلاة على النبي ﷺ: صحيح مسلم رقم 849 بترقيم مصدر البيانات. لا نذكر هنا حديثًا عن فضل سورة الكهف لأنه ليس في بيانات الصحيحين لدينا."))
        c5.addView(Ui.button(ctx, "تجربة تذكير الجمعة") { PrayerPlus.preview(ctx, "jumuah") })
        c5.addView(Ui.divider(ctx))
        c5.addView(Ui.check(ctx, "تذكير مساء الأحد والأربعاء (قبل صيام الاثنين والخميس)", p.fastOn) { p.fastOn = it; apply() })
        c5.addView(Ui.button(ctx, "وقت التذكير: " + mm(p.fastAt)) { pickTime(p.fastAt) { p.fastAt = it } })
        c5.addView(Ui.muted(ctx, "ورد ذكر صوم الاثنين في صحيح مسلم رقم 2747 بترقيم مصدر البيانات (افتحه من المكتبة ← صحيح مسلم). التذكير بالنية فقط، وليس فتوى."))
        c5.addView(Ui.button(ctx, "تجربة تذكير الصيام") { PrayerPlus.preview(ctx, "fast") })
        col.addView(c5)

        val c6 = Ui.card(ctx); c6.addView(Ui.heading(ctx, "بصراحة عن حدود أندرويد"))
        c6.addView(Ui.body(ctx,
            "• كل التنبيهات تعتمد على منبّهات دقيقة (إذن «المنبّهات والتذكيرات» في إعدادات أندرويد 12+). لو أُغلق الإذن قد تتأخر التنبيهات دقائق.\n" +
            "• توفير البطارية: شاومي وأوبو وفيفو وسامسونج وهواوي قد توقف التطبيق. اجعل بطارية دفتري «غير مقيّدة» وفعّل التشغيل التلقائي.\n" +
            "• لم تُجرَّب هذه التنبيهات على جهاز حقيقي هنا: حسابات الأوقات والترتيب والاستعادة مُختبَرة آليًا، وأما ظهور الإشعارات والكتم عند وقتها على هاتفك فيحتاج تجربتك.", 13f))
        col.addView(c6)
        return sv
    }
    private fun soundsCard(ctx: android.content.Context, p: Prefs): android.view.View {
        val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, "أصوات التنبيهات بصوت من تحب"))
        c.addView(Ui.body(ctx, "اختر لكل تذكير ملفًا صوتيًا من هاتفك بصوت من تحب، فيعمل عند وقت التذكير. بلا ملف: لقبل الأذان والإقامة صوتك المضمّن، وللأذكار المذكورة في بطاقتها تسجيل OpenDua، وغير ذلك إشعار بلا صوت مسجَّل. الملفات التي تختارها تبقى على جهازك وأنت مسؤول عن حقوقها. لا يوجد في التطبيق أي صوت آلي.", 13f))
        c.addView(Ui.muted(ctx, "القواعد: لا يعمل الملف والهاتف على الصامت أو الاهتزاز ولا في ساعات الهدوء (يبقى الإشعار فقط)، ويتبع مستوى صوت الوسائط، ويخفض الأصوات الأخرى لحظات ثم يتركها (حدّه 60 ثانية).")) 
        for ((k, label) in ReminderSound.KINDS) { c.addView(Ui.divider(ctx)); c.addView(Ui.heading(ctx, label)); soundRow(ctx, c, k) }
        return c
    }
    private fun phrasesCard(ctx: android.content.Context, p: Prefs): android.view.View {
        val c = Ui.card(ctx); c.addView(Ui.heading(ctx, "الأذكار القصيرة (كل ذكر بتذكير مستقل)"))
        c.addView(Ui.body(ctx, "فعّل ما تريد، ولكل ذكر فاصله وصوته الخاص. كل عبارة وردت بنصها في الحديث المذكور تحتها من بيانات البخاري ومسلم المضمّنة، ولا نكتب نصًا من عندنا. التذكير يصلك كإشعار، ولا يصل في ساعات الهدوء.", 13f))
        c.addView(Ui.muted(ctx, "الأذكار التي لها مقطع صوتي: سبحان الله، الحمد لله، الله أكبر، سبحان الله وبحمده، لا حول ولا قوة إلا بالله، أستغفر الله وأتوب إليه، وسبحان الله والحمد لله ولا إله إلا الله والله أكبر. تسجيلها: " + ReminderSound.CREDIT_LINE + " كل مقطع مأخوذ بنصه مطابقًا للعبارة، دون تعديل. الأذكار التي ليس لها مقطع مطابق (لا إله إلا الله، أستغفر الله، سبحان الله العظيم، حسبنا الله ونعم الوكيل، لا إله إلا الله وحده لا شريك له، والصلاة على النبي ﷺ) تصلك بإشعار بلا صوت مسجَّل إلا لو اخترت أنت ملفًا."))
        for (ph in ReminderSound.phrases(ctx)) {
            c.addView(Ui.divider(ctx))
            val title = if (ph.q != null) "الصلاة على النبي ﷺ" else ph.text
            c.addView(Ui.check(ctx, title, ReminderSound.phraseOn(p, ph.id)) { on -> p.putB("ph_on_" + ph.id, on); apply(); rebuild() })
            if (ph.q != null) {
                val q = Ui.quran(ctx, "﴿إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ﴾", 17f)
                q.setPadding(0, com.daftari.app.tools.T.dp(ctx, 4), 0, com.daftari.app.tools.T.dp(ctx, 2))
                c.addView(q)
                c.addView(Ui.body(ctx, "(الأحزاب 56، نص Tanzil) وصيغتها الواردة: «" + ph.text + "»", 13f))
            }
            c.addView(Ui.muted(ctx, "المصدر: " + ph.ref))
            if (ReminderSound.phraseOn(p, ph.id)) {
                c.addView(Ui.button(ctx, "كل " + com.daftari.app.ArCount.count(ReminderSound.phraseInterval(p, ph.id).toLong(), "دقيقة", "دقيقتين", "دقائق", "دقيقة")) {
                    pickNumber("الفاصل بين التذكيرات", intArrayOf(10, 15, 20, 30, 45, 60, 90, 120, 180), "دقيقة", ReminderSound.phraseInterval(p, ph.id)) { p.putI("ph_int_" + ph.id, it) } })
                if (ph.q != null) {
                    c.addView(Ui.check(ctx, "اختياري: استعمل تلاوة الشيخ مشاري العفاسي للآية (من mp3quran، مقطع صغير يُحمَّل مرة واحدة)", ReminderSound.alafasyOn(p)) { p.putB("ph_alafasy", it); apply(); rebuild() })
                    val cached = ReminderSound.alafasyFile(ctx).exists()
                    soundRow(ctx, c, ph.id, if (ReminderSound.alafasyOn(p)) (if (cached) "تلاوة العفاسي (محفوظة على الجهاز)" else "تلاوة العفاسي (تُحمَّل عند أول تجربة أو أول اتصال)") else null)
                } else soundRow(ctx, c, ph.id)
            }
        }
        return c
    }
    private fun openPolicy() { try { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(requireContext(), "افتح الإعدادات ← التطبيقات ← الوصول الخاص ← عدم الإزعاج", Toast.LENGTH_LONG).show() } }
    override fun onDestroyView() { holder = null; super.onDestroyView() }
}
