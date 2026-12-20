package com.daftari.app.build.sys

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0615 — لكل شاشة: حالة فارغة وحالة خطأ وحالة تحميل، وثلاثة اختبارات،
 * وسطر في CHANGELOG.
 *
 * اللي كان: `S.empty` و`SB.banner` موجودين، بس مفيش عقد واحد — كل شاشة بتعمل
 * الحالات بطريقتها، وبعضها ما بيعملهاش.
 *
 * اللي هنا: **عقد واحد** ([SysBStates]) بثلاث دوال، وشاشة بتعرض الثلاثة حقيقيين
 * (مش صور)، واختبارات في `SysBStatesTest.kt`، وسطر لكل دفعة في
 * `assets/docs/changelog.md`.
 */
object SysBStates {

    /** حالة فارغة: السؤال «إيه اللي المفروض يبقى هنا؟» + الخطوة الجاية. */
    fun empty(c: Context, card: LinearLayout, what: String, next: String) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 12), B4.dp(c, 14), B4.dp(c, 12), B4.dp(c, 14))
            background = B4.dashed(c, B4.soft(c, B4.Pal.NEW))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        box.addView(B4.text(c, what, 13f, B4.ink(c, B4.Pal.NEW), bold = true))
        box.addView(B4.text(c, next, 11.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        card.addView(box)
    }

    /** حالة خطأ: إيه حصل · إيه اللي تعمله · مفيش كلام تقني. */
    fun error(c: Context, card: LinearLayout, what: String, fix: String) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 14, B4.bad(c), 1)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        box.addView(B4.text(c, "ما تمّش: " + what, 12.5f, B4.bad(c), bold = true))
        box.addView(B4.text(c, fix, 11.5f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        card.addView(box)
    }

    /** حالة تحميل: سطر واحد + مفيش دوران لا نهائي. */
    fun loading(c: Context, card: LinearLayout, what: String): View {
        val tv = B4.text(c, "بيحمّل: " + what + "…", 12f, B4.muted(c, B4.Pal.NEW))
        tv.setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
        card.addView(tv)
        return tv
    }

    /** نص الحالة من غير أي كلمة إنجليزي ولا كود. */
    fun friendly(e: Throwable): String {
        val m = e.message ?: ""
        return when {
            m.contains("ENOENT", true) || m.contains("No such file", true) -> "الملف مش موجود في مكانه"
            m.contains("Permission", true) -> "مفيش صلاحية للوصول للملف"
            m.contains("space", true) -> "مفيش مساحة كفاية على الجهاز"
            m.contains("network", true) || m.contains("Unable to resolve host", true) -> "مفيش اتصال بالإنترنت"
            else -> "حصل خطأ غير متوقع"
        }
    }
}

class Itm615 : Fragment() {

    private lateinit var col: LinearLayout
    private var loading = false
    private var showError = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        SB.banner(c, col, "العقد: فارغة · خطأ · تحميل — في كل شاشة", B4.ok(c))

        val s = S.section(c, col, "الثلاث حالات", "حقيقية، مش صور", "◈")
        if (loading) {
            val tv = SysBStates.loading(c, s, "بند تجريبي")
            Handler(Looper.getMainLooper()).postDelayed({
                loading = false
                if (isAdded) reload()
            }, 1200L)
            tv.tag = "loading"
        } else {
            SB.action(c, s, "جرّب حالة التحميل", false) { loading = true; reload() }
        }

        val e = B4.card(c, s, false)
        B4.cardHead(c, e, "حالة فارغة", "مثال حقيقي", "▢")
        SysBStates.empty(c, e, "مفيش بنود لسه", "ابدأ بإضافة بند من الزر فوق")

        val er = B4.card(c, s, false)
        B4.cardHead(c, er, "حالة خطأ", "مثال حقيقي", "⚠")
        if (showError) {
            SysBStates.error(c, er, "قراءة الملف", "اتأكد إن الملف موجود في مكانه وجرّب تاني")
            SB.action(c, er, "شيل الخطأ", false) { showError = false; reload() }
        } else {
            SB.action(c, er, "جرّب حالة الخطأ", false) { showError = true; reload() }
        }

        val f = S.section(c, col, "رسائل الأخطاء", "بلا كود ولا إنجليزي", "⌘")
        // ٢٠ ديسمبر ٢٠٢٦: كان عنوان الصف **اسم كلاس جافا** (FileNotFoundException…)
        // — اسم كود إنجليزي قدام المستخدم، والقسم نفسه عنوانه «بلا كود ولا إنجليزي».
        // العنوان بقى الحالة بالعربي، والقيمة هي الرسالة الودّية.
        val samples = listOf(
            "الملف مش موجود" to java.io.FileNotFoundException("No such file or directory"),
            "مفيش صلاحية للقراءة" to SecurityException("Permission denied"),
            "مساحة الجهاز خلصت" to java.io.IOException("No space left on device")
        )
        for ((label, ex) in samples) SB.kv(c, f, label, SysBStates.friendly(ex), B4.gold(c))

        val t = S.section(c, col, "العقد", "اللي كل شاشة جديدة لازم تعمله", "▤")
        S.note(c, t, "1. فارغة: تقول إيه اللي المفروض يبقى هنا، وإيه الخطوة الجاية — مش «لا يوجد بيانات».")
        S.note(c, t, "2. خطأ: «ما تمّش: كذا» + «إيه اللي تعمله». مفيش stack trace ولا رسالة إنجليزي.")
        S.note(c, t, "3. تحميل: سطر واحد، وبيتشال لما البيانات توصل. مفيش دوران لا نهائي.")
        S.note(c, t, "4. الفحوصات الآلية — 3 اختبارات على الأقل لكل شاشة جديدة.")
        S.note(c, t, "5. سطر في assets/docs/changelog.md.")
        B4.footer(c, col, "فارغة · خطأ · تحميل · اختبارات · سطر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حالات الشاشات", "فارغة وخطأ وتحميل بعقد واحد")
        col = c0; reload(); return sv
    }
}
