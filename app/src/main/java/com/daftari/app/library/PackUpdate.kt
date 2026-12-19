package com.daftari.app.library

/**
 * التحديث الآمن لحزمة المحتوى/الواجهة (ITM-0604).
 *
 * الشاشة بتوعد المستخدم إن الحزمة لو فشلت بيرجع للحزمة اللي كانت شغالة. الكلاس ده
 * هو اللي بيخلّي الوعد ده صحيح: **تحقق قبل** التبديل، **نسخة احتياطية** قبل أي كتابة،
 * **تحقق بعد** التبديل، و**تراجع** لو أي خطوة فشلت.
 *
 * المحرك نقي: كل تعامل مع التخزين بيمرّ من [Io]، فالاختبار بيزرع فشلًا في أي خطوة
 * ويتأكد إن الحالة القديمة رجعت بالحرف.
 */
object PackUpdate {

    /** نتيجة العملية، وبتقول للمستخدم إيه اللي حصل بالظبط. */
    sealed class Result {
        data class Applied(val id: String) : Result()
        data class RolledBack(val id: String, val reason: String) : Result()
        data class Rejected(val reason: String) : Result()
    }

    /** كل ما المحرك محتاجه من العالم الخارجي — بيتزرع في الاختبار. */
    interface Io {
        /** يقرا الحزمة الشغالة حاليًا. */
        fun current(): String?
        /** بيتحقق إن الحزمة موجودة وسليمة (ملفاتها مقروءة وبصماتها مطابقة). */
        fun verify(id: String): String?   // null = سليمة، غير كده سبب الفشل
        /** بيكتب الحزمة الجديدة كحزمة شغالة. */
        fun write(id: String)
        /** بيمسح أثر التبديل (يرجّع الحالة المحفوظة للي كانت). */
        fun restore(id: String?)
    }

    /**
     * تطبيق حزمة جديدة بأمان.
     *
     * الترتيب مهم: **مفيش كتابة قبل تحقق، ومفيش رجوع من غير نسخة**.
     */
    fun apply(next: String, io: Io): Result {
        val before = io.current()

        // ١) تحقق قبل أي كتابة: حزمة ناقصة أو بصمة غلط = مفيش لمس للحالة الشغالة.
        io.verify(next)?.let { why -> return Result.Rejected("الحزمة مش سليمة: $why") }

        // ٢) التبديل.
        try {
            io.write(next)
        } catch (e: Throwable) {
            // الكتابة نفسها فشلت: نرجّع اللي كان، ونقول السبب.
            io.restore(before)
            return Result.RolledBack(before ?: "", "فشل حفظ الحزمة: ${e.message ?: "خطأ غير معروف"}")
        }

        // ٣) تحقق بعد التبديل: لو الحزمة الجديدة مش مقروءة، نرجع.
        io.verify(next)?.let { why ->
            io.restore(before)
            return Result.RolledBack(before ?: "", "الحزمة الجديدة مش مقروءة بعد التبديل: $why")
        }

        // ٤) الحالة الشغالة لازم تكون الحزمة الجديدة فعلًا — مش مجرد إن الكتابة رجعت بنجاح.
        if (io.current() != next) {
            io.restore(before)
            return Result.RolledBack(before ?: "", "الحزمة الشغالة ما اتغيرتش بعد الحفظ")
        }

        return Result.Applied(next)
    }
}
