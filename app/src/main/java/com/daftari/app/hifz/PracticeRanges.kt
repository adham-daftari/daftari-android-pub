package com.daftari.app.hifz

/**
 * الحساب النقي لمسارات تقدّم الختمة — برّه `SQLite` عشان يتغطّى بتيست تنفيذي.
 * `PracticeStore` بينادي الدوال دي في نفس المواضع اللي كانت فيها التعبيرات الأصلية.
 */
object PracticeRanges {
    /**
     * قرار الترقية عند إنشاء/تعديل خطة: بذرة المرآة = **الأكبر بين آخر موضع معروف وأطول بادئة معلّمة**.
     * قبل `192` كان بيكتب `last = 0`، وده كان بيضيّع تقدّم كل اللي علّم من المصحف.
     * و`maxOf` بتحمي الحالة اللي الجهاز فيها `last > 0` والمجموعة فاضية (ماركات قديمة) — البذرة
     * بترجع لصفر كانت هتضيّع الموضع اللي القارئ واقف عنده.
     */
    fun seededLast(existingLast: Int, donePages: Set<Int>): Int =
        maxOf(existingLast.coerceAtLeast(0), com.daftari.app.library.KhatmaStore.prefix(donePages))

    /** الصفحات اللي بيضيفها تأكيد قراءة: من اللي بعد الـcursor لـ`last`. */
    fun pagesAddedByRead(cursor: Int, last: Int): IntRange = (cursor + 1)..last

    /**
     * الصفحات اللي بيشيلها التراجع: من اللي بعد `last` قبل الحدث للي بعده.
     * **مش كل المجموعة** — الصفحات اللي اتعلّمت من المصحف برّه المدى ده بتفضل.
     */
    fun pagesAddedByUndo(beforeLast: Int, afterLast: Int): IntRange = (beforeLast + 1)..afterLast
}
