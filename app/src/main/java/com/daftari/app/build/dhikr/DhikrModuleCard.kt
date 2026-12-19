package com.daftari.app.build.dhikr

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0480 — بطاقة وحدة (Module Card).
 *
 * لكل وحدة في باب الصلاة والأذكار: الصلاحيات اللي بتطلبها · البيانات اللي بتخزّنها ·
 * الترخيص · الاعتماديات · واللي محتاج يوصلي من ملفات.
 *
 * **قاعدة البند:** «لا تخترع ملفًا ناقصًا، اذكره في القائمة». فكل وحدة ليها سطر «محتاج»
 * مكتوب فيه الناقص بالحرف، ولو مفيش ناقص مكتوب «مفيش». والبطاقة بتتصدّر كنص يتشارك.
 */
class DhikrModuleCard : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    private data class Card(
        val name: String, val perms: String, val data: String, val licence: String,
        val deps: String, val needs: String
    )

    private val cards = listOf(
        Card("تتبّع الصلوات والسنن والقضاء",
            "مفيش",
            "سجل صلوات (تاريخ · صلاة · وقت التسجيل) · سنن · عدّادات قضاء · أيام إيقاف",
            "كود داخلي (بلا مكتبة)",
            "مواقيت الصلاة جوه التطبيق · مخزن الباب الخاص",
            "مفيش"),
        Card("صلاتي مع الدراسة والعمل",
            "مفيش",
            "ارتباطات (اسم · من · إلى)",
            "كود داخلي",
            "مواقيت الصلاة · مهامك وتذكيراتها",
            "مفيش"),
        Card("عادة مربوطة بصلاة",
            "مفيش",
            "عادات · مرساة · إزاحة · أيام سماح · سجل إنجاز",
            "كود داخلي",
            "مواقيت الصلاة · مهامك · منبّهات النظام",
            "مفيش"),
        Card("عدّاد الركعات الذكي",
            "VIBRATE (مفعّل)",
            "عدّاد ركعات + سجل (تاريخ · صلاة · فرض/سنة · عدد)",
            "كود داخلي",
            "حساس القرب في الجهاز",
            "مفيش"),
        Card("إتاحة للصم",
            "CAMERA (مفعّل) · VIBRATE (مفعّل)",
            "مفيش بيانات محفوظة",
            "كود داخلي",
            "فلاش الكاميرا · أنماط الاهتزاز",
            "الوميض مع الأذان — موصول"),
        Card("منبّه الفجر بمهمة",
            "CAMERA (مسح QR) · VIBRATE",
            "مهام مكتملة (وقت)",
            "كود داخلي · مولّد QR (رخصة Apache-2.0)",
            "الأذكار المعتمدة · عدّاد خطوات الجهاز",
            "مفيش — الشاشة بتفتح فوق القفل، والكاميرا والإشعارات بتتطلب وقت الاستخدام"),
        Card("السجل الخاص",
            "مفيش",
            "مشفّر بمفتاح جوه خزنة الجهاز: تواريخ بدء وأيام محددة · وغير مشفّر: تواريخ إيقاف مجرّدة",
            "كود داخلي · تشفير النظام",
            "قفل الجهاز · دفتر الصلوات بيقرا التواريخ",
            "محتوى الأحكام (مصدر)"),
        Card("مرصد الفجر والشفق + دفتر الرصد",
            "مفيش",
            "رصدات (تاريخ · فجر/شفق · دقيقة · صفاء · ملاحظة)",
            "كود داخلي · معادلات فلكية عامة",
            "إحداثيات موقعك",
            "مفيش"),
        Card("الفدية والكفارات وزكاة الفطر",
            "مفيش",
            "أعداد وقيم إدخال المستخدم",
            "كود داخلي",
            "—",
            "مراجعة الأعداد على نص الآيات (مصدر متخصص)"),
        Card("الخلفية الحيّة",
            "مفيش",
            "مفيش بيانات",
            "كود داخلي",
            "مواقيت الصلاة · إعداد تقليل الحركة",
            "تركيب في الرئيسية — لسه ما اتعملش"),
        Card("المخطط الموحّد وحارس الاعتماد",
            "مفيش",
            "مفيش (بيقرا الحزم)",
            "كود داخلي",
            "حزمة الأذكار المعتمدة",
            "حقل اعتماد في مخازن المكتبة — لسه ما اتعملش"),
        Card("مكتبتي (مذكرات/قوائم/لاحقًا)",
            "مفيش (المشاركة بملف من الجهاز)",
            "دفاتر محلية بتتصدّر ملف",
            "كود داخلي",
            "مشاركة الملفات · روابط الكتب",
            "مفيش"),
        Card("أنواع الإشعارات (12)",
            "POST_NOTIFICATIONS (مفعّل) · SCHEDULE_EXACT_ALARM (مفعّل)",
            "حالة ووقت كل نوع",
            "كود داخلي",
            "منبّهات النظام · إعداداتك",
            "مسارات الأنواع التمانية — موصولة"),
        Card("مركز السفر",
            "مفيش",
            "قائمة تجهيز",
            "كود داخلي",
            "حساب القبلة · مواقيت الصلاة · الأذكار المعتمدة",
            "أحكام القصر والجمع (مصدر)"),
        Card("ملصقات البيت",
            "مفيش",
            "مفيش",
            "كود داخلي · مولّد QR (رخصة Apache-2.0)",
            "أذكار الأماكن من الحزمة المعتمدة",
            "مفيش"),
        Card("مصحف القيام",
            "مفيش",
            "خطة ليلية (تاريخ · أجزاء · إنجاز)",
            "كود داخلي",
            "قارئ المصحف ونصه",
            "مفيش"),
        Card("السبحة الخفية",
            "VIBRATE (موجود)",
            "عدّاد واحد + هدف",
            "كود داخلي",
            "أزرار الصوت",
            "مفيش"),
        Card("مناسباتي الهجرية",
            "مفيش",
            "مناسبات (اسم · شهر/يوم هجري · تنبيه قبلها)",
            "كود داخلي",
            "التاريخ الهجري · مهامك · منبّهات النظام",
            "مفيش"),
        Card("تنفّس بإيقاع الذكر",
            "مفيش",
            "مفيش (إعدادات الجلسة فقط)",
            "كود داخلي",
            "الأذكار المعتمدة",
            "مفيش"),
        Card("العشر الأواخر",
            "مفيش",
            "تتبّع 4 أفعال × 10 ليالي",
            "كود داخلي",
            "التاريخ الهجري",
            "فضائل وأدعية الاعتكاف (مصدر)"),
        Card("حلقة الذكر بلا إنترنت",
            "مفيش",
            "حلقة (أسماء · دور · عدّ)",
            "كود داخلي",
            "—",
            "مزامنة بين الأجهزة — محتاجة مكتبة اتصال قريب وأذونات، ولسه ما اتعملتش"),
        Card("عدّاد BLE",
            "BLUETOOTH_SCAN · BLUETOOTH_CONNECT (مفعّلين)",
            "مفيش",
            "كود داخلي",
            "بلوتوث الجهاز",
            "طلب إذن البلوتوث وقت الاستخدام — لسه ما اتعملش")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "بطاقة الوحدة", "صلاحيات · بيانات · تراخيص · اعتماديات · الناقص")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "بطاقة الوحدة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "صلاحيات · بيانات · تراخيص · اعتماديات · الناقص", 11f, B2.SUB, center = true))

        val missing = cards.count { it.needs != "مفيش" }
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "وحدات موثّقة", DK.n(ctx, cards.size), big = true))
        card.addView(B2.statRow(ctx, "فيها ناقص معلن", DK.n(ctx, missing)))
        card.addView(B2.t(ctx, "كل وحدة ليها سطر «محتاج». اللي مكتوب «مفيش» معناه مفيش ملف ناقص — مش معناه إن المحتوى الديني جاهز.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        for (c in cards) {
            val cc = B2.card(ctx, 12, 10, 13)
            col.addView(cc)
            val head = DK.hrow(ctx)
            head.addView(B2.t(ctx, c.name, 15f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, if (c.needs == "مفيش") "مكتملة" else "ناقص", c.needs == "مفيش"))
            cc.addView(head)
            cc.addView(B2.t(ctx, "الصلاحيات: " + c.perms, 11.5f, B2.INK).apply { setPadding(0, B2.dp(ctx, 6), 0, 0) })
            cc.addView(B2.t(ctx, "البيانات: " + c.data, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
            cc.addView(B2.t(ctx, "الترخيص: " + c.licence, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
            cc.addView(B2.t(ctx, "الاعتماديات: " + c.deps, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
            cc.addView(B2.t(ctx, "محتاج: " + c.needs, 11.5f, if (c.needs == "مفيش") B2.MUTED else 0xFF9B2C2C.toInt(), bold = c.needs != "مفيش").apply {
                setPadding(0, B2.dp(ctx, 3), 0, 0)
            })
        }

        col.addView(B2.button(ctx, "صدّر البطاقات نصًا") {
            try {
                val sb = StringBuilder()
                sb.append("بطاقة وحدة — باب الصلاة والأذكار\n\n")
                for (c in cards) {
                    sb.append("• ").append(c.name).append("\n")
                    sb.append("  الصلاحيات: ").append(c.perms).append("\n")
                    sb.append("  البيانات: ").append(c.data).append("\n")
                    sb.append("  الترخيص: ").append(c.licence).append("\n")
                    sb.append("  الاعتماديات: ").append(c.deps).append("\n")
                    sb.append("  محتاج: ").append(c.needs).append("\n\n")
                }
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "بطاقة وحدة")
                    putExtra(Intent.EXTRA_TEXT, sb.toString())
                }
                ctx.startActivity(Intent.createChooser(i, "شارك البطاقات"))
            } catch (e: Throwable) { Toast.makeText(ctx, "تعذّرت المشاركة", Toast.LENGTH_SHORT).show() }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.note(ctx, "الصلاحيات المعلَّمة «موجود» موجودة فعلًا. اللي معلَّم «ناقص» لسه ما اتضافش، والشاشة ما بتقدرش تضيفه لوحدها."))
    }
}
