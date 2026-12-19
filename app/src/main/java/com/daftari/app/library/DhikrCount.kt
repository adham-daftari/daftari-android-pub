package com.daftari.app.library

/**
 * عدّ الأذكار: منطق نقي بلا أندرويد (يتجرّب في tools/verify زي الزكاة).
 *
 * **الأعداد من `DhikrCounts` (بيانات المدقق) — مش من نص ومش من عندنا.**
 * ١٧ ديسمبر ٢٠٢٦: العدّ كان ضايع (مفيش كاتب للمفتاح)، ثم كان بيستخرج الرقم من
 * `countNote` — وده ممنوع: «مائة مرة في اليوم» هدف يومي مش عدد جلسة.
 */
object DhikrCount {

    /** نوع العدّ: بيغيّر السلوك، مش العرض. */
    enum class Kind {
        /** عدد في الجلسة: بيوصل للسقف ثم يرجع لصفر على الضغطة اللي بعدها. */
        SESSION,
        /** هدف يومي: بيتراكم طول اليوم لحد السقف، وبيتصفّر مع يوم جديد (المفتاح فيه التاريخ). */
        DAILY,
        /** بلا عدد موثّق: عدّاد مفتوح، ومش بيدخل في مقام ورد اليوم. */
        OPEN,
        /** ممنوع له عدّاد (فعل النبي ﷺ): الكارت بيعرض النص بس. */
        BANNED;

        val counts: Boolean get() = this != BANNED
    }

    fun kindOf(raw: String): Kind = when (raw) {
        "session" -> Kind.SESSION
        "daily" -> Kind.DAILY
        "banned" -> Kind.BANNED
        else -> Kind.OPEN
    }

    /**
     * المفتاح اللي الشاشتين بيتعاملوا بيه: `adh_<يوم>_<معرّف الباب>_<فهرس>`.
     * `day` من `T.today()` = `LocalDate.now().toString()`، فالتصفير اليومي بيحصل
     * بتغيّر المفتاح نفسه — مفيش عدّاد بيتراكم على يوم تاني.
     */
    fun key(day: String, sectionId: String, index: Int): String = "adh_${day}_${sectionId}_$index"

    /**
     * نتيجة ضغطة واحدة.
     * - `SESSION`: ٠→١→…→cap، والضغطة اللي بعد السقف بتبدأ من ١ (تصفير الدورة).
     * - `DAILY`: ٠→١→…→cap، وبتقف عند السقف (مبتتصفّرش بعد الإتمام).
     * - `OPEN`: +1 بلا سقف.
     * - قيمة سالبة في المخزن بتتعامل كصفر.
     */
    fun afterTap(current: Int, cap: Int, kind: Kind): Int {
        val c = if (current < 0) 0 else current
        return when {
            kind == Kind.BANNED -> 0
            kind == Kind.OPEN || cap <= 0 -> c + 1
            kind == Kind.SESSION -> if (c >= cap) 1 else c + 1
            else -> if (c >= cap) cap else c + 1
        }
    }

    /** خلص؟ (بس لما يكون له سقف) */
    fun isDone(current: Int, cap: Int, kind: Kind): Boolean =
        kind != Kind.OPEN && kind != Kind.BANNED && cap > 0 && current >= cap

    /** الذكر ده بيدخل في مقام ورد اليوم؟ (اللي بلا عدد أو ممنوع: لأ) */
    fun countsTowardWird(cap: Int?, kind: Kind): Boolean =
        kind.counts && kind != Kind.OPEN && cap != null && cap > 1

    /** إجمالي الورد من قايمتين متوازيتين. */
    fun progress(currents: List<Int>, caps: List<Int?>): Pair<Int, Int> {
        if (currents.size != caps.size) return 0 to 0
        var done = 0
        var all = 0
        for (i in caps.indices) {
            val cap = caps[i] ?: continue
            if (cap <= 1) continue
            all++
            if (currents[i] >= cap) done++
        }
        return done to all
    }


    /**
     * تقسيم مدخل واحد لعدد مشتقاته: لكل مقطع `instruction` (عدد) بناخد **العبارة
     * اللي قبله** (`dua`). بيرجّع قايمة نصوص العبارات بالترتيب — والعدد نفسه **مش**
     * بيتقرأ من النص، جاي من `DhikrCounts` بالمعرّف المشتق.
     *
     * المقاطع بتيجي كـ(start, end, kind) عشان الدالة تفضل نقية بلا أندرويد.
     */
    fun phrasesForDerived(text: String, segments: List<Triple<Int, Int, String>>): List<String> {
        val out = ArrayList<String>()
        for (i in segments.indices) {
            if (segments[i].third != "instruction") continue
            var phrase = ""
            for (j in i - 1 downTo 0) {
                if (segments[j].third == "dua") {
                    val a = segments[j].first.coerceIn(0, text.length)
                    val b = segments[j].second.coerceIn(a, text.length)
                    phrase = text.substring(a, b).trim()
                    break
                }
            }
            out.add(phrase)
        }
        return out
    }

    /**
     * عرض العدّاد: «٣ من ٧» لما له سقف موثّق، والرقم لوحده لما يكون مفتوح.
     * الممنوع مبيتعرضش أصلًا.
     */
    fun label(current: Int, cap: Int, kind: Kind, digits: (String) -> String): String {
        val c = if (current < 0) 0 else current
        return if (cap > 0 && kind != Kind.OPEN) digits("$c") + " من " + digits("$cap")
        else digits("$c")
    }
}
