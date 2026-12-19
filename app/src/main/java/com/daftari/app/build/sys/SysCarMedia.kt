package com.daftari.app.build.sys

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * ITM-0197 — محرّك وضع السيارة (Android Auto).
 *
 * **إيه اللي هنا:** خدمة وسائط من نوع `MediaBrowserService` من إطار أندرويد نفسه (مفيش مكتبة
 * جديدة ولا اعتماد جديد على `androidx.car`). السيارة بتقرا منها قايمة الملفات الصوتية
 * اللي **سجل التراخيص سمح بتشغيلها** (`SysBAudio.allowedFiles`)، والتشغيل نفسه بيعدّي على
 * بوابة الترخيص `SysBAudio.admit` قبل ما يبدأ. مفيش شبكة هنا: كل ملف محلي في مجلد التطبيق.
 *
 * **إيه اللي مش هنا:** مفيش إرسال بيانات ولا معرّفات ولا تحليلات. ومفيش أي محتوى مكتوب
 * بالإيد — القايمة اللي السيارة بتشوفها هي نفس اللي المستخدم سجّلها بترخيصها.
 *
 * **الاعتماد على البناء:** الخدمة لازم تتعلن في ملف المانيفست مع وصف السيارة. لو الإعلان مش موجود، الشاشة بتقول
 * «مش متاح في النسخة المثبتة» بدل ما تدّعي إنها شغالة — والفحص حقيقي من `PackageManager`.
 */
object SysCarMedia {

    /** جذر شجرة الوسائط اللي السيارة بتقراها. */
    const val ROOT = "daftari_media_root"

    /** الإجراء اللي بيدوّر عليه أندرويد عشان يلاقي خدمة وسائط. */
    const val ACTION = "android.media.browse.MediaBrowserService"

    /** اسم الميتاداتا اللي بتقول لـ Android Auto إن التطبيق فيه وضع وسائط. */
    const val CAR_META = "com.google.android.gms.car.application"

    /** هل فيه خدمة معلنة فعلًا في الحزمة المثبتة؟ سؤال حقيقي لـ`PackageManager`، مش تخمين. */
    fun declared(c: Context): Boolean = try {
        c.packageManager.queryIntentServices(Intent(ACTION), 0).isNotEmpty()
    } catch (e: Throwable) {
        false
    }

    /** هل وصف السيارة (`automotive_app_desc`) معلن؟ من غيرها السيارة ما بتعرفش إن ده تطبيق وسائط. */
    fun carDescPresent(c: Context): Boolean = try {
        val ai = c.packageManager.getApplicationInfo(c.packageName, PackageManager.GET_META_DATA)
        ai.metaData?.containsKey(CAR_META) == true
    } catch (e: Throwable) {
        false
    }

    /** الملفات اللي السيارة هتعرضها — نفس اللي السجل سمح بها، بأسمائها. */
    fun playable(c: Context): List<String> {
        val out = ArrayList<String>()
        try {
            val arr = SysBAudio.allowedFiles(c)
            for (i in 0 until arr.length()) {
                val f = arr.optString(i, "")
                if (f.isNotBlank()) out.add(f)
            }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
        }
        return out
    }

    /** الملف على الجهاز. البحث في مجلد التطبيق بس — مفيش مسار برّه. */
    fun fileOf(c: Context, name: String): java.io.File? = try {
        c.filesDir.walkTopDown().firstOrNull { it.isFile && it.name == name }
    } catch (e: Throwable) {
        null
    }

    /** قواعد الشاشة الآمنة — اللي السيارة بتفرضه، مكتوب للمستخدم بصراحة. */
    val rules: List<Pair<String, String>> = listOf(
        "3 لمسات كتير" to "السيارة بتعرض العنوان والتحكم بس. أي كتابة أو بحث بيقفل وهو ماشي.",
        "الأزرار كبيرة" to "أزرار التشغيل والتنقل بحجم بيسمح باللمسة من غير ما تبص.",
        "الصوت قبل أي حاجة" to "الملف ما بيتشغّلش غير بعد ما بوابة الترخيص توافق عليه."
    )
}
