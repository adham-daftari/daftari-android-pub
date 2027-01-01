package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * سجل الحقوق المشحون (`assets/credits.json` = `credits-final-v3`، قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٥٦).
 *
 * قواعد ثابتة بتحرسها التستات:
 *  - «معلّق» ما يتعرضش كأنه مصدر مؤكد: بيتعرض في قسم **«المصدر قيد التثبيت»** منفصل.
 *  - **صفر لينك فاضي**: لينك بيتعرض بس لما `link_required` و`link_url` موجودين فعلًا.
 *  - **صفر إشعار فاضي**: الإشعار بيتعرض بس لما `notice_required` والنص مش فاضي.
 *  - `render: false` ما بيتعرضش أصلًا (v4: التفسير · الأدب المفرد · المتنان · hisnmuslim).
 *  - الحقول بتتقري من `field_roles` في السجل: `rendered` بس اللي بيترسم، والباقي `internal`.
 *  - «معلّق» و«غير مستخدم» مش مصدر مؤكد: الأولاني بيتعرض في قسم منفصل، والتاني ما بيتعرضش.
 *  - قرارات «النصوص المعدّلة» والبودكاست والسطرين المشروطين **مش قرار الكود** — بتتعرض للمستخدم
 *    من صاحب التطبيق، ما بناخدش فيها قرار هنا.
 */
data class CreditSource(
    val id: String,
    val name: String,
    val what: String,
    /** نص الرخصة للمستخدم (v4: `licence_text_ar`، مفصول عن الملاحظات الداخلية). */
    val licenceText: String,
    /** سطر الالتزام/الشرط للمستخدم. */
    val userNote: String,
    val notice: String,
    val linkUrl: String,
    val status: String,
    /** سطر حقوق المؤلف — بيتعرض فوق نص الرخصة (شرط ٢ في OFL: كل نسخة تحمل إشعار الحقوق). */
    val copyrightLine: String = "",
    /** «نسخة معدَّلة من …» — عشان القارئ ما يفتكرش إن ده الأصل. */
    val modifiedVersion: String = "",
    /**
     * نص الرخصة الكامل كما هو من المصدر (`licence_text`، حقل `rendered` في السجل).
     * كان بيتساب من غير قراءة، فالسطر بيقول «النص الكامل في بطاقة الرخصة أدناه» ومفيش بطاقة
     * (قرار ٢٠٢٦-١٢-١٣ ١٠:٤٧: عنصر hadith-api ياخد نص رخصته زي جيرانه).
     */
    val licenceFull: String = "",
    /**
     * ١ يناير ٢٠٢٧ — **قيد الرخصة ظاهر للمستخدم** (قرار Main). السجل بيعلّم المصادر
     * المقيدة (`licence_restricted`) والمجهولة (`licence_unknown`)؛ والشاشة لازم تقولها،
     * عشان لو التطبيق اتوزّع يبقى معروف إيه اللي يتراجع — من غير فتح ١٠٩ مصادر.
     */
    val restricted: Boolean = false,
    val unknownLicence: Boolean = false,
    val noModification: Boolean = false
) {
    val pending: Boolean get() = status == "معلّق"
    val hasLink: Boolean get() = linkUrl.isNotBlank()
}

object Credits {

    /**
     * تحقّق مسجَّل (2026-12-13) بخصوص صوت الأذان: `res/raw/adhan_full.ogg` **مطابق بالبايت**
     * لملف ويكيميديا كومنز `File:Azan.ogg` (المؤلف Andrewler · CC BY-SA 4.0):
     * الحجم 1,473,809 بايت · المدة 183.484082 ث · sha1 `ada13592b01c12b0128af40035ed7a803e08b563`
     * — وهو نفس الـsha1 اللي بيرجّعه API كومنز. فإسناد `adhan_audio_andrewler` في السجل صحيح،
     * وأي «تصحيح» بيستبدله بتسجيل تاني (ejaz215 · Aaqib Azeez) بيحط إسنادًا غلط مكان إسناد صح.
     * متعيدش الفحص ده من غير ما تعيد قياس الـsha1.
     */
    const val ASSET = "credits.json"
    const val PENDING_TITLE = "المصدر قيد التثبيت"
    const val CONFIRMED_TITLE = "المصادر المؤكدة"
    const val FREE_LINE = "التطبيق مجاني، بلا إعلانات ولا اشتراك."

