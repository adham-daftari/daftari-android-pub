package com.daftari.app.ui.adhkar

/** Keep the archived pack but do not render it, including on fragment restore. */
internal object LegacyAdhkarAccess {
    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **التاب كان بيعرض فاضي.** `enabled = false` كانت بتخلّي
     * `AdhkarFragment` يمرّر قايمة فاضية للـRecyclerView، فالتاب الرئيسي «الأذكار»
     * كان كارت أدوات وبعده بياض لحد شريط التابات. وده مش «أرشيف متقفل»: القايمة
     * بقت بتتقرا من `library2/adhkar.json` (١٣٤ بابًا · ٣٠٢ ذكر) عن طريق `AdhkarStore`
     * — نفس مصدر شاشة الباب. فالراية اتفتحت، والمحتوى هو اللي بيتعرض.
     */
    const val enabled = true
}
