package com.daftari.app.tools

import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs

/** كسر شرعي بحساب صحيح (بلا أخطاء الفاصلة العائمة). */
data class Frac(val n: Long, val d: Long) : Comparable<Frac> {
    companion object {
        fun of(n: Long, d: Long): Frac {
            require(d != 0L)
            var nn = n; var dd = d
            if (dd < 0) { nn = -nn; dd = -dd }
            val g = gcd(abs(nn), dd).let { if (it == 0L) 1L else it }
            return Frac(nn / g, dd / g)
        }
        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
        val ZERO = Frac(0, 1)
        val ONE = Frac(1, 1)
    }
    operator fun plus(o: Frac) = of(n * o.d + o.n * d, d * o.d)
    operator fun minus(o: Frac) = of(n * o.d - o.n * d, d * o.d)
    operator fun times(o: Frac) = of(n * o.n, d * o.d)
    operator fun div(o: Frac) = of(n * o.d, d * o.n)
    override fun compareTo(other: Frac): Int = (n * other.d).compareTo(other.n * d)
    fun toDouble() = n.toDouble() / d.toDouble()
    fun text(): String = if (d == 1L) "$n" else "$n/$d"
}

/**
 * حاسبة المواريث للحالات البسيطة فقط: زوج أو زوجات، أب، أم، أبناء، بنات.
 * لا تشمل الإخوة ولا الأجداد ولا أبناء الابن ولا غيرهم؛ في هذه الحالات لا تحسب ويجب سؤال جهة مختصة.
 */
object Inherit {
    data class Input(val husband: Boolean, val wives: Int, val father: Boolean, val mother: Boolean, val sons: Int, val daughters: Int)
    data class Share(val who: String, val count: Int, val total: Frac, val basis: String) {
        val each: Frac get() = Frac.of(total.n, total.d * count)
    }
    data class Result(val shares: List<Share>, val awl: Boolean, val radd: Boolean, val leftover: Frac, val notes: List<String>)