    fun load(ctx: Context): List<CreditSource> {
        return try {
            val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
            // `field_roles` بيعلن أي حقل `rendered` وأي `internal`؛ بنقراه ومش بنخمّن.
            val roles = js.optJSONObject("field_roles")
            fun rendered(field: String) = roles == null || roles.optString(field, "rendered") == "rendered"
            val arr = js.optJSONArray("sources") ?: return emptyList()
            val out = ArrayList<CreditSource>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val status = o.optString("status_ar").trim()
                // render: false = المحتوى مش بيتشحن ومش بيتعرض (v4: التفسير · الأدب المفرد · المتنان · hisnmuslim).
                if (!o.optBoolean("render", true)) continue
                // «غير مستخدم» = مصدر مش في التطبيق خالص.
                if (status == "غير مستخدم") continue
                val notice = if (rendered("notice_ar")) o.optString("notice_ar").trim() else ""
                // المعلّق ممنوع يظهر له لينك، حتى لو الحقل اتملى (v3 فيها واحد كده).
                // المعلّق ممنوع يظهر له لينك (v4 شالتهم من السجل كمان).
                val link = if (rendered("link_url") && status != "معلّق") o.optString("link_url").trim() else ""
                out.add(
                    CreditSource(
                        id = o.optString("id"),
                        name = o.optString("name_ar").trim(),
                        what = o.optString("what_ar").trim(),
                        // fallback لسجل بيستخدم `licence_ar` بدل `licence_text_ar`.
                        // على السجل المشحون (`credits.json`) الحقل `licence_ar` مش موجود أصلًا
                        // و`licence_text_ar` مليان في ٢٦ من ٣٥ — يعني السطر ده no-op هنا،
                        // وبيشتغل بس لو السجل اتغيّر لصيغة تانية.
                        licenceText = (if (rendered("licence_text_ar")) o.optString("licence_text_ar").trim() else "")
                            .ifBlank { o.optString("licence_ar").trim() },
                        userNote = if (rendered("user_note_ar")) o.optString("user_note_ar").trim() else "",
                        status = status,
                        notice = notice,
                        linkUrl = link,
                        copyrightLine = if (rendered("copyright_line")) o.optString("copyright_line").trim() else "",
                        modifiedVersion = if (rendered("modified_version_ar")) o.optString("modified_version_ar").trim() else "",
                        licenceFull = if (rendered("licence_text")) o.optString("licence_text").trim() else "",
                        restricted = o.optBoolean("licence_restricted", false),
                        unknownLicence = o.optBoolean("licence_unknown", false),
                        noModification = o.optBoolean("no_modification", false)
                    )
                )
            }
            out
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    }

    fun confirmed(ctx: Context): List<CreditSource> = load(ctx).filter { !it.pending }
    fun pending(ctx: Context): List<CreditSource> = load(ctx).filter { it.pending }

    /** «مؤكد بشرط» مجموعة لوحدها — الشرط بيظهر جوه السطر المفتوح (تصميم المصادر v2). */
    fun conditional(ctx: Context): List<CreditSource> = load(ctx).filter { it.status == "مؤكد بشرط" }
    fun plain(ctx: Context): List<CreditSource> = load(ctx).filter { it.status == "مؤكد" }

    /**
     * النواقص المعلومة (`gaps_ar`) — عنوان قبل النقطتين وجسم بعده.
     * **«المطلوب من الباني…» و«الحالة:» بيتشالوا** لأنهم تعليمات داخلية مش كلام للمستخدم
     * (قرار تصميم المصادر v2). قصّ جملة مش قصّ كلمة.
     */
    fun gaps(ctx: Context): List<Pair<String, String>> {
        return try {
            val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("gaps_ar") ?: return emptyList()
            val out = ArrayList<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                var body = arr.optString(i).trim()
                if (body.isEmpty()) continue
                for (mark in listOf("المطلوب من الباني:", "المطلوب:", "الحالة:")) {
                    val k = body.indexOf(mark)
                    if (k > 0) body = body.substring(0, k).trim().trimEnd('،', ' ', '؛', '.')
                }
                if (body.isBlank()) continue
                val cut = body.indexOf(':')
                if (cut in 1..40) out.add(body.substring(0, cut).trim() to body.substring(cut + 1).trim())
                else out.add("" to body)
            }
            out
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    }

    /** «٢٥ مصدرًا · ١٧ نقصًا معلومًا» — محسوب من الملف، مش مكتوب بالإيد. */
    /**
     * سطر العدد المعروض. **عدد النواقص مش بيتعرض** (قرار 2026-12-13 01:22): رقم لوحده
     * إقرار بنقص من غير موضوع، والقارئ مش قادر يعمل بيه حاجة. العدّ فاضل في السجل.
     */
    fun countLine(ctx: Context): String =
        AdhkarCounts.digits(load(ctx).size) + " مصدرًا"

    /** نص الإفصاح اللي بيتعرض فوق القايمة — من السجل نفسه (مدخل الأذكار)، مش مكتوب في الكود. */
    fun disclosure(ctx: Context): String =
        load(ctx).firstOrNull { it.id == "islamhouse_2522" }?.notice.orEmpty()
}
