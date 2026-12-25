package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * PRAY-15 — «اخرج الآن»: الساعة اللي لازم تخرج فيها للمسجد.
 *
 * الحساب: وقت الصلاة الحقيقي من `PrayerEngine.nextPrayer` ناقص (دقايق المشي اللي المستخدم
 * حدّدها + هامش الأمان). التطبيق ما بيقدّرش مسافة ولا سرعة مشي من عنده — الرقمين من المستخدم
 * نفسه، والواجهة بتقول «دقيقة» مش «متر».
 * لو وقت الصلاة مش متاح، بيظهر «—» وسبب النقص — مفيش رقم مخترع في الواجهة.
 */
class P15LeaveNow : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "اخرج الآن", "وقت الخروج محسوب من دقايق المشي اللي إنت بتحددها")
        val col = sc.col

        val next = try { PrayerEngine.nextPrayer(prefs) } catch (e: Throwable) { null }
        val prayerName = next?.first ?: "—"
        val prayerTime: Date? = next?.second
        val walk = store.i("leave_walk", LeaveMath.DEFAULT_WALK)
        val margin = store.i("leave_margin", LeaveMath.DEFAULT_MARGIN)

        val leaveAt = if (prayerTime != null) Date(LeaveMath.leaveAt(prayerTime.time, walk, margin)) else null
        // توقيت العرض يتبع مدينة الصلاة مش توقيت الجهاز — نفس علّة `zoneOf`.
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone(PrayerEngine.zoneOf(prefs)) }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (leaveAt != null) "اخرج " + fmt.format(leaveAt) else "—", 26f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            when {
                leaveAt != null -> "عشان تلحق " + prayerName + " " + fmt.format(prayerTime) + " — " + walk + " دقيقة مشي + " + margin + " دقيقة هامش"
                prayerTime == null -> "وقت الصلاة الجاي مش متاح — لازم موقع وطريقة حساب متسجلين."
                else -> "حدّد دقايق المشي الأول."
            }, 11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "الحساب"))
        col.addView(B2.statRow(ctx, "وقت الصلاة", if (prayerTime != null) fmt.format(prayerTime) else "—"))
        col.addView(B2.statRow(ctx, "دقايق المشي", com.daftari.app.U.digits(walk.toString()) + " دقيقة"))
        col.addView(B2.statRow(ctx, "هامش الأمان", com.daftari.app.U.digits(margin.toString()) + " دقيقة"))
        col.addView(B2.statRow(ctx, "وقت الخروج", if (leaveAt != null) fmt.format(leaveAt) else "—"))

        col.addView(B2.section(ctx, "دقايق المشي للمسجد", onDark = true))
        for (m in LeaveMath.WALK_CHOICES) {
            col.addView(B2.row(ctx, GlyphKind.PIN, com.daftari.app.U.digits(m.toString()) + " دقيقة", if (m == walk) "المختار" else null, chevron = true,
                onClick = {
                    store.setI("leave_walk", m)
                    recreate()
                }))
        }

        col.addView(B2.section(ctx, "هامش الأمان"))
        for (m in LeaveMath.MARGIN_CHOICES) {
            col.addView(B2.row(ctx, GlyphKind.CLOCK, com.daftari.app.U.digits(m.toString()) + " دقيقة", if (m == margin) "المختار" else null, chevron = true,
                onClick = {
                    store.setI("leave_margin", m)
                    recreate()
                }))
        }
        col.addView(B2.note(ctx, "الدقايق إنت اللي بتحددها من مشيك الفعلي للمسجد. التطبيق ما بيقدّرش المسافة ولا سرعة المشي من عنده."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}

/** حساب وقت الخروج من دقايق المشي والهامش — دالة نقية عشان تتختبر لوحدها. */
object LeaveMath {
    val WALK_CHOICES = listOf(5, 10, 15, 20, 30)
    val MARGIN_CHOICES = listOf(2, 5, 10)
    const val DEFAULT_WALK = 10
    const val DEFAULT_MARGIN = 5

    /** وقت الخروج = وقت الصلاة ناقص (دقايق المشي + هامش الأمان). */
    fun leaveAt(prayerMs: Long, walkMin: Int, marginMin: Int): Long =
        prayerMs - ((walkMin + marginMin).toLong() * 60_000L)
}