    fun compute(i: Input): Result {
        require(!(i.husband && i.wives > 0)) { "لا يجتمع زوج وزوجة" }
        require(i.wives in 0..4) { "عدد الزوجات من صفر إلى أربع" }
        require(i.sons >= 0 && i.daughters >= 0) { "عدد غير صالح" }
        require(i.husband || i.wives > 0 || i.father || i.mother || i.sons > 0 || i.daughters > 0) { "اختر وارثًا واحدًا على الأقل" }
        val child = i.sons + i.daughters > 0
        val maleDesc = i.sons > 0
        val notes = ArrayList<String>()
        val fixed = ArrayList<Share>()
        val f = { n: Long, d: Long -> Frac.of(n, d) }

        var spouse = Frac.ZERO
        if (i.husband) { spouse = if (child) f(1, 4) else f(1, 2); fixed.add(Share("الزوج", 1, spouse, if (child) "ربع لوجود فرع وارث" else "نصف لعدم الفرع الوارث")) }
        if (i.wives > 0) { spouse = if (child) f(1, 8) else f(1, 4); fixed.add(Share(if (i.wives == 1) "الزوجة" else "الزوجات", i.wives, spouse, (if (child) "ثمن" else "ربع") + " يُقسم بينهن بالتساوي")) }

        if (i.mother) {
            val umariyya = (i.husband || i.wives > 0) && i.father && !child
            when {
                child -> fixed.add(Share("الأم", 1, f(1, 6), "سدس لوجود فرع وارث"))
                umariyya -> { fixed.add(Share("الأم", 1, (Frac.ONE - spouse) / f(3, 1), "ثلث الباقي بعد فرض الزوج أو الزوجة (المسألة العمرية)")); notes.add("المسألة العمرية: زوج أو زوجة مع الأبوين فقط، فللأم ثلث الباقي لا ثلث التركة.") }
                else -> fixed.add(Share("الأم", 1, f(1, 3), "ثلث لعدم الفرع الوارث ولعدم الإخوة في هذه الحاسبة"))
            }
        }
        var fatherAsaba = false
        if (i.father) {
            when {
                maleDesc -> fixed.add(Share("الأب", 1, f(1, 6), "سدس لوجود ابن"))
                i.daughters > 0 -> { fixed.add(Share("الأب", 1, f(1, 6), "سدس فرضًا، ثم الباقي تعصيبًا")); fatherAsaba = true }
                else -> fatherAsaba = true
            }
        }
        if (i.daughters > 0 && i.sons == 0) {
            if (i.daughters == 1) fixed.add(Share("البنت", 1, f(1, 2), "نصف لانفرادها"))
            else fixed.add(Share("البنات", i.daughters, f(2, 3), "الثلثان لتعددهن بلا ابن"))
        }

        var sum = Frac.ZERO; fixed.forEach { sum = sum + it.total }
        val out = ArrayList<Share>()
        var awl = false; var radd = false; var leftover = Frac.ZERO

        if (sum > Frac.ONE) {
            awl = true
            fixed.forEach { out.add(Share(it.who, it.count, it.total / sum, it.basis + " (بعد العول)")) }
            notes.add("عالت المسألة: مجموع الفروض زاد على الواحد فنُقصت الأنصبة بنسبة واحدة.")
        } else {
            fixed.forEach { out.add(it) }
            val rest = Frac.ONE - sum
            if (rest > Frac.ZERO) {
                if (maleDesc) {
                    val units = i.sons * 2L + i.daughters
                    out.add(Share(if (i.sons == 1) "الابن" else "الأبناء", i.sons, rest * f(i.sons * 2L, units), "الباقي تعصيبًا للذكر مثل حظ الأنثيين"))
                    if (i.daughters > 0) out.add(Share(if (i.daughters == 1) "البنت" else "البنات", i.daughters, rest * f(i.daughters.toLong(), units), "الباقي تعصيبًا مع الأبناء"))
                } else if (fatherAsaba) {
                    val idx = out.indexOfFirst { it.who == "الأب" }
                    if (idx >= 0) { val o = out[idx]; out[idx] = Share("الأب", 1, o.total + rest, o.basis + " + الباقي تعصيبًا") }
                    else out.add(Share("الأب", 1, rest, "الباقي تعصيبًا"))
                } else {
                    val nonSpouse = out.filter { it.who != "الزوج" && !it.who.startsWith("الزوج") }
                    if (nonSpouse.isNotEmpty()) {
                        radd = true
                        var base = Frac.ZERO; nonSpouse.forEach { base = base + it.total }
                        val upd = out.map { s -> if (s in nonSpouse) Share(s.who, s.count, s.total + rest * (s.total / base), s.basis + " (مع الرد)") else s }
                        out.clear(); out.addAll(upd)
                        notes.add("ردّ الباقي على أصحاب الفروض غير الزوجين بنسبة فروضهم لعدم وجود عاصب.")
                    } else {
                        leftover = rest
                        notes.add("لا وارث غير الزوج أو الزوجة: حكم الباقي مختلف فيه بين أهل العلم (بيت المال أو الرد على الزوج)، فاسأل جهة مختصة.")
                    }
                }
            }
        }
        return Result(out, awl, radd, leftover, notes)
    }
}

/** التكرار المتباعد (صناديق لايتنر): مدد ثابتة بالأيام. */
object Leitner {
    val GAPS = listOf(1, 2, 4, 8, 16)
    fun next(box: Int, known: Boolean): Int = if (known) minOf(box + 1, GAPS.size - 1) else 0
    fun due(today: LocalDate, box: Int, known: Boolean): LocalDate = today.plusDays(GAPS[next(box, known)].toLong())
}

