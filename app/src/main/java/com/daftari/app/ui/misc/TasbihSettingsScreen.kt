package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.content.Context
import android.widget.CheckBox
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.ReminderSound
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Ui

/** إعدادات التسبيح: صوت مع كل تسبيحة، صوت بعد كل ١٠٠، اهتزاز، حجم الخط. كل مفتاح هنا بيغيّر سلوك السبحة فعلًا. */
class TasbihSettingsScreen : ToolScreen() {
    override val screenTitle = "إعدادات التسبيح"

    private fun toggle(ctx: Context, label: String, on: Boolean, f: (Boolean) -> Unit) = CheckBox(ctx).apply {
        text = label; textSize = 15f; isChecked = on
        buttonTintList = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(ScopedPalette.NAVY, ScopedPalette.EMERALD)
        )
        setTextColor(ctx.resources.getColor(R.color.scoped_ink_on_surface, null))
        setOnCheckedChangeListener { _, c -> try { f(c) } catch (e: Throwable) { CrashGuard.log(e) } }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx); val ar = false
        col.addView(Ui.muted(ctx, "التغييرات هنا تظهر في شاشة السبحة فورًا."))

        val c1 = Ui.card(ctx, true); c1.addView(Ui.heading(ctx, "الصوت"))
        // ٢٥ ديسمبر ٢٠٢٦ — **السويسشين اتشالوا.** مكتبة الأصوات خرجت من الحزمة (تراخيص)،
        // فالمفتاحين دول كانوا **بيكتبوا حالة وما بيعملوش حاجة**: المستخدم يشغّلهم ويفضل
        // يستنى صوت مش جاي. **مفتاح بيكدب أسوأ من مفتاح مش موجود** — والتعطيل بيوعد
        // بحاجة جاية، والفراغ مكانه الصدق. يرجعوا مع مكتبة الأصوات.
        val lib = ReminderSound.library(ctx)
        val curId = p.getS("sabha_snd_id") ?: "tasbih_tick"
        val curName = lib.firstOrNull { it.id == curId }?.name
        // 2026-12-13: مكتبة الأصوات المضمّنة خرجت من الحزمة (قرار تراخيص)، فاختيار الصوت وتجربته مش معروضين،
        // وأي اختيار قديم محفوظ بيبقى بلا أثر (playLibrary بيرجع false) — مفيش إعداد بيشاور على ملف مش موجود.
        if (curName != null) c1.addView(Ui.body(ctx, "الصوت المختار: " + curName, 15f))
        else c1.addView(Ui.muted(ctx, "لا يوجد صوت مختار في هذه النسخة."))
        if (lib.isNotEmpty()) {
            c1.addView(ScopedPalette.uiButton(ctx, "اختيار صوت التسبيح") {
                AlertDialog.Builder(ctx).setTitle("صوت التسبيح").setItems(lib.map { it.name }.toTypedArray()) { _, w ->
                    p.putS("sabha_snd_id", lib[w].id); render(ctx, col)
                }.setNegativeButton("إلغاء", null).show()
            })
            c1.addView(ScopedPalette.uiButton(ctx, "تجربة الصوت") { ReminderSound.playLibrary(ctx, curId) })
        }
        col.addView(c1)

        val c2 = Ui.card(ctx); c2.addView(Ui.heading(ctx, "الاهتزاز"))
        c2.addView(toggle(ctx, "اهتزاز بعد كل تسبيحة", p.getB("sabha_vib_each", true)) { p.putB("sabha_vib_each", it) })
        c2.addView(toggle(ctx, "اهتزاز الفاصل عند 33 و100 (أو عند بلوغ الهدف)", p.getB("sabha_vib_target", true)) { p.putB("sabha_vib_target", it) })
        // DHIKR-14 — شدة الاهتزاز: الإحساس بيختلف من جهاز لجهاز، فالمستخدم يختار.
        val vp = p.getI("sabha_vib_pattern", 1)
        val vpNames = arrayOf("خفيف", "متوسط", "قوي")
        c2.addView(Ui.body(ctx, "شدة الاهتزاز: " + vpNames[vp.coerceIn(0, 2)], 15f))
        c2.addView(ScopedPalette.uiButton(ctx, "اختيار شدة الاهتزاز") {
            AlertDialog.Builder(ctx).setTitle("شدة الاهتزاز").setItems(vpNames) { _, w ->
                p.putI("sabha_vib_pattern", w); render(ctx, col)
            }.setNegativeButton("إلغاء", null).show()
        })
        col.addView(c2)

        // DHIKR-14 — مادة الخرز: زجاج · خشب · حجر. الفرق شكل وتظليل وحافة، مش لون خامس.
        val c5 = Ui.card(ctx); c5.addView(Ui.heading(ctx, "شكل الخرز"))
        val bm = p.getI("sabha_bead", 0)
        val bmNames = arrayOf("زجاج", "خشب", "حجر")
        c5.addView(Ui.body(ctx, "المادة: " + bmNames[bm.coerceIn(0, 2)], 15f))
        c5.addView(ScopedPalette.uiButton(ctx, "اختيار مادة الخرز") {
            AlertDialog.Builder(ctx).setTitle("مادة الخرز").setItems(bmNames) { _, w ->
                p.putI("sabha_bead", w); render(ctx, col)
            }.setNegativeButton("إلغاء", null).show()
        })
        c5.addView(Ui.muted(ctx, "المادة بتغيّر شكل الخرزة وتظليلها وحافتها في حلقة السبحة، والعدّ ما بيتغيّرش."))
        col.addView(c5)

        val c3 = Ui.card(ctx); c3.addView(Ui.heading(ctx, "حجم الخط"))
        val fs = p.getI("sabha_font", 0)
        c3.addView(Ui.body(ctx, if (fs == 0) "افتراضي" else U.digits(fs.toString(), ar) + " نقطة", 15f))
        c3.addView(ScopedPalette.uiButton(ctx, "اختيار حجم خط العدّاد") {
            val vals = intArrayOf(0, 48, 64, 80, 96, 120)
            val labels = arrayOf("افتراضي", "48", "64", "80", "96", "120").map { U.digits(it, ar) }.toTypedArray()
            AlertDialog.Builder(ctx).setTitle("حجم الخط").setItems(labels) { _, w ->
                p.putI("sabha_font", vals[w]); render(ctx, col)
            }.setNegativeButton("إلغاء", null).show()
        })
        col.addView(c3)

        // ٢٣ ديسمبر ٢٠٢٦ — تعتيم شاشة السبحة: المفتاح `sabha_dim` كان بيتقرا في `SabhaFragment`
        // ومحدش بيكتبه في الشجرة كلها، فالتعتيم (اللي عليه تست `SabhaDimTest`) مستحيل يتشغّل.
        // الكنترول هنا هو الكاتب: بيقول بالحرف إنه بينزّل سطوع الشاشة، وإن أي لمسة بترجّع النور،
        // وإن السطوع بيرجع زي ما كان أول ما تسيب الشاشة — عشان الموافقة تكون على اللي بيحصل فعلًا.
        val c4 = Ui.card(ctx); c4.addView(Ui.heading(ctx, "الشاشة"))
        c4.addView(toggle(ctx, "تعتيم الشاشة أثناء السبحة", p.getB("sabha_dim", false)) { p.putB("sabha_dim", it) })
        c4.addView(Ui.muted(ctx, "بينزّل سطوع الشاشة وإنت في السبحة، ويرجع زي ما كان أول ما تسيبها. أي لمسة بترجّع النور شوية."))
        col.addView(c4)
    }
}
