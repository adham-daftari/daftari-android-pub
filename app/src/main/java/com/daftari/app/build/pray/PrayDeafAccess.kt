package com.daftari.app.build.pray

import android.content.Context
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.AdhanHaptics
import java.time.LocalDate

/**
 * ITM-0202 — إتاحة للصم.
 *
 * **تصحيح مهم عن حالة البند في السجل:** جزء «نمط اهتزاز مختلف لكل صلاة» **موجود فعلًا في الشجرة
 * وموصول بلحظة الأذان** — `prayer/AdhanHaptics.kt` فيه الإيقاعات الخمسة، و`prayer/AdhanReceiver.kt`
 * بينادي `AdhanHaptics.vibrate(ctx, prayer)` في وضع «اهتزاز». فالشاشة دي **ما بتكررش** الأنماط:
 * بتعرض الأنماط الحقيقية من نفس المصدر (`AdhanHaptics.pattern`) وبتجرّبها.
 *
 * **اللي كان ناقصًا فعلًا واتعمل هنا:**
 *  - **وميض الكاميرا** (مافيش أي `setTorchMode` في الشجرة قبل كده) — علامة بصرية بعدد ومضات.
 *  - **بطاقة مرئية كبيرة** لاسم الصلاة القادمة ووقتها.
 *
 * **اللي لسه محتاج تعديل في ملف مش بتاعي:** تشغيل الوميض لحظة الأذان نفسها (زي ما الاهتزاز شغال)
 * — الباتش في `مؤجَّل` (سطر واحد في `AdhanReceiver` جنب نداء الاهتزاز).
 */
/**
 * وميض الكاميرا كإشارة بصرية — كائن مستقل عشان يتنادى من بره الشاشة كمان
 * (باتش ITM-0202 في `مؤجَّل` بينادي عليه من `AdhanReceiver` لحظة الأذان).
 */
object FlashSignal {
    fun flash(ctx: Context, times: Int): Boolean {
        return try {
            val cm = ctx.getSystemService(CameraManager::class.java) ?: return false
            val id = cm.cameraIdList.firstOrNull() ?: return false
            val h = Handler(Looper.getMainLooper())
            for (n in 0 until times.coerceIn(1, 10)) {
                h.postDelayed({
                    try {
                        cm.setTorchMode(id, true)
                        h.postDelayed({ try { cm.setTorchMode(id, false) } catch (e: Throwable) { CrashGuard.log(e) } }, 220)
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }, n * 600L)
            }
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }
}

class PrayDeafAccess : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private val handler = Handler(Looper.getMainLooper())
    private var camId: String? = null

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Toast.makeText(requireContext(), "من غير إذن الكاميرا الفلاش مش هيشتغل", Toast.LENGTH_LONG).show()
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "إتاحة للصم", "اهتزاز لكل صلاة · فلاش · بطاقة كبيرة")
        col = sc.col
        try { camId = ctx0.getSystemService(CameraManager::class.java)?.cameraIdList?.firstOrNull() } catch (e: Throwable) { CrashGuard.log(e) }
        build()
        return sc.root
    }

    private fun flash(times: Int) {
        val id = camId
        if (id == null) {
            Toast.makeText(ctx0, "مفيش كاميرا خلفية على الجهاز", Toast.LENGTH_LONG).show()
            return
        }
        askCamera.launch(android.Manifest.permission.CAMERA)
        val cm = ctx0.getSystemService(CameraManager::class.java)
        for (n in 0 until times) {
            handler.postDelayed({
                try {
                    cm?.setTorchMode(id, true)
                    handler.postDelayed({ try { cm?.setTorchMode(id, false) } catch (e: Throwable) { CrashGuard.log(e) } }, 220)
                } catch (e: Throwable) { CrashGuard.log(e) }
            }, n * 600L)
        }
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "إتاحة للصم", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "اهتزاز لكل صلاة · فلاش · بطاقة كبيرة", 11f, B2.SUB, center = true))

        col.addView(B2.section(ctx, "إيقاع الاهتزاز لكل صلاة", onDark = true))
        val note = B2.card(ctx, 12, 10, 14)
        col.addView(note)
        note.addView(B2.t(ctx, "الأنماط دي هي نفسها اللي بتشتغل وقت الأذان، والشاشة بتعرضها وتجرّبها بس.", 11.5f, B2.MUTED))
        for (p in PK.FIVE) {
            val pattern = AdhanHaptics.pattern(p)
            val desc = pattern.drop(1).chunked(2).joinToString(" · ") { part ->
                PK.n(ctx, (part.firstOrNull() ?: 0L).toInt()) + " مللي"
            }
            val row = B2.row(ctx, GlyphKind.VIBRATE, p, desc)
            row.setOnClickListener {
                val ok = AdhanHaptics.vibrate(ctx, p)
                if (!ok) Toast.makeText(ctx, "الجهاز ما هزّش — يمكن مفيش هزّاز أو الإذن مقفول", Toast.LENGTH_SHORT).show()
            }
            note.addView(row)
            PK.hr(ctx, note, 2, 2)
        }
        note.addView(B2.button(ctx, "جرّب الخمسة ورا بعض", primary = false) {
            PK.FIVE.forEachIndexed { i, p -> handler.postDelayed({ AdhanHaptics.vibrate(ctx, p) }, i * 1400L) }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "وميض الكاميرا", onDark = true))
        val fCard = B2.card(ctx, 12, 10, 14)
        col.addView(fCard)
        fCard.addView(B2.t(ctx, "الفلاش بيتومض بعدد مرات تختاره — علامة بصرية بدل الصوت.", 11.5f, B2.MUTED))
        val fRow = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        for (n in intArrayOf(2, 3, 5)) {
            // ٢٦ ديسمبر ٢٠٢٦ — الزرار ده جوّه كارت **كريمي**، و`SURFACE` بيساوي خلفية الشاشة
            // (كحلي)، فالحبر المحسوب كان `TITLE` = كريمي على كريمي = ١٫١:١ (٣ أزرار فاضية
            // على الشاشة دي). الحبر بيتثبّت هنا صراحةً لحد ما ستاك الأسطح يدخل.
            PK.addW(fRow, B2.button(ctx, PK.n(ctx, n) + " ومضات", primary = false, ink = B2.INK) { flash(n) }, 1f, if (n == 2) 0 else 6)
        }
        fCard.addView(fRow)

        col.addView(B2.section(ctx, "بطاقة مرئية كبيرة"))
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, LocalDate.now())
        val next = com.daftari.app.prayer.PrayerEngine.nextPrayer(prefs)
        val big = B2.card(ctx, 12, 18, 16)
        col.addView(big)
        big.addView(B2.t(ctx, if (next == null) "—" else next.first, 46f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        big.addView(B2.t(ctx, if (next == null) "مفيش صلاة قادمة" else PK.time(ctx, next.second.time), 34f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        big.addView(B2.t(ctx, "الصلاة القادمة · " + com.daftari.app.prayer.PrayerEngine.cityLabel(prefs), 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        for (p in PK.FIVE) {
            val d = t[p] ?: continue
            big.addView(B2.statRow(ctx, p, com.daftari.app.prayer.PrayerEngine.fmt(prefs, p, d)))
        }

        col.addView(B2.note(ctx, "الاهتزاز والوميض الاتنين موصولين بالأذان، ولكل واحد مفتاح تشغيل."))
    }
}