/** أسئلة اختبار تُولَّد من بيانات المصحف نفسها (عدد الآيات، الترتيب، الجزء)، لا من بنك أسئلة شرعي. */
object QuizGen {
    data class Q(val text: String, val options: List<String>, val answer: Int, val explain: String)
    fun make(rng: java.util.Random, names: Array<String>, counts: IntArray, juzOf: (Int) -> Int): Q {
        val s = rng.nextInt(114) + 1
        val kind = rng.nextInt(4)
        fun opts(correct: String, pool: () -> String): Pair<List<String>, Int> {
            val set = LinkedHashSet<String>(); set.add(correct)
            var guard = 0
            while (set.size < 4 && guard++ < 200) set.add(pool())
            val l = set.toMutableList(); l.shuffle(rng); return l to l.indexOf(correct)
        }
        return when (kind) {
            0 -> { val c = counts[s - 1]; val (o, a) = opts("$c") { (maxOf(3, c + rng.nextInt(21) - 10)).toString() }
                Q("كم عدد آيات سورة ${names[s - 1]}؟", o, a, "سورة ${names[s - 1]}: $c آية.") }
            1 -> { val (o, a) = opts("$s") { (rng.nextInt(114) + 1).toString() }
                Q("ما ترتيب سورة ${names[s - 1]} في المصحف؟", o, a, "سورة ${names[s - 1]} رقمها $s.") }
            2 -> { val (o, a) = opts(names[s - 1]) { names[rng.nextInt(114)] }
                Q("أي سورة ترتيبها $s في المصحف؟", o, a, "الجواب: سورة ${names[s - 1]}.") }
            else -> { val j = juzOf(s); val (o, a) = opts("$j") { (rng.nextInt(30) + 1).toString() }
                Q("في أي جزء تبدأ سورة ${names[s - 1]}؟", o, a, "تبدأ سورة ${names[s - 1]} في الجزء $j.") }
        }
    }
}

/** قفل التطبيق: هل نطلب بصمة/رقم الجهاز الآن؟ */
object LockGate {
    const val GRACE_MS = 60_000L
    fun needs(enabled: Boolean, unlockedAt: Long, now: Long): Boolean =
        enabled && (unlockedAt <= 0L || now - unlockedAt > GRACE_MS)
}

/** نتيجة بحث OpenStreetMap عن المساجد. */
data class Mosque(val name: String, val lat: Double, val lon: Double, val meters: Int)

object Mosques {
    fun parse(json: String, lat: Double, lon: Double): List<Mosque> {
        val out = ArrayList<Mosque>()
        val a = JSONObject(json).optJSONArray("elements") ?: return out
        for (k in 0 until a.length()) {
            val o = a.getJSONObject(k)
            val tags = o.optJSONObject("tags") ?: continue
            val c = o.optJSONObject("center")
            val la = if (o.has("lat")) o.getDouble("lat") else c?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lo = if (o.has("lon")) o.getDouble("lon") else c?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (la.isNaN() || lo.isNaN()) continue
            val name = tags.optString("name:ar").ifBlank { tags.optString("name") }.ifBlank { "مسجد (بلا اسم في الخريطة)" }
            out.add(Mosque(name, la, lo, distance(lat, lon, la, lo)))
        }
        return out.sortedBy { it.meters }
    }
    fun distance(a1: Double, o1: Double, a2: Double, o2: Double): Int {
        val r = 6371000.0
        val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2)
        val dp = p2 - p1; val dl = Math.toRadians(o2 - o1)
        val h = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2)
        return (2 * r * Math.asin(Math.sqrt(h))).toInt()
    }
    fun query(lat: Double, lon: Double, radius: Int): String =
        "[out:json][timeout:25];(node[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radius,$lat,$lon);" +
            "way[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radius,$lat,$lon););out center 60;"
}

/** أيام الصيام التطوع المعروفة، بتواريخها فقط (بلا نصوص شرعية). */
object FastPlan {
    /** hijri: (شهر 0-11, يوم) */
    data class Day(val date: LocalDate, val labels: List<String>, val banned: Boolean)
    fun labels(date: LocalDate, hijri: Pair<Int, Int>): Day {
        val (m, d) = hijri
        val l = ArrayList<String>()
        val banned = (m == 9 && d == 1) || (m == 11 && (d == 10 || d == 11 || d == 12 || d == 13))
        if (!banned) {
            if (date.dayOfWeek == java.time.DayOfWeek.MONDAY) l.add("الاثنين")
            if (date.dayOfWeek == java.time.DayOfWeek.THURSDAY) l.add("الخميس")
            // القاعدة (ومنها ١٣ ذي الحجة = تشريق) في `FastDays`، مش مكررة هنا.
            if (com.daftari.app.prayer.FastDays.isWhiteDay(m, d)) l.add("من الأيام البيض")
            if (m == 11 && d == 9) l.add("يوم عرفة")
            if (m == 0 && d == 10) l.add("يوم عاشوراء")
            if (m == 0 && d == 9) l.add("تاسوعاء")
            if (m == 9 && d in 2..7) l.add("من ستّ شوال")
        }
        return Day(date, l, banned)
    }
}
