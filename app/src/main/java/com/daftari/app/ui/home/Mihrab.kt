package com.daftari.app.ui.home

import com.daftari.app.U
import java.util.Date

/**
 * «المحراب» — البند ٢ من قسم «ضياء» (ملحق v14).
 *
 * الحساب هنا نقي وقابل للاختبار: نسبة امتلاء الضوء بين الصلاة السابقة والقادمة،
 * وحالة البطاقة (منتظر / داخل الوقت / بعد الأداء)، ونص العدّ التنازلي بالكلمات
 * وبأرقام عربية. الرسم في MihrabView بياخد الأرقام دي زي ما هي.
 *
 * ملاحظة: كل القيم دي حساب وقت، مفيش فيها أي حكم شرعي ولا نص.
 */
object Mihrab {

    /** حالة البطاقة. */
    enum class Phase { BEFORE, INSIDE, DONE }

    /** نسبة الامتلاء من ٠ إلى ١ بين الصلاة السابقة والقادمة. */
    fun progress(nowMs: Long, prevMs: Long, nextMs: Long): Float {
        if (nextMs <= prevMs) return 1f
        val p = (nowMs - prevMs).toDouble() / (nextMs - prevMs).toDouble()
        return p.coerceIn(0.0, 1.0).toFloat()
    }

    /** الحالة: داخل وقت الصلاة نفسها لو الوقت الحالي بين الأذان والإقامة المقدّرة، وإلا منتظر. */
    fun phase(nowMs: Long, prevMs: Long, nextMs: Long, prayerWindowMs: Long = 20 * 60_000L): Phase = when {
        nowMs >= nextMs -> Phase.INSIDE
        nowMs - prevMs <= prayerWindowMs -> Phase.INSIDE
        else -> Phase.BEFORE
    }

    /**
     * العدّ التنازلي. ١٨ ديسمبر ٢٠٢٦: صيغة قصيرة ثابتة الطول — «باقي 6 س 30 د» —
     * زي MoslayHomeFragment وAstrolabePrayerPanel وUtil.countdownAr.
     * السبب: الصيغة الطويلة كانت بتلف على سطرين في بطاقة المواقيت.
     */
    fun countdownAr(msLeft: Long): String {
        if (msLeft <= 0) return "الوقت دخل"
        val totalMin = msLeft / 60_000L
        val h = totalMin / 60
        val m = totalMin % 60
        // الأرقام معزولة بـLRI/PDI: من غير العزل «18» كانت بتظهر «81» في سياق عربي
        fun num(n: Long): String = "\u2066" + U.digits("$n") + "\u2069"
        // 18 ديسمبر 2026: الصيغة الطويلة («باقي 6 ساعات و30 دقيقة») كانت بتلف على
        // سطرين، والواو تفضل لوحدها في آخر السطر الأول — في أهم شاشة في التطبيق.
        // وباقي التطبيق (MoslayHomeFragment · AstrolabePrayerPanel · Util.countdownAr)
        // بيستخدم «X س Y د». فبقى العدّاد كله صيغة واحدة قصيرة ثابتة الطول.
        if (h > 0 && m > 0) return "باقي " + num(h) + " س " + num(m) + " د"
        if (h > 0) return "باقي " + num(h) + " س"
        return "باقي " + num(m) + " د"
    }

    /** نص حالة البطاقة كما يُعرض. */
    fun phaseAr(p: Phase, prayer: String): String = when (p) {
        Phase.INSIDE -> "أنت في وقت " + prayer + " الآن"
        Phase.DONE -> "تمّت " + prayer + " — نور هادئ"
        Phase.BEFORE -> "الصلاة القادمة: " + prayer
    }

    /**
     * الصلاة اللي الحالة بتتكلم عنها، والوقت اللي قبلها والوقت اللي بعدها.
     *
     * **الاسم مش دايماً اسم الصلاة الجاية.** كان كده، و`phaseAr(INSIDE, …)` كانت بتقول
     * «أنت في وقت العصر الآن» والساعة ١١:٥٥ — لأنها بتاخد اسم الصلاة الجاية مع حالة
     * «داخل الوقت» بتاع الصلاة اللي فاتت. في تطبيق مواقيت، اسم الصلاة الغلط أسوأ من
     * رقم غلط: الرقم المستخدم بيشك فيه، والاسم بيثق فيه.
     *
     * فالدالة بترجّع الاسم اللي **يطابق الحالة**: الصلاة اللي إحنا في وقتها لو `phase`
     * هتقول INSIDE، وإلا الصلاة الجاية. والمستدعي بيمرّر الاسم زي ما هو لـ`phaseAr`،
     * فمفيش مستدعي محتاج يعرف الحكاية دي.
     */
    fun bracket(nowMs: Long, today: Map<String, Date>, tomorrowFajr: Date?): Triple<String, Long, Long>? {
        val list = today.entries.mapNotNull { e -> e.value?.let { e.key to it.time } }
            .filter { it.second > 0 }.sortedBy { it.second }
        if (list.isEmpty()) return null
        val prev = list.lastOrNull { it.second <= nowMs }
        val next = list.firstOrNull { it.second > nowMs }
        // الاسم اللي الحالة بتتكلم عنه: اللي فاتت لو إحنا في وقتها، وإلا اللي جاية.
        fun shown(prevName: String, nextName: String, prevMs: Long, nextMs: Long): String =
            if (phase(nowMs, prevMs, nextMs) == Phase.INSIDE) prevName else nextName
        return when {
            prev != null && next != null -> Triple(shown(prev.first, next.first, prev.second, next.second), prev.second, next.second)
            next != null -> Triple(shown(list.first().first, next.first, list.first().second, next.second), list.first().second, next.second)
            tomorrowFajr != null -> Triple("الفجر", list.last().second, tomorrowFajr.time)
            else -> null
        }
    }

    /**
     * عدّاد واحد لكل الشاشات: بياخد الفرق بالمللي ثانية (مش بالثواني) ويرجّع كلامًا عربيًا.
     * الأرقام غربية افتراضيًا ومعزولة LRI/PDI عشان ما تنقلبش في السياق العربي.
     */
    fun leftText(msLeft: Long, arabic: Boolean): String {
        if (msLeft <= 0) return "حان الوقت بحساب التطبيق"
        val totalMin = msLeft / 60_000L
        if (totalMin < 1) return "أقل من دقيقة"
        val h = totalMin / 60
        val m = totalMin % 60
        // من غير علامات عزل LRI/PDI: الأرقام غربية، والعزل كان بيطلع حرفًا غريبًا بعد الرقم في الدقات الصغيرة
        fun num(n: Long): String = com.daftari.app.U.digits("$n", arabic)
        // 18 ديسمبر 2026: نفس صيغة countdownAr — قصيرة وثابتة الطول، زي باقي التطبيق.
        if (h > 0 && m > 0) return "باقي " + num(h) + " س " + num(m) + " د"
        if (h > 0) return "باقي " + num(h) + " س"
        return "باقي " + num(m) + " د"
    }
}
