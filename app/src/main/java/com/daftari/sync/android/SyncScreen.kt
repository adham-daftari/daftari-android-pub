package com.daftari.sync.android

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import com.daftari.sync.SyncAction
import com.daftari.sync.SyncStatus
import com.daftari.sync.SyncUi
import com.daftari.sync.Trash

/**
 * شاشة «الحساب والمزامنة» — الواجهة الوحيدة اللي بتعرض `SyncUi`.
 *
 * الشاشة بتبني نفسها من `SyncFacade.status()` و`SyncUi.of(...)`، وكل رقم فيها بيمرّ على
 * `U.digits(s, prefs.arabicDigits)` عشان إعداد الأرقام يفرق فعلًا. الحالة اللي فيها «مش متظبطة»
 * جاية من `SyncUi` نفسها بنص مفهوم، ومفيش زرار بيوعد بحاجة مش هتحصل.
 */
class SyncScreen : Fragment() {

    private var facade: SyncSurface? = null
    private var injected = false

    /**
     * حقن حالة معروفة للاختبار بدل `SyncFacade` الحقيقي (اللي بيحتاج AndroidKeyStore).
     * الحقن بيحصل قبل ما الـview يتعمل، فالشاشة بتبني نفسها من النسخة دي في `render`.
     */
    @androidx.annotation.VisibleForTesting
    internal fun injectFacadeForTest(f: SyncSurface) { facade = f; injected = true }
    private var off: (() -> Unit)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val (sv, col) = Ui.page(ctx)
        col.addView(Ui.title(ctx, "الحساب والمزامنة"))
        render(col)
        return sv
    }

    override fun onResume() {
        super.onResume()
        try {
            if (!injected) facade = SyncFacade.get(requireContext())
            off = facade?.observe { st -> activity?.runOnUiThread { redraw(st) } }
            facade?.status()?.let { redraw(it) }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onPause() {
        try { off?.invoke() } catch (e: Throwable) { CrashGuard.log(e) }
        off = null
        super.onPause()
    }

    private fun digits(): (String) -> String { // digits-ok: اللامبدا بتاخد Prefs.arabicDigits وبتفوّض لـU.digits
        val ar = try { Prefs(requireContext()).arabicDigits } catch (e: Throwable) { false }
        return { s -> U.digits(s, ar) }
    }

    private fun redraw(st: SyncStatus) {
        val ctx = context ?: return
        try {
            val col = (view as? android.widget.ScrollView)?.getChildAt(0) as? android.widget.LinearLayout ?: return
            col.removeAllViews()
            col.addView(Ui.title(ctx, "الحساب والمزامنة"))
            bind(col, st)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun render(col: android.widget.LinearLayout) {
        val st = try { (facade ?: SyncFacade.get(requireContext())).status() } catch (e: Throwable) { CrashGuard.log(e); null }
        // مفيش حالة مقروءة = الشاشة ما تفضلش فاضية: بنرسم حالة «لسه ما اتظبطتش» كاملة بزر يودّي لحاجة شغالة.
        bind(col, st ?: notReadyStatus())
    }

    /** حالة بديلة وقت ما الحالة الحقيقية مش مقروءة: عنوان + تفسير + زر بيوصل لحاجة بتشتغل. */
    private fun notReadyStatus() = SyncStatus(
        signedIn = false, email = null, lastSyncAt = 0L, pendingChanges = 0,
        trashCount = 0, busy = false, configured = false
    )

    private fun bind(col: android.widget.LinearLayout, st: SyncStatus) {
        val ctx = requireContext()
        val d = digits()
        val model = SyncUi.of(st, d)

        val card = Ui.card(ctx)
        card.addView(Ui.heading(ctx, model.headline))
        if (model.detail.isNotBlank()) card.addView(Ui.muted(ctx, model.detail))
        if (st.signedIn && !st.email.isNullOrBlank()) card.addView(Ui.muted(ctx, "الحساب: " + st.email))
        // زمن آخر مزامنة وعدّاد السلة مالهمش معنى في نسخة مش مربوطة — ما يتعرضوش وهما صفر.
        if (st.configured) {
            card.addView(Ui.muted(ctx, SyncUi.lastSyncText(st.lastSyncAt, digits = d)))
            if (st.pendingChanges > 0) {
                card.addView(Ui.muted(ctx, d(st.pendingChanges.toString()) + " تعديل مستني الرفع.")) // digits-ok: الرقم على d() اللي بتفوّض لـU.digits
            }
        }
        col.addView(card)

        when (model.action) {
            SyncAction.SIGN_IN -> col.addView(Ui.button(ctx, model.actionLabel ?: "الدخول بحساب جوجل") {
                try { facade?.signIn(requireActivity()) } catch (e: Throwable) { CrashGuard.log(e) }
            })
            SyncAction.SYNC_NOW -> col.addView(Ui.button(ctx, model.actionLabel ?: "زامن الآن") { syncNow() })
            SyncAction.OPEN_SETTINGS -> col.addView(Ui.buttonSecondary(ctx, model.actionLabel ?: "الإعدادات") {
                try { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, com.daftari.app.ui.misc.MoreFragment()).addToBackStack("unit").commitAllowingStateLoss() } catch (e: Throwable) { CrashGuard.log(e) }
            })
            SyncAction.NONE -> Unit
        }
        if (model.showSyncNow && model.action != SyncAction.SYNC_NOW) {
            col.addView(Ui.button(ctx, "زامن الآن") { syncNow() })
        }
        if (model.showSignOut) {
            col.addView(Ui.buttonSecondary(ctx, "تسجيل الخروج") {
                try { facade?.signOut(); facade?.status()?.let { redraw(it) } } catch (e: Throwable) { CrashGuard.log(e) }
            })
        }

        // السلة: النص من `Trash` (مدة واحدة في مكان واحد)، والعدد من الحالة.
        if (!st.configured) return
        val trash = Ui.card(ctx)
        trash.addView(Ui.heading(ctx, "المحذوف"))
        trash.addView(Ui.muted(ctx, d(st.trashCount.toString()) + " عنصر في السلة.")) // digits-ok: الرقم على d() اللي بتفوّض لـU.digits
        trash.addView(Ui.muted(ctx, Trash.line()))
        col.addView(trash)
    }

    private fun syncNow() {
        try {
            facade?.syncNow { ok, msg ->
                activity?.runOnUiThread {
                    try {
                        facade?.status()?.let { redraw(it) }
                        if (!ok && msg.isNotBlank()) android.widget.Toast.makeText(requireContext(), msg, android.widget.Toast.LENGTH_LONG).show()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
