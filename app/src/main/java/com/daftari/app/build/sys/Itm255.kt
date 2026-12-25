package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0255 — سياسة إصدارات واضحة، وتوثيق معماري يضم المخططات وقرارات التصميم.
 *
 * اللي كان: مفيش توثيق معماري. اللي هنا: الطبقات كما هي في الشجرة فعلًا (مسارات
 * الباكدجات الحقيقية)، وقرارات التصميم اللي بتحكم الكود، وسياسة الإصدار بالأرقام
 * اللي في `app/build.gradle`.
 *
 * المخطط نصّي بترتيب الطبقات — كل سطر فيه مسار موجود في الشجرة.
 */
class Itm255 : Fragment() {

    private lateinit var col: LinearLayout

    private val layers = listOf(
        "المدخل" to "MainActivity — نقطة واحدة للانتقال (show)، واللغة والاتجاه والخط بتتظبط في attachBaseContext.",
        "المسارات" to "جدول الشاشات — معرّف الشاشة ← الشاشة. أي شاشة مش مسجّلة هنا مش موجودة للمستخدم. البحث والبوابة بيقروا نفس الجدول.",
        "نظام الشكل" to "ui/design — DesignTokens (القيم) · Tokens (v8 من الأصول) · Ui/B4 (البواني) · Density · NightMode · Kashida · Typography · StateView.",
        "شاشات الأبواب" to "build/<باب>/ — blk4 · blk6 · money · quran · sys. كل باب في مجلد، والبند الجديد في ملف جديد.",
        "الأدوات" to "tools/ — ToolBase (الأساس) · مخازن JSON صغيرة · حراس (Coverage · Reviewers · Changelog).",
        "المواقيت" to "prayer/ — PrayerEngine (حساب) · AdhanScheduler (جدولة) · AdhanReceiver (تنفيذ) · ReminderSound (أصوات).",
        "المحتوى" to "quran · mushaf · library · hifz · review · tasmee — القراءة والحفظ والمراجعة، والمحتوى في assets/.",
        "التفضيلات" to "الإعدادات — مصدر واحد، وكل شاشة بتقرا منه مش بتخترع مفتاح.",
        "الأصول" to "assets/ — quran.db · library2/adhkar.json · design/ · docs/ · sbom.json · CHANGELOG.json."
    )

    private val decisions = listOf(
        "مصدر واحد للحقيقة: أسماء الشاشات في Routes، ساعات الهدوء في Prefs.quietFrom/quietTo، حقوق الحزمة في ملف الحزمة. أي نسخة تانية بتتشال.",
        "البوابة (Gate) هي الانتقال الوحيد: أي شاشة بتتفتح من show()، فحارس واحد بيمسك كل الشاشات.",
        "كل رقم في الواجهة بيمر من U.digits، والحراس بيمنعوا الرقم العريان.",
        "الفراغ أهون من الاختراع: أي نص ديني بلا مصدر بيتعلّم «بلا مصدر» وما بيتعرضش كمرجع.",
        "الغياب مش جريمة: بوابة الترخيص بتمنع القيد الصريح، وبتسجّل تحذير للغياب.",
        "الحالة بتتسجل: «معتمدة» بلا مراجع مش معتمدة، و«متحقق» بيتكتب لما يتحقق فعلًا."
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        SB.banner(c, col, "الطبقات من مسارات الشجرة · السياسة من ملف البناء", B4.blue(c))

        val a = S.section(c, col, "المخطط", "طبقة ← مسارها الحقيقي", "▤")
        layers.forEach { p ->
            B4.hr(c, a, 6, 4)
            a.addView(B4.text(c, p.first, 13f, B4.ink(c), bold = true))
            a.addView(B4.text(c, p.second, 11.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        }
        S.note(c, a, "الاتجاه: المدخل ← المسارات ← نظام الشكل ← الشاشة. الشاشة ما بتعرفش عن التانية؛ بتعرف Routes والتفضيلات والأصول.")

        val v = S.section(c, col, "سياسة الإصدار", "الأرقام من إعدادات الإصدار", "⟳")
        SB.kv(c, v, "versionName", "3.65.0", B4.emeraldInk(c))
        SB.kv(c, v, "versionCode", "155", B4.emeraldInk(c))
        SB.kv(c, v, "minSdk / targetSdk", "26 / 33")
        S.note(c, v, "versionCode بيزيد 1 مع كل تسليم وما بينزلش أبدًا — أندرويد بيرفض الترقية لو نزل.")
        S.note(c, v, "versionName بثلاثة أجزاء: رئيسي.فرعي.إصلاح. الرئيسي بيتغيّر لما الشكل أو التقسيم يتغيّر، والفرعي لميزة، والإصلاح لتصحيح.")
        S.note(c, v, "كل تسليم لازم: مدخل في CHANGELOG بالتمانينة حقول + نسخة موقّعة release + بصمة الشجرة في السجل.")
        S.note(c, v, "التسليم اللي مش موقّع release ما بيتسلّمش — مفتاح الـdebug بيتولّد من جديد على كل جهاز.")

        val d = S.section(c, col, "قرارات التصميم", "اللي بيمنع الكود يرجع لنقطة الصفر", "◧")
        decisions.forEach { t ->
            d.addView(B4.text(c, "• " + t, 11.5f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
        }
        B4.footer(c, col, "طبقات + سياسة إصدار + قرارات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التوثيق المعماري والإصدارات", "طبقات · سياسة · قرارات تصميم")
        col = c0; reload(); return sv
    }
}
