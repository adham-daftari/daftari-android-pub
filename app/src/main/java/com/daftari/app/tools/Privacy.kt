package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.ui.design.Ui
import java.io.File

/** v10-17 + v10-20: لوحة الخصوصية وسجل موثوقية الأذان — كل شيء محلي */
class PrivacyScreen : ToolScreen() {
    private fun human(line: String): String = humanEvent(line)

    override val screenTitle = "الخصوصية والسجل"
    override fun render(ctx: Context, col: LinearLayout) {
        val p = Ui.card(ctx); p.addView(Ui.heading(ctx, "خصوصيتك"))
        p.addView(Ui.body(ctx, "• لا حسابات ولا تسجيل دخول.\n• لا إعلانات ولا تتبّع ولا تحليلات.\n• كل بياناتك (صلواتك ومهامك ومذكراتك وأموالك) محفوظة على جهازك فقط وتدخل في النسخة الاحتياطية التي تصنعها بنفسك.\n• لا يغادر جهازك شيء إلا بطلب منك، وفي سبع حالات محدَّدة لا غير:\n  1. البحث عن أقرب مسجد يسأل خريطة OpenStreetMap بموقعك لحظتها فقط.\n  2. الاستماع لتلاوة بالإنترنت يتصل بخادم التلاوة عند ضغطك زر التشغيل.\n  3. حلقات البودكاست تُجلب من خلاصات RSS التي تضيفها أنت.\n  4. الملف الصوتي الذي تلصق رابطه يُحمَّل من العنوان الذي كتبته أنت.\n  5. تنزيل حزم الواجهة يجلب ملفاتها من العنوان المحدَّد للحزمة عند طلبه منك.\n  6. تنزيل نموذج التلاوة يجيبه من huggingface.co.\n  7. صوت التذكير يجيبه من mp3quran.net.\n  كل السبع طلبات قراءة فقط، ومفيش واحدة فيهم بتبعت اسمك ولا موقعك ولا أي حاجة عنك.", 14f))
        col.addView(p)

        val s = Ui.card(ctx); s.addView(Ui.heading(ctx, "حالة الحماية"))
        // **الفاصل مش السطر** (من `batch47`). كل عطل = سطر تاريخ + stack trace + `----`،
        // فعدّ الأسطر كان بيعدّ الـstack كأنه أعطال — عطل واحد بيتقري ٣٠–٦٠.
        val crashes = try { File(ctx.filesDir, "crash.log").readLines().count { it.trim() == "----" } } catch (e: Throwable) { 0 }
        s.addView(Ui.body(ctx, "وضع الأمان: " + (if (CrashGuard.safeMode(ctx)) "مفعّل (إقفالات متكررة سابقة، سيُرفع بعد دقيقة استقرار)" else "غير مفعّل") + " PROBE Doors.kt:DoorFragment", 14f))
        s.addView(Ui.body(ctx, if (crashes == 0) "سجل الأعطال: لا سطور محفوظة على جهازك."
            else "سجل الأعطال: " + com.daftari.app.ArCount.count(crashes.toLong(), "سطر واحد محفوظ", "سطران محفوظان", "أسطر محفوظة", "سطرًا محفوظًا", com.daftari.app.data.Prefs(ctx).arabicDigits) + " على جهازك.", 14f))
        col.addView(s)

        val l = Ui.card(ctx); l.addView(Ui.heading(ctx, "سجل موثوقية الأذان والتنبيهات"))
        l.addView(Ui.muted(ctx, "آخر الأحداث المسجلة محليًا (وقت استقبال المنبّهات). يساعدك التأكد أن الأذان عمل في وقته."))
        val lines = try { File(ctx.filesDir, "events.log").readLines().takeLast(15).reversed() } catch (e: Throwable) { emptyList() }
        if (lines.isEmpty()) l.addView(Ui.muted(ctx, "لا أحداث مسجلة بعد. هنا تظهر أحداث الأذان والمنبّهات والتذكيرات التي يسجّلها التطبيق — مش كل إشعار يصلك."))
        else lines.forEach { l.addView(Ui.body(ctx, human(it), 13f)) }
        // **بيسأل الأول.** كان بيمسح بضغطة واحدة، و`CorrectionsScreen` بيسأل قبل نفس نوع
        // المسح — نمط واحد للتطبيق، والإلغاء هو الافتراضي.
        l.addView(Ui.button(ctx, "مسح السجل") {
            com.daftari.app.ui.design.Dlg.build(ctx)
                .setTitle("متأكد؟")
                .setMessage("سيُمسح سجل الأحداث من جهازك، ولن تتمكن من استرجاعه.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("امسح") { _, _ ->
                    try { File(ctx.filesDir, "events.log").delete() } catch (e: Throwable) { CrashGuard.log(e) }
                    draw()
                }
                .show()
        })
        col.addView(l)
    }
}

/**
 * يحوّل سطر السجل الخام إلى جملة عربية مفهومة.
 *
 * **دالة واحدة لشاشتين.** كانت `private` جوه `PrivacyScreen`، و`NotificationsScreen` بيعرض
 * نفس السطور خام — نفس الحدث بيتقري بشكلين حسب الشاشة اللي فتحتها.
 */
internal fun humanEvent(line: String): String {
    val p = line.split(" ", limit = 3)
    if (p.size < 3) return line
    val time = p[1].take(5)
    val rest = p[2]
    val tag = rest.substringBefore(" ")
    val detail = rest.removePrefix(tag).trim()
    val what = when (tag) {
        "adhan" -> "وصل منبّه الأذان"
        "heal" -> "إصلاح تلقائي لملف المصحف"
        "alarm" -> {
            val kind = detail.substringBefore(":")
            val lbl = detail.substringAfter(":", "").trim()
            val base = when (kind) {
                "iqama" -> "تذكير الإقامة"
                "jamaah" -> "تذكير صلاة الجماعة"
                "dhikr" -> "تذكير ذكر"
                "jumuah" -> "تذكير الجمعة"
                "fast" -> "تذكير صيام"
                "phrase" -> "عبارة تذكير"
                "restore" -> "إرجاع وضع الصوت"
                "bar" -> "تحديث الشريط"
                else -> "تذكير مجدول"
            }
            if (lbl.isEmpty()) base else base + " (" + lbl + ")"
        }
        else -> "حدث داخلي"
    }
    return time + " — " + what
}
