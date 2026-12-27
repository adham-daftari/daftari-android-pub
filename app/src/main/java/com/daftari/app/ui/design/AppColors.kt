package com.daftari.app.ui.design

/**
 * ألوان الواجهات المبنية بالكود. الواجهات اللي في XML بتقرأ من `res/values/colors.xml`،
 * والاختبار `PaletteTest` بيفشل لو لون هنا ماله مقابل بنفس القيمة هناك — فالملفان ما يقدروش يتفرّقوا.
 * الأسماء مؤقتة بالـhex لحد ما نظام التصميم يوصل ويسمّيها بأسمائه الوظيفية.
 */
object AppColors {
    // ٢٤ ديسمبر ٢٠٢٦ — **مفتاح التجويد المعتمد: ١٧ قاعدة ← ٩ ألوان.**
    // تسعة من أربعتاشر لونًا كانوا فاشلين على كريمي اللوحة (#F8F1E0): AAAAAA 2.06 ·
    // 26BFFD 1.87 · 58B800 2.25 · FF7E1E 2.26 · A1A1A1 2.29 … والذنب ذنب المفتاح مش
    // النص. التسعة دول كلهم ≥ 4.88 على نفس الكريمي، والتفريق بين قواعد العائلة الواحدة
    // بالرقم (٢ · ٢-٤-٦ · ٤-٦ · ٦) مش بدرجة لون — قرار صاحب التطبيق: «أربع درجات أزرق
    // للمد مش مفتاح… ومفتاح ما يتقراش = مفتاح كدّاب».
    // ٢٧ ديسمبر ٢٠٢٦ — **ألوان التجويد بقت ألوان التصميم ٣٠** (قرار الوالد: «التصميم الأصلي،
    // هو هو بنفس التفاصيل»). القِيَم مقروءة من `30-reader-144e810a` بالبكسل على صفحة الملك:
    //   أزرق `#305090` (١٩٫٩٧٪ من البكسل الملوّن) · أحمر `#904030` (١٨٫٨٥٪) ·
    //   بنّي `#806010` (٤٨٫٤٧٪) · برتقالي `#A06020` (١٢٫٤٨٪). التصميم **مابيلوّنش** غير
    //   الأربع دول — مفيش أخضر ولا بنفسجي ولا تركوازي فيه (كلهم أقل من ٠٫٢٥٪).
    // والتباين على الكريمي `#F8F1E0`: أزرق ٦٫٩٧ · أحمر ٦٫٣٠ · بنّي ٥٫١٨ · برتقالي **٤٫٤٥**
    // (تحت ٤٫٥). البرتقالي اتغمّق لـ`#9D5D1D` = **٤٫٦٤:١** — أغمق بثلاث درجات بس، ونفس العائلة.
    const val c_tj_madd      = 0xFF305090.toInt()   // المدّ (أزرق التصميم) — 6.97
    const val c_tj_qalaqah   = 0xFF904030.toInt()   // قلقلة (أحمر التصميم) — 6.30
    const val c_tj_ikhafa    = 0xFFB00097.toInt()   // إخفاء — 5.66
    const val c_tj_ikhafaSh  = 0xFF0E6E5C.toInt()   // إخفاء شفوي — 5.48
    const val c_tj_idgham    = 0xFF806010.toInt()   // إدغام (بنّي التصميم) — 5.18
    const val c_tj_idghamMut = 0xFF6A3FA0.toInt()   // متجانسين · متقاربين — 6.59
    const val c_tj_iqlab     = 0xFF0A6E8F.toInt()   // إقلاب — 5.12
    const val c_tj_ghunnah   = 0xFF9D5D1D.toInt()   // غنّة (برتقالي التصميم، مغمّق للتباين) — 4.64
    const val c_tj_silent    = 0xFF5E6573.toInt()   // ما لا يُنطق: همزة وصل · ساكن · لام شمسية — 5.20

