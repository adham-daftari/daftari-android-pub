package com.daftari.app.build.blk6

import android.content.Context
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.data.packs.PackKind
import com.daftari.app.data.packs.PackState
import java.time.LocalDate
import java.util.Locale

/**
 * عدة الحزمة ٦: الأرقام والوحدات والكلمات المشتركة بين الشاشات التلاتة.
 *
 * قاعدة واحدة بتحكم الملف ده: **مفيش رقم مكتوب جوه نص واجهة**. كل رقم بيتبني هنا، وبيمر على
 * `U.digits` بالراية اللي جاية من إعداد المستخدم (`Prefs.arabicDigits`)، فالافتراضي غربي زي
 * ما المستخدم قرر، والهندي اختيار.
 */
object B6 {

    fun arabic(c: Context): Boolean = try { Prefs(c).arabicDigits } catch (e: Throwable) { false }

    fun digits(c: Context, s: String): String = U.digits(s, arabic(c))

    fun num(c: Context, n: Int): String = digits(c, n.toString())
    fun num(c: Context, n: Long): String = digits(c, n.toString())

    /** حجم مقروء. التحويل كله في [U.size] — نسخة واحدة، والإعداد من الـ`Context`. */
    fun bytes(c: Context, bytes: Long): String = U.size(bytes, arabic(c))

    fun pct(c: Context, p: Int): String = digits(c, p.coerceIn(0, 100).toString()) + "٪"

    fun join(vararg parts: String?): String = parts.filter { !it.isNullOrBlank() }.joinToString(" · ")

    fun today(c: Context): String = U.gregorian(LocalDate.now(), arabic(c))

    /** سرعة النقل: حجم في الثانية. */
    fun speed(c: Context, bytesPerSecond: Long): String = bytes(c, bytesPerSecond) + "/ث"

    /** الوقت المتبقي بصيغة مقروءة، ومن غير «0 دقيقة» وهي فاضية. */
    fun eta(c: Context, seconds: Long): String = when {
        seconds <= 0L -> "ثوانٍ"
        seconds < 60L -> num(c, seconds) + " ث"
        seconds < 3600L -> num(c, seconds / 60L) + " د"
        else -> num(c, seconds / 3600L) + " س " + num(c, (seconds % 3600L) / 60L) + " د"
    }
}

/** إجراء واحد لكل حالة حزمة. القرار بحت ومختبر من غير أندرويد. */
enum class PackAction { DOWNLOAD, UPDATE, RESUME, RETRY, FREE_SPACE, WAIT_WIFI, REMOVE, NONE }

/**
 * الحالات اللي `PackIndex` بيطلعها (عشر حالات) وإيه اللي المستخدم بيعمله في كل واحدة.
 * الشاشة مابتخترعش حالة: كل صف بياخد حالته من الفهرس بالحرف.
 */
object DownloadsModel {

    fun actionFor(state: PackState): PackAction = when (state) {
        PackState.INSTALLED -> PackAction.REMOVE
        PackState.BUNDLED -> PackAction.NONE
        PackState.UPDATE_AVAILABLE -> PackAction.UPDATE
        PackState.MISSING -> PackAction.DOWNLOAD
        PackState.NOT_PUBLISHED -> PackAction.NONE
        PackState.INCOMPATIBLE -> PackAction.NONE
        PackState.CORRUPT -> PackAction.RETRY
        PackState.NEEDS_SPACE -> PackAction.FREE_SPACE
        PackState.PAUSED -> PackAction.RESUME
        PackState.WAITING_FOR_WIFI -> PackAction.WAIT_WIFI
        PackState.VOLUME_MISSING -> PackAction.NONE
    }

