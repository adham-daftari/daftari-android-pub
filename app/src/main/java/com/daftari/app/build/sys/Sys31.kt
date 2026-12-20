package com.daftari.app.build.sys

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import kotlin.math.roundToInt

/**
 * SYS-31 — تخصيص درجة الحركة والمؤثرات.
 *
 * المشكلة اللي البند بيقولها: «reduceMotion موجود كمفتاح واحد؛ درجة حركة متغيّرة لأ».
 * الحل هنا: أربع درجات (٠..٣) بمفتاح محفوظ، ومعامل مدة بيقراه أي كود بيسأل
 * [SysBMotion.dur]. درجة ٠ معناها فوري — وده نفس معنى `Prefs.reduceMotion`،
 * فالاتنين بيمشوا في نفس الاتجاه ومش بيتخانقوا: لو «تقليل الحركة» شغّال، كل
 * المدد بتبقى صفر مهما كانت الدرجة.
 *
 * الحد اللي على الباب: `Gate.still` و`TouchFx` و`MeshDrawable` ملفات مش بتاعتي،
 * فربطهم بـ[SysBMotion.dur] شغل صاحبهم. الشاشة بتقول ده صريح للمستخدم.
 */
object SysBMotion {

    const val KEY = "s31_degree"

    private val LABELS = listOf("بلا حركة", "هادئ", "عادي", "حيوي")
    private val FACTOR = doubleArrayOf(0.0, 0.6, 1.0, 1.4)

    fun degree(c: Context): Int = S.prefs(c).getInt(KEY, 2).coerceIn(0, 3)

    fun setDegree(c: Context, d: Int) { S.prefs(c).putInt(KEY, d.coerceIn(0, 3)) }

    fun label(c: Context): String = LABELS[degree(c)]

    fun factor(c: Context): Double = FACTOR[degree(c)]

    /** الحركة متوقفة؟ الدرجة صفر أو «تقليل الحركة» في النظام. */
    fun still(c: Context): Boolean = try {
        degree(c) == 0 || com.daftari.app.data.Prefs(c).reduceMotion
    } catch (e: Throwable) { degree(c) == 0 }

    /** مدة معدّلة بالدرجة — الصفر معناه فوري. */
    fun dur(c: Context, base: Int): Int = if (still(c)) 0 else (base * factor(c)).roundToInt()
}

class Sys31 : Fragment() {

    private lateinit var col: LinearLayout

    private val anims = listOf(
        "انتقال بين شاشتين" to 250,
        "فتح بطاقة البوابة" to 280,
        "نبض الزر" to 90,
        "تمرير سلس" to 200
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val d = SysBMotion.degree(c)
        val reduce = com.daftari.app.data.Prefs(c).reduceMotion
        val still = SysBMotion.still(c)

        if (reduce) SB.banner(c, col, "«تقليل الحركة» في إعدادات النظام شغّال — كل المدد صفر مهما اخترت هنا.", B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "درجة الحركة", "أربع درجات، والاختيار محفوظ على الجهاز", "◉")
        s.addView(S.seg(c, listOf("بلا حركة", "هادئ", "عادي", "حيوي"), d) { SysBMotion.setDegree(c, it); reload() })
        SB.kv(c, s, "الدرجة", SysBMotion.label(c) + " — " + SB.n(c, d.toLong()) + " من " + SB.n(c, 3L), B4.gold(c))
        SB.kv(c, s, "معامل المدة", SB.f(c, "×%.1f", SysBMotion.factor(c)))
        SB.kv(c, s, "المدد دلوقتي", if (still) "فورية (صفر)" else "بتتعدّل بالمعامل", if (still) B4.ok(c) else B4.ink(c, B4.Pal.NEW))

        val t = S.section(c, col, "المدد المحسوبة", "قبل وبعد — من نفس المعامل", "▤")
        anims.forEach { (name, base) ->
            val now = SysBMotion.dur(c, base)
            SB.kv(c, t, name, SB.n(c, base.toLong()) + " ms ← " + SB.n(c, now.toLong()) + " ms", if (now == 0) B4.ok(c) else B4.ink(c, B4.Pal.NEW))
        }
        S.note(c, t, "المدد دي مقاسة من الدرجة المختارة، مش أرقام مكتوبة. أي شاشة بتسأل SysBMotion.dur بتاخد نفس القيمة.")

        val demo = S.section(c, col, "معاينة حيّة", "شغّل وشوف المدة بنفسك", "▦")
        val frame = FrameLayout(c).apply {
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 64))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 14)
        }
        val box = View(c).apply { background = B4.rounded(c, B4.goldFill(c), 10) }
        frame.addView(box, FrameLayout.LayoutParams(B4.dp(c, 26), B4.dp(c, 26)).apply { gravity = Gravity.CENTER_VERTICAL })
        demo.addView(frame)
        val ms = SysBMotion.dur(c, 250)
        SB.action(c, demo, if (ms == 0) "المدة صفر — الشريط بينتقل فورًا" else "شغّل المعاينة (" + SB.n(c, ms.toLong()) + " ms)", true) {
            val target = (frame.width - B4.dp(c, 34)).toFloat()
            box.translationX = 0f
            if (ms <= 0) {
                box.translationX = if (target > 0f) target else B4.dp(c, 180).toFloat()
            } else {
                box.animate().translationX(if (target > 0f) target else B4.dp(c, 180).toFloat())
                    .setDuration(ms.toLong()).setInterpolator(DecelerateInterpolator()).start()
            }
        }

        val fx = S.section(c, col, "المؤثرات", "مفتاح لكل مؤثر — مش حزمة واحدة", "✦")
        val p = com.daftari.app.data.Prefs(c)
        B4.row(c, fx, "أثر اللمس البصري", "تموّج ونجمة عند الضغط", B4.toggle(c, p.touchFx))
        fx.getChildAt(fx.childCount - 1).setOnClickListener {
            p.touchFx = !p.touchFx; reload()
        }
        B4.row(c, fx, "نسيج المشربية المائل", "بيتحرك مع ميل الجهاز", B4.toggle(c, p.meshTilt))
        fx.getChildAt(fx.childCount - 1).setOnClickListener {
            p.meshTilt = !p.meshTilt; reload()
        }
        S.note(c, fx, "المؤثرات دي بتتقرا من `Prefs` الحقيقي، فإطفاؤها هنا بيلغيها في الشاشات اللي بتستخدمها.")

        val gap = S.section(c, col, "اللي لسه بره الباب", "بصراحة", "⚑")
        S.note(c, gap, "الشاشات اللي بتحرّك نفسها بنفسها (Gate · TouchFx · MeshDrawable) ملفات مش ملك الباب ده. لازم صاحبها يبدّل المدة الثابتة بـ SysBMotion.dur(c, …) عشان الدرجة تتحكم فيها. الدرجة والمعامل جاهزين للنداء.")
        B4.footer(c, col, "الدرجة محفوظة على جهازك وبتتطبّق من نفس المعامل")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "درجة الحركة والمؤثرات", "أربع درجات ومعامل مدة واحد")
        col = c0; reload(); return sv
    }
}
