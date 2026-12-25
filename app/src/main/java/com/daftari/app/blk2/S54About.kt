package com.daftari.app.blk2

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment

/** 54 — عن دفتري: الهوية، الشرح، الخطوط، وروابط وبيانات الجهاز. */
class S54About : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "عن دفتري")
        val col = sc.col

        val hero = B2.card(ctx, 12, 14, 14)
        hero.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(B2.Ornament(ctx, 44))
        })
        hero.addView(B2.t(ctx, "دفتري", 22f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })
        hero.addView(B2.t(ctx, "مصحف وأذكار ومواقيت ومكتبة، في تطبيق واحد ومن غير نت.", 10.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(hero)

        val about = B2.card(ctx, 12, 12, 14)
        about.addView(B2.t(ctx, "إيه دفتري؟", 13f, B2.INK, bold = true))
        about.addView(B2.t(ctx, "دفتري بيجمع المصحف والأذكار والمواقيت والمكتبة في تطبيق واحد، وكل حاجة فيه بتشتغل من غير نت. النصوص الدينية مربوطة بمصادرها، وأي بند لسه في المراجعة مكتوب عليه كده.", 12f, B2.INK).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(about)

        val fonts = B2.card(ctx, 12, 12, 14)
        fonts.addView(B2.t(ctx, "الخطوط", 13f, B2.INK, bold = true))
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        for ((index, name) in listOf("Amiri Quran", "Amiri", "Cairo").withIndex()) {
            row.addView(B2.t(ctx, name, 11f, B2.INK, bold = true, center = true).apply {
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 8), B2.dp(ctx, 8), B2.dp(ctx, 8), B2.dp(ctx, 8))
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = if (index == 0) 0 else B2.dp(ctx, 6)
            })
        }
        fonts.addView(row)
        col.addView(fonts)

        col.addView(B2.section(ctx, "روابط", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "المصادر والمراجعون", chevron = true) { open("ReviewersScreen") })
        col.addView(B2.row(ctx, GlyphKind.FILE, "التراخيص", chevron = true) { open("LicencesScreen") })
        col.addView(B2.row(ctx, GlyphKind.LOCK, "الخصوصية", chevron = true) { open("PrivacyScreen") })
        col.addView(B2.row(ctx, GlyphKind.TARGET, "التصحيحات", chevron = true) { open("ChangelogScreen") })
        col.addView(B2.row(ctx, GlyphKind.LOCK, "عهد المجانية الكاملة", "مفيش إعلانات ولا شراء ولا حساب", chevron = true) {
            open("Sys137")
        })

        col.addView(B2.section(ctx, "الجهاز"))
        // **الرقم من البناء مش من الكود.** كان مكتوبًا `"3.64.5"` والنسخة المشحونة 3.65.0 —
        // وأول رقم بيبصله المستخدم لما يشتكي هو ده، فغلطه معناه بلاغ على نسخة مش موجودة.
        col.addView(B2.row(ctx, GlyphKind.INFO, "الإصدار", value = com.daftari.app.BuildConfig.VERSION_NAME))
        // صف «الحجم» اتشال: كان بيعرض `N` — حرف القالب اللي التصميم بيحطه مكان الرقم.
        // ومفيش `apkSize` بسيط في الـAPI، والحجم بيتغيّر مع كل بناء، فأي رقم ثابت بيكدب.
        // صف مش موجود أحسن من صف بيقول `N`.
        col.addView(B2.row(ctx, GlyphKind.VIBRATE, "النظام", value = "Android"))
        return sc.root
    }

    /** فتح شاشة مسجّلة في مسارات التطبيق — الصف يبقى ميّت لو المسار مش موجود. */
    private fun open(id: String) {
        val f = com.daftari.app.ui.doors.Routes.open(id) ?: return
        push(f)
    }

    private fun push(f: androidx.fragment.app.Fragment) {
        try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }
}
