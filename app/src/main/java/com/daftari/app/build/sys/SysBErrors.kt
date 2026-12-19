package com.daftari.app.build.sys

/**
 * SYS-78 · ITM-0105 — ترجمة الأخطاء لرسائل عربية مفهومة + هل يُعاد المحاولة.
 *
 * ليه مطابقة بالاسم مش بـ`is`: الأخطاء بتيجي مغلّفة (RuntimeException حول IOException)،
 * والمطابقة بالاسم بتلقط الأصل والمغلّف. الرسالة بتقول **السبب** و**اللي بعده**،
 * مش «حدث خطأ».
 */
object SysBErrors {

    /** (الرسالة العربية، هل يُعاد المحاولة؟) */
    fun arabic(e: Throwable): Pair<String, Boolean> {
        val n = e.javaClass.simpleName
        return when {
            n.contains("UnknownHost") || n.contains("ConnectException") ->
                "مفيش اتصال. الشاشة دي محتاجة شبكة، وباقي التطبيق بيشتغل من غيرها." to true
            n.contains("Timeout") ->
                "الاتصال بطيء ومردّش في الوقت. جرّب تاني بعد شوية." to true
            n.contains("FileNotFound") ->
                "الملف مش موجود على الجهاز. لو كان من ملفات التطبيق، اعمل «سلامة الملفات»." to false
            n.contains("IOException") || n.contains("EOF") ->
                "قراءة أو كتابة الملف وقفت في النص. المساحة على الجهاز ممكن تكون قليلة." to true
            n.contains("JSON") ->
                "الملف تالف أو شكله مش متوقع — التطبيق مش هيقرا منه حاجة بدل ما يقرا غلط." to false
            n.contains("Security") || n.contains("Permission") || n.contains("Access") ->
                "التطبيق مش مسموح له يفتح الحاجة دي. الإذن بيتظبط من إعدادات أندرويد." to false
            n.contains("OutOfMemory") ->
                "الذاكرة قربت تخلص. اقفل شاشات تانية وجرّب تاني." to true
            n.contains("SQLite") || n.contains("SQL") ->
                "قاعدة البيانات مش مفتوحة. اقفل التطبيق وافتحه تاني." to true
            else ->
                "حصل خطأ غير متوقع، والتطبيق كمّل شغال. جرّب تاني." to true
        }
    }

    /** سطر واحد للعرض: الرسالة + «جرّب تاني» لو ينفع. */
    fun line(e: Throwable): String {
        val r = arabic(e)
        return if (r.second) r.first + " (ينفع تعيد المحاولة)" else r.first
    }

    /** أنواع الأخطاء المعروفة — للعرض في الشاشة كمرجع. */
    val known: List<String> = listOf(
        "UnknownHostException", "ConnectException", "SocketTimeoutException",
        "FileNotFoundException", "IOException", "JSONException",
        "SecurityException", "OutOfMemoryError", "SQLiteException"
    )
}
