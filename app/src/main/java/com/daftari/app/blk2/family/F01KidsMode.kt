package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * FAMILY-01 — وضع الأطفال: مفاتيح بتتحفظ على الجهاز، والتطبيق بيقراها لما الربط يتم.
 * تطبيقها على الشاشات محتاج قراءة من الثيم والـMainActivity — بره نطاق الوحدة.
 */
class F01KidsMode : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val sc = B2.screen(ctx, "وضع الأطفال", "شاشة أبسط وأكبر للأولاد")
        val col = sc.col

        col.addView(B2.section(ctx, "الوضع", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "وضع الأطفال مفعّل", toggle = store.b("kids_on", false),
            onClick = { store.setB("kids_on", !store.b("kids_on", false)); recreate() }))
        col.addView(B2.row(ctx, GlyphKind.FONT, "خط أكبر", toggle = store.b("kids_big_font", true),
            onClick = { store.setB("kids_big_font", !store.b("kids_big_font", true)); recreate() }))
        col.addView(B2.row(ctx, GlyphKind.PALETTE, "ألوان أهدى", toggle = store.b("kids_calm", true),
            onClick = { store.setB("kids_calm", !store.b("kids_calm", true)); recreate() }))

        col.addView(B2.section(ctx, "اللي يظهر", onDark = true))
        // التلاتة دي لسه مش منفّذة، وبدل ما تفضل تبديلات بتوعد وما بتعملش، بتظهر معلَّمة
        // «مش مفعّل بعد» وما بتتقفلش. التبديل اللي بيتحفظ وما بيتنفّذ أسوأ من غيابه.
        col.addView(B2.row(ctx, GlyphKind.BOOK, "المصحف والأذكار", sub = "مش مفعّل بعد", chip = "قريبًا"))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "المهام والأوراد", sub = "مش مفعّل بعد", chip = "قريبًا"))
        col.addView(B2.row(ctx, GlyphKind.SHIELD, "منع الخروج من الوضع", sub = "مش مفعّل بعد", chip = "قريبًا"))

        col.addView(B2.note(ctx, "اللي بيشتغل فعلًا: الوضع نفسه، وحجم الخط الأكبر، والألوان الأهدى — التلاتة بيتطبّقوا على شاشات التطبيق. إخفاء الأقسام ومنع الخروج لسه مش منفّذين، وعشان كده معلَّمين «قريبًا» ومش بيتقفلوا."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
