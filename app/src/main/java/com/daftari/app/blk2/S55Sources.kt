package com.daftari.app.blk2

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** 55 — المصادر: منهج التوثيق، ملخص الأرقام، وقائمة المصادر المشحونة. */
class S55Sources : Fragment() {
    /**
     * مصدر واحد كما هو في السجل: الاسم، حالته، إيه هو، نص الرخصة الحرفي، واللينك.
     * نص الرخصة بيتعرض بالحرف - مش ملخص من عندنا؛ الإسناد اللي بيتلخّص بيكدب.
     */
    private fun sourceCard(ctx: android.content.Context, s: com.daftari.app.library.CreditSource): View {
        val card = B2.card(ctx, 12, 12, 13)
        card.addView(B2.t(ctx, s.name, 12.5f, B2.INK, bold = true))
        card.addView(B2.t(ctx, "الحالة: " + s.status, 10f, B2.MUTED))
        // ١ يناير ٢٠٢٧ — **قيد الرخصة ظاهر** (قرار Main: شاشة المصادر تعرض licence_restricted).
        // السجل بيعلّم ٨٦ مصدر من ١٠٤ ظاهرين إن رخصتهم مقيدة، و٨٢ إنها تمنع التعديل؛
        // من غير السطر ده المستخدم بيفتح ١٠٤ كارت ومش عارف إيه اللي يتراجع قبل أي توزيع.
        val licenceFlag = when {
            s.unknownLicence -> "الرخصة غير معروفة — للاستخدام الشخصي، وتُراجع قبل أي توزيع"
            s.noModification -> "الرخصة تمنع التعديل — النص معروض كما هو"
            s.restricted -> "الرخصة مقيدة (غير تجاري أو للاستخدام الشخصي)"
            else -> ""
        }
        if (licenceFlag.isNotBlank()) card.addView(B2.t(ctx, licenceFlag, 10f, B2.INK))
        if (s.what.isNotBlank()) card.addView(B2.t(ctx, com.daftari.app.U.latinDigits(s.what), 11f, B2.MUTED).apply {
            setLineSpacing(0f, 1.4f)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 4) }
        })
        if (s.licenceText.isNotBlank()) card.addView(B2.t(ctx, "الرخصة: " + com.daftari.app.U.latinDigits(s.licenceText), 10.5f, B2.MUTED).apply {
            setLineSpacing(0f, 1.4f)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 4) }
        })
        if (s.notice.isNotBlank()) card.addView(B2.t(ctx, com.daftari.app.U.latinDigits(s.notice), 10f, B2.MUTED).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 3) }
        })
        if (s.linkUrl.isNotBlank() && s.status != "معلّق") card.addView(B2.t(ctx, s.linkUrl, 10f, B2.GOLD_INK).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = B2.dp(ctx, 3) }
        })
        return card
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "المصادر")
        val col = sc.col

        val method = B2.card(ctx, 12, 12, 14)
        method.addView(B2.t(ctx, "منهج التوثيق", 13f, B2.INK, bold = true))
        method.addView(B2.t(ctx, "كل نص ديني في التطبيق مربوط بكتابه وبابه ورقمه، ومفيش نص مكتوب من غير مصدر. التخريج لسه مش مكتوب، وحالته ظاهرة في شاشة التغطية.", 12f, B2.INK).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(method)

        val summary = B2.card(ctx, 12, 12, 14)
        summary.addView(B2.t(ctx, "ملخص", 13f, B2.INK, bold = true))
        // الأرقام بتتقرا من البيانات (خريطة الصفحات وأسماء السور)، مش مكتوبة بالإيد.
        val suraCount = com.daftari.app.quran.QuranDb.SURA_NAMES.size
        val pageCount = try { com.daftari.app.library.PageMap.starts(ctx).size } catch (e: Throwable) { 0 }
        val juzCount = if (pageCount > 0) try { com.daftari.app.library.PageMap.labeledJuz(ctx, pageCount) } catch (e: Throwable) { 0 } else 0
        summary.addView(B2.statRow(ctx, "سور القرآن", com.daftari.app.U.digits(suraCount.toString())))
        summary.addView(B2.statRow(ctx, "أجزاء القرآن", com.daftari.app.U.digits(juzCount.toString())))
        summary.addView(B2.statRow(ctx, "صفحات المصحف", com.daftari.app.U.digits(pageCount.toString())))
        col.addView(summary)

        // 24 Dec 2026 - the screen listed 4 sources written by hand while the shipped
        // register (assets/credits.json) has 75, of which 70 are render:true. The user asks
        // "what are your sources" and got a short list from someone's head. It now reads the
        // register. Filtering (render:false, "not used") stays inside Credits.load so there is
        // one place that decides what is shown.
        val all = try { com.daftari.app.library.Credits.load(ctx) } catch (e: Throwable) { emptyList() }
        val confirmed = all.filter { it.status == "مؤكد" || it.status == "مؤكد بشرط" }
        val pending = all.filter { it.status == "معلّق" }

        col.addView(B2.section(ctx, "المصادر المؤكدة", onDark = true))
        if (confirmed.isEmpty()) col.addView(B2.note(ctx, "مفيش مصدر مؤكد في السجل المشحون."))
        for (c in confirmed) col.addView(sourceCard(ctx, c))

        if (pending.isNotEmpty()) {
            col.addView(B2.section(ctx, "المصدر قيد التثبيت"))
            col.addView(B2.note(ctx, "دي مصادر النص بتاعها مستخدم، لكن الرخصة أو الإسناد لسه مش مثبّت. بتظهر هنا لحد ما تتثبت - مش بتتشال."))
            for (c in pending) col.addView(sourceCard(ctx, c))
        }

        // الثغرات موجودة أصلًا في Credits.gaps (بترجّع عنوان/جسم)، فمش بنعيد تحليلها هنا.
        val gaps = try { com.daftari.app.library.Credits.gaps(ctx) } catch (e: Throwable) { emptyList() }
        if (gaps.isNotEmpty()) {
            col.addView(B2.section(ctx, "ثغرات معروفة"))
            for ((head, body) in gaps) col.addView(B2.note(ctx, if (head.isBlank()) "• " + body else "• " + head + ": " + body))
        }

        col.addView(B2.note(ctx, "العدد المعروض من السجل المشحون، مش مكتوب في الشاشة."))
        return sc.root
    }
}
