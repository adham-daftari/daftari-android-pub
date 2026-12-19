package com.daftari.app.data.packs

import org.junit.Test

/**
 * يشغّل `PackSelfTest` (اختبار طبقة البيانات الذاتي) جوّه JUnit عشان يمشي مع باقي الاختبارات.
 * `PackSelfTest.main` بيرمي استثناء لو أي فحص فشل، فالاختبار ده بيفشل معاه.
 */
class PackSelfTestRunner {
    @Test fun selfTestPasses() {
        PackSelfTest.main(arrayOf())
    }
}
