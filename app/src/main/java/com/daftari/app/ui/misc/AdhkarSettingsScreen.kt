package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.widget.CheckBox
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.Ui

/** إعدادات الأذكار: أوقات الصباح والمساء، اهتزاز، عداد، الثيمات، تشكيل، ولغة الأذكار (عربية فقط الآن). */
class AdhkarSettingsScreen : ToolScreen() {
    override val screenTitle = "إعدادات الأذكار"

    private fun toggle(ctx: Context, label: String, on: Boolean, f: (Boolean) -> Unit) = CheckBox(ctx).apply {
        text = label; textSize = 15f; isChecked = on
        setTextColor(ctx.resources.getColor(R.color.scoped_ink_on_surface, null))
        setOnCheckedChangeListener { _, c -> try { f(c) } catch (e: Throwable) { CrashGuard.log(e) } }
    }
    private fun hm(m: Int, ar: Boolean) = U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60), ar)

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx); val ar = p.arabicDigits; val st = ThemeStore(ctx)

        val c1 = Ui.card(ctx, true); c1.addView(Ui.heading(ctx, "أذكار الصباح والمساء"))
        c1.addView(Ui.body(ctx, "تذكير الصباح: " + (if (p.morningRem < 0) "مغلق" else hm(p.morningRem, ar)), 15f))
        c1.addView(ScopedPalette.uiButton(ctx, "تغيير وقت تذكير الصباح") {
            val cur = if (p.morningRem >= 0) p.morningRem else 6 * 60
            TimePickerDialog(ctx, { _, h, m -> p.morningRem = h * 60 + m; AdhanScheduler.reschedule(ctx); render(ctx, col) }, cur / 60, cur % 60, true).show()
        })
        c1.addView(Ui.body(ctx, "تذكير المساء: " + (if (p.eveningRem < 0) "مغلق" else hm(p.eveningRem, ar)), 15f))
        c1.addView(ScopedPalette.uiButton(ctx, "تغيير وقت تذكير المساء") {
            val cur = if (p.eveningRem >= 0) p.eveningRem else 17 * 60
            TimePickerDialog(ctx, { _, h, m -> p.eveningRem = h * 60 + m; AdhanScheduler.reschedule(ctx); render(ctx, col) }, cur / 60, cur % 60, true).show()
        })
        c1.addView(ScopedPalette.uiButton(ctx, "إيقاف تذكير الصباح والمساء") {
            p.morningRem = -1; p.eveningRem = -1; AdhanScheduler.reschedule(ctx); render(ctx, col)
        })
        col.addView(c1)

        val c2 = Ui.card(ctx); c2.addView(Ui.heading(ctx, "السلوك"))
        c2.addView(toggle(ctx, "اهتزاز عند إتمام الذكر", p.getB("adh_vib", true)) { p.putB("adh_vib", it) })
        c2.addView(toggle(ctx, "إظهار عدّاد الأذكار (كم أتممت من كم)", p.getB("adh_counter", true)) { p.putB("adh_counter", it) })
        c2.addView(toggle(ctx, "النص بالتشكيل", p.getB("adh_tashkeel", true)) { p.putB("adh_tashkeel", it) })
        c2.addView(Ui.muted(ctx, "إزالة التشكيل تحذف الحركات فقط ولا تغيّر أي حرف من النص المنقول."))
        col.addView(c2)

        val c3 = Ui.card(ctx); c3.addView(Ui.heading(ctx, "الثيمات"))
        c3.addView(Ui.body(ctx, "الثيم الحالي: " + Packs.nameOf(ctx, st.themeId), 15f))
        c3.addView(ScopedPalette.uiButton(ctx, "تغيير الثيم") {
            try {
                Packs.load(ctx); val packs = Packs.themes
                if (packs.isEmpty()) return@uiButton
                AlertDialog.Builder(ctx).setTitle("الثيم").setItems(packs.map { it.name }.toTypedArray()) { _, w ->
                    st.themeId = packs[w].id; try { requireActivity().recreate() } catch (e: Throwable) { CrashGuard.log(e) }
                }.setNegativeButton("إلغاء", null).show()
            } catch (e: Throwable) { CrashGuard.log(e) }
        })
        col.addView(c3)

        val c4 = Ui.card(ctx); c4.addView(Ui.heading(ctx, "لغة الأذكار"))
        c4.addView(Ui.muted(ctx, "العربية فقط. الترجمة تُعدّ نصًا دينيًا يُنسب لصاحبه، ولا نضيف ترجمة بلا مصدر مسمّى، فالبند ثابت على العربية بدل قائمة صورية."))
        col.addView(c4)
    }
}