    fun stateLabel(state: PackState): String = when (state) {
        PackState.INSTALLED -> "محمّل"
        PackState.BUNDLED -> "مع التطبيق"
        PackState.UPDATE_AVAILABLE -> "فيه تحديث"
        PackState.MISSING -> "مش محمّل"
        PackState.NOT_PUBLISHED -> "لسه مش منشورة"
        PackState.INCOMPATIBLE -> "صيغة أحدث من التطبيق"
        PackState.CORRUPT -> "الملف تالف"
        PackState.NEEDS_SPACE -> "مساحة غير كافية"
        PackState.PAUSED -> "التحميل متوقف"
        PackState.WAITING_FOR_WIFI -> "مستني واي فاي"
        PackState.VOLUME_MISSING -> "الذاكرة مش موجودة"
    }

    fun kindLabel(kind: PackKind): String = when (kind) {
        PackKind.MUSHAF_PAGES -> "صور المصحف"
        PackKind.MUSHAF_WORDS -> "إحداثيات كلمات المصحف"
        PackKind.RECITATION_AUDIO -> "تلاوة"
        PackKind.ADHKAR_AUDIO -> "صوت الأذكار"
        PackKind.TAFSIR -> "تفسير"
        PackKind.HADITH -> "حديث"
        PackKind.LIBRARY -> "كتب المكتبة"
        PackKind.FATWA -> "فتاوى"
        PackKind.QURAN_TEXT -> "نص المصحف"
        PackKind.OTHER -> "محتوى"
    }

    /** الزرار اللي بيتعرض. `null` معناه مفيش إجراء، والصفر بيبان في السطر التفسيري. */
    fun actionLabel(action: PackAction): String? = when (action) {
        PackAction.DOWNLOAD -> "تنزيل"
        PackAction.UPDATE -> "تحديث"
        PackAction.RESUME -> "استئناف"
        PackAction.RETRY -> "إعادة التنزيل"
        PackAction.FREE_SPACE -> "افرج مساحة"
        PackAction.WAIT_WIFI -> "كمّل على بيانات الجوال"
        PackAction.REMOVE -> "حذف"
        PackAction.NONE -> null
    }

    /**
     * الجملة اللي تحت اسم الحزمة: من الحالة نفسها، مش من تخمين.
     * `library` محمّل وفهرسه لسه بيتبني: الحالة حقيقية (المكتبة بتقرا الكتب وتفهرسها بعد التنزيل)،
     * فبتتقال صريح بدل ما الحزمة تبان «خلصت» وهي لسه بتشتغل.
     */
    fun stateNote(state: PackState, indexBuilding: Boolean, libraryPack: Boolean): String = when {
        libraryPack && state == PackState.INSTALLED && indexBuilding ->
            "محمّل، وفهرس المكتبة لسه بيتبني. البحث هيشتغل أول ما يخلص."
        libraryPack && state == PackState.INSTALLED ->
            "محمّل وفهرسه جاهز."
        state == PackState.BUNDLED -> "شغال من نسخة التطبيق. مفيش داعي تنزّل حاجة."
        state == PackState.UPDATE_AVAILABLE -> "النسخة اللي عندك شغالة، وفي أحدث منها."
        state == PackState.INCOMPATIBLE -> "التطبيق أقدم من صيغة الحزمة دي. حدّث التطبيق الأول."
        state == PackState.CORRUPT -> "التحقق فشل. التنزيل من الأول هو الحل."
        state == PackState.NOT_PUBLISHED -> "المحتوى ده لسه ما اتنشرش للتنزيل. التطبيق بيقرا نسخته اللي جواه."
        state == PackState.NEEDS_SPACE -> "الجهاز مش فيه مساحة كفاية. افرج مساحة وبعدين جرّب تاني."
        state == PackState.PAUSED -> "الملف الجزئي محفوظ، والاستئناف بيكمّل من مكانه."
        state == PackState.WAITING_FOR_WIFI -> "الحزمة كبيرة، والتنزيل مستني شبكة غير محدودة."
        state == PackState.VOLUME_MISSING -> "الذاكرة اللي كانت عليها مش مركّبة دلوقتي."
        else -> ""
    }
}
