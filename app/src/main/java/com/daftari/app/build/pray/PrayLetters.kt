package com.daftari.app.build.pray

import android.content.ClipData
import android.content.ClipboardManager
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
 * ITM-0239 — قوالب خطابات جاهزة.
 *
 * أربع قوالب إدارية (طلب مكان للصلاة · إجازة العيد · طعام حلال · عذر صلاة الجمعة)، كل واحد
 * بعربي وإنجليزي، وكل واحد بيتنسخ أو بيتشارك كرسالة.
 *
 * **النصوص دي إدارية مش شرعية:** مفيش فيها آية ولا حديث ولا حكم. اللي فيها: صياغة طلب مؤدب
 * بمكانات فارغة (`[الاسم]` · `[التاريخ]` · `[الشركة]`) إنت بتملاها.
 *
 * **ناقص:** «بلغات أخرى» — الترجمة الحقيقية لكل لغة تحتاج مترجمًا أو مراجعة ناطق، فما كتبتش
 * ترجمات مخترعة. اللي موجود: عربي + إنجليزي، والباقي `TODO(مصدر)`.
 */
class PrayLetters : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var lang = "ar"

    private data class Letter(val key: String, val title: String, val ar: String, val en: String)

    private val letters = listOf(
        Letter("room", "طلب مكان للصلاة في العمل",
            "الموضوع: طلب تخصيص مكان هادي للصلاة\n\nالسلام عليكم ورحمة الله،\n\nأنا [الاسم]، أعمل في [القسم] منذ [التاريخ]. أرجو التكرم بتخصيص مكان هادي (أو السماح باستخدام [المكان المقترح]) لأداء الصلاة في أوقات قصيرة خلال اليوم (نحو 5–10 دقائق، خمس مرات).\n\nألتزم بأن يكون ذلك خارج أوقات الاجتماعات المهمة، وبألا يؤثر على مهام عملي. وأرحّب بأي ترتيب يناسبكم.\n\nشاكرًا لكم،\n[الاسم] · [الجوال]",
            "Subject: Request for a quiet prayer space\n\nDear [Manager],\n\nI am [Name] from [Department]. I would like to request a quiet space (or permission to use [proposed room]) for short prayer breaks during the workday (about 5-10 minutes, five times daily).\n\nI will keep these breaks outside key meetings and ensure they do not affect my work. I am happy to follow any arrangement that suits the team.\n\nThank you,\n[Name] · [Phone]"),
        Letter("eid", "طلب إجازة العيد",
            "الموضوع: طلب إجازة بمناسبة عيد [الفطر/الأضحى]\n\nالسلام عليكم،\n\nأنا [الاسم]، وأرجو التكرم بمنحي إجازة من [تاريخ] إلى [تاريخ] بمناسبة عيد [الفطر/الأضحى].\n\nسأقوم بتسليم ما يلزم قبل الإجازة وتوثيق أي مهام عاجلة مع [اسم الزميل] لتغطيتها.\n\nشاكرًا لكم،\n[الاسم]",
            "Subject: Eid leave request\n\nDear [Manager],\n\nI am [Name]. I would like to request leave from [date] to [date] for Eid [al-Fitr / al-Adha].\n\nI will hand over my work and document urgent items with [colleague] before I leave.\n\nThank you,\n[Name]"),
        Letter("halal", "طلب طعام حلال",
            "الموضوع: طلب توفير خيار طعام حلال\n\nالسلام عليكم،\n\nأنا [الاسم] من [القسم]. أرجو التكرم بتوفير خيار طعام حلال (بلا لحم خنزير ولا كحول في المكونات) في [المطعم/المناسبات/الوجبات المقدمة].\n\nالخيار لا يحتاج تكلفة إضافية كبيرة، ويكفي أن يكون ضمن القائمة المتاحة.\n\nشاكرًا لكم،\n[الاسم]",
            "Subject: Request for a halal food option\n\nDear [Team],\n\nI am [Name] from [Department]. I would like to request a halal food option (no pork, no alcohol in ingredients) at [canteen / events / provided meals].\n\nThis does not require a large extra cost; having it on the menu would be enough.\n\nThank you,\n[Name]"),
        Letter("friday", "طلب عذر لصلاة الجمعة",
            "الموضوع: طلب ترتيب عملي يتيح حضور صلاة الجمعة\n\nالسلام عليكم،\n\nأنا [الاسم] من [القسم]. أرجو التكرم بترتيب يسمح لي بحضور صلاة الجمعة (نحو ساعة واحدة يوم الجمعة)، مثل تقديم أو تأخير موعد [الاجتماع/الوردية] أو تغطية [اسم الزميل] للفترة.\n\nسأعوّض الوقت بأي صورة تناسبكم.\n\nشاكرًا لكم،\n[الاسم]",
            "Subject: Request to accommodate Friday prayer\n\nDear [Manager],\n\nI am [Name] from [Department]. I would like to request an arrangement that allows me to attend Friday prayer (about one hour on Fridays), such as moving [meeting / shift] or having [colleague] cover that period.\n\nI will make up the time in whatever way suits the team.\n\nThank you,\n[Name]")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "قوالب خطابات", "طلب مكان للصلاة · إجازة العيد · طعام حلال · عذر الجمعة")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "قوالب خطابات", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "طلب مكان للصلاة · إجازة العيد · طعام حلال · عذر الجمعة", 11f, B2.SUB, center = true))

        val langRow = PK.hrow(ctx).apply { setPadding(0, B2.dp(ctx, 8), 0, B2.dp(ctx, 4)) }
        listOf("ar" to "عربي", "en" to "English").forEach { (code, label) ->
            val on = lang == code
            langRow.addView(B2.chipView(ctx, label, on).apply {
                isClickable = true
                setOnClickListener { lang = code; build() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B2.dp(ctx, 4) })
        }
        col.addView(langRow)

        for (l in letters) {
            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            card.addView(B2.t(ctx, l.title, 15f, B2.INK, bold = true))
            val body = if (lang == "ar") l.ar else l.en
            card.addView(B2.t(ctx, body, 12f, B2.INK).apply {
                setPadding(0, B2.dp(ctx, 6), 0, 0)
                setLineSpacing(0f, 1.4f)
            })
            val row = PK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            }
            PK.addW(row, B2.button(ctx, "انسخ", primary = false) {
                try {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText(l.title, body))
                    Toast.makeText(ctx, "اتنسخ", Toast.LENGTH_SHORT).show()
                } catch (e: Throwable) { Toast.makeText(ctx, "تعذّر النسخ", Toast.LENGTH_SHORT).show() }
            }, 1f, 0)
            PK.addW(row, B2.button(ctx, "شارك", primary = true) {
                try {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, l.title)
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    ctx.startActivity(Intent.createChooser(i, "شارك الخطاب"))
                } catch (e: Throwable) { Toast.makeText(ctx, "تعذّرت المشاركة", Toast.LENGTH_SHORT).show() }
            }, 1f, 8)
            card.addView(row)
        }

        val other = B2.card(ctx, 12, 12, 14)
        col.addView(other)
        other.addView(B2.t(ctx, "لغات تانية", 13f, B2.INK, bold = true))
        other.addView(B2.t(ctx, "الترجمة لغات تانية محتاجة مترجم أو مراجعة ناطق — ما كتبتش ترجمات مخترعة. المتاح دلوقتي: عربي وإنجليزي.", 11f, 0xFFC9A227.toInt()).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.note(ctx, "القوالب إدارية: مفيش فيها نص شرعي. املا المكانات اللي بين قوسين قبل ما تبعتها، وظبّط النبرة على بيئة عملك."))
    }
}
