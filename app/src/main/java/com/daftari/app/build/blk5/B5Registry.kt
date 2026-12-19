package com.daftari.app.build.blk5

import android.content.Context
import android.view.View

/** شاشة واحدة من نطاق blk5: رقمها، اسمها، وبانيها. */
data class B5Screen(val id: Int, val name: String, val build: (Context) -> View)

/**
 * سجلّ الشاشات ٢٦–٤٠. الـhost بياخد منه أي شاشة بالرقم:
 *   val v = B5Screens.of(29)?.build(ctx)
 * مفيش تنقل ولا Routes هنا — الربط مسؤولية المالك (مكتوب في التقرير).
 */
object B5Screens {
    val all: List<B5Screen> = listOf(
        B5Screen(S26.ID, S26.NAME, S26::build),
        B5Screen(S27.ID, S27.NAME, S27::build),
        B5Screen(S28.ID, S28.NAME, S28::build),
        B5Screen(S29.ID, S29.NAME, S29::build),
        B5Screen(S30.ID, S30.NAME, S30::build),
        B5Screen(S31.ID, S31.NAME, S31::build),
        B5Screen(S32.ID, S32.NAME, S32::build),
        B5Screen(S34.ID, S34.NAME, S34::build),
        B5Screen(S35.ID, S35.NAME, S35::build),
        B5Screen(S36.ID, S36.NAME, S36::build),
        B5Screen(S37.ID, S37.NAME, S37::build),
        B5Screen(S38.ID, S38.NAME, S38::build),
        B5Screen(S39.ID, S39.NAME, S39::build),
        B5Screen(S40.ID, S40.NAME, S40::build)
    )

    // ٣٣ مش هنا: نسخة blk-5 منها اتنحّت بقرار المالك (١٣ ديسمبر ٢٠٢٦) —
    // شاشة ٣٣ بتاعتنا هي المعتمدة (prayer/LocationScreen).
    fun of(id: Int): B5Screen? = all.firstOrNull { it.id == id }
}