    const val c_000000 = 0xFF000000.toInt()
    const val c_000ebc = 0xFF000EBC.toInt()
    const val c_029ccd = 0xFF029CCD.toInt()
    const val c_0a3b31 = 0xFF0A3B31.toInt()
    const val c_0a5c82 = 0xFF0A5C82.toInt()
    const val c_0a6291 = 0xFF0A6291.toInt()
    const val c_0b1b3a = 0xFF0B1B3A.toInt()
    const val c_0b2a1f = 0xFF0B2A1F.toInt()
    const val c_0d1929 = 0xFF0D1929.toInt()
    const val c_0e2a47 = 0xFF0E2A47.toInt()
    const val c_12402f = 0xFF12402F.toInt()
    const val c_0f3d2e = 0xFF0F3D2E.toInt()
    const val c_0f5c47 = 0xFF0F5C47.toInt()
    const val c_10253f = 0xFF10253F.toInt()
    const val c_11998b = 0xFF11998B.toInt()
    const val c_123f5a = 0xFF123F5A.toInt()
    const val c_125d9d = 0xFF125D9D.toInt()
    const val c_169200 = 0xFF169200.toInt()
    const val c_169777 = 0xFF169777.toInt()
    const val c_1a1a2e = 0xFF1A1A2E.toInt()
    const val c_1b2430 = 0xFF1B2430.toInt()
    const val c_1b3b4a = 0xFF1B3B4A.toInt()
    const val c_1b7f5f = 0xFF1B7F5F.toInt()
    const val c_1c5a44 = 0xFF1C5A44.toInt()
    const val c_1e6fd9 = 0xFF1E6FD9.toInt()
    const val c_2144c1 = 0xFF2144C1.toInt()
    const val c_237ddc = 0xFF237DDC.toInt()
    const val c_24446e = 0xFF0A1224.toInt()
    const val c_25b4e8 = 0xFF25B4E8.toInt()
    const val c_26bffd = 0xFF26BFFD.toInt()
    const val c_2a251f = 0xFF2A251F.toInt()
    const val c_2b2b33 = 0xFF2B2B33.toInt()
    const val c_2e4a3f = 0xFF2E4A3F.toInt()
    const val c_2e7d4f = 0xFF24633E.toInt()
    const val c_33546b = 0xFF33546B.toInt()
    const val c_35505a = 0xFF35505A.toInt()
    const val c_3a3a3a = 0xFF3A3A3A.toInt()
    const val c_3b2f5c = 0xFF3B2F5C.toInt()
    const val c_3b4a7a = 0xFF3B4A7A.toInt()
    const val c_3dbbcd = 0xFF3DBBCD.toInt()
    const val c_3f8fcb = 0xFF3F8FCB.toInt()
    const val c_4050ff = 0xFF4050FF.toInt()
    const val c_45a5e4 = 0xFF45A5E4.toInt()
    const val c_4a3b2e = 0xFF4A3B2E.toInt()
    const val c_4a443c = 0xFF4A443C.toInt()
    const val c_4b3a28 = 0xFF4B3A28.toInt()
    const val c_4fc3f7 = 0xFF4FC3F7.toInt()
    const val c_537fff = 0xFF537FFF.toInt()
    const val c_589b8a = 0xFF589B8A.toInt()
    const val c_58b800 = 0xFF58B800.toInt()
    const val c_5a2e2e = 0xFF5A2E2E.toInt()
    const val c_5aa7da = 0xFF5AA7DA.toInt()
    const val c_5b7480 = 0xFF5B7480.toInt()
    const val c_5e3a63 = 0xFF5E3A63.toInt()
    const val c_5e8c55 = 0xFF5E8C55.toInt()
    const val c_643c0a = 0xFF643C0A.toInt()
    const val c_6b4a6e = 0xFF6B4A6E.toInt()
    const val c_6b7280 = 0xFF6B7280.toInt()
    const val c_6e675c = 0xFF6E675C.toInt()
    const val c_7a5a2e = 0xFF7A5A2E.toInt()
    const val c_7fa96b = 0xFF7FA96B.toInt()
    const val c_9400a8 = 0xFF9400A8.toInt()
    const val c_9a7418 = 0xFF9A7418.toInt()
    const val c_9a9285 = 0xFF9A9285.toInt()
    // ٢٥ ديسمبر ٢٠٢٦ — **الاسم أحمر والقيمة كانت ذهبي.** `colors.xml` فيه
    // `c_9b2c2c = #FF9B2C2C` (أحمر)، و`tokens.json` في التصميم فيه `semantic/error
    // = #9B2C2C`. والقيمة هنا كانت #C9A227 (ذهبي) — يعني أي كود بياخد الثابت ده
    // عشان يعرض خطأ كان بيرسم ذهبي. القيمة اتصلحت لتطابق اسمها ولتطابق المصدرين.
    const val c_9b2c2c = 0xFF9B2C2C.toInt()
    const val c_9fb6c2 = 0xFF9FB6C2.toInt()
    const val c_9fcbe4 = 0xFF9FCBE4.toInt()
    const val c_a1a1a1 = 0xFFA1A1A1.toInt()
    const val c_aaaaaa = 0xFFAAAAAA.toInt()
    const val c_b8860b = 0xFFB8860B.toInt()
    const val c_bfb6a4 = 0xFFBFB6A4.toInt()
    const val c_bfe3f5 = 0xFFBFE3F5.toInt()
    const val c_c47a2e = 0xFFC47A2E.toInt()
    const val c_c98400 = 0xFFC98400.toInt()
    const val c_c9a227 = 0xFFC9A227.toInt()
    const val c_d500b7 = 0xFFD500B7.toInt()
    const val c_d9954b = 0xFFD9954B.toInt()
    const val c_d9d1c1 = 0xFFD9D1C1.toInt()
    const val c_dce9f5 = 0xFFDCE9F5.toInt()
    const val c_dceaf5 = 0xFFDCEAF5.toInt()
    const val c_dd0008 = 0xFFDD0008.toInt()
    const val c_dff6f7 = 0xFFDFF6F7.toInt()
    const val c_e07a4f = 0xFFE07A4F.toInt()
    const val c_e1f3fd = 0xFFE1F3FD.toInt()
    const val c_e3eef7 = 0xFFE3EEF7.toInt()
    const val c_e6d08a = 0xFFE6D08A.toInt()
    const val c_e6f6ec = 0xFFE6F6EC.toInt()
    const val c_e8a87c = 0xFFE8A87C.toInt()
    const val c_e8e1d4 = 0xFFE8E1D4.toInt()
    const val c_eff3f6 = 0xFFEFF3F6.toInt()
    const val c_f1e9fb = 0xFFF1E9FB.toInt()
    const val c_f1efe8 = 0xFFF1EFE8.toInt()
    const val c_f2d6a0 = 0xFFF2D6A0.toInt()
    const val c_f2ede3 = 0xFFF2EDE3.toInt()
    const val c_f2f4f1 = 0xFFF2F4F1.toInt()
    const val c_f2f6fa = 0xFFF2F6FA.toInt()
    const val c_f3d77a = 0xFFF3D77A.toInt()
    const val c_f3e3b0 = 0xFFF3E3B0.toInt()
    const val c_f3e3c8 = 0xFFF3E3C8.toInt()
    const val c_f3f8fd = 0xFFF3F8FD.toInt()
    const val c_f3fafc = 0xFFF3FAFC.toInt()
    const val c_f4f9fd = 0xFFF4F9FD.toInt()
    const val c_f5efe3 = 0xFFF5EFE3.toInt()
    const val c_f6fafd = 0xFFF6FAFD.toInt()
    const val c_f7f2f7 = 0xFFF7F2F7.toInt()
    const val c_faf4ec = 0xFFFAF4EC.toInt()
    const val c_faf7f1 = 0xFFF8F1E0.toInt()
    const val c_fbf6e9 = 0xFFFBF6E9.toInt()
    const val c_fbf7ef = 0xFFFBF7EF.toInt()
    const val c_ff7e1e = 0xFFFF7E1E.toInt()
    const val c_ffc64d = 0xFFFFC64D.toInt()
    const val c_fff1dc = 0xFFFFF1DC.toInt()
    const val c_fff7da = 0xFFFFF7DA.toInt()
    const val c_ffffff = 0xFFFFFFFF.toInt()
}
