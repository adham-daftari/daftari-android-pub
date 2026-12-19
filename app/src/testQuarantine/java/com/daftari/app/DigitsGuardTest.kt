package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس الأرقام — **حاجز، مش تقرير.**
 *
 * ١٨ ديسمبر ٢٠٢٦. **التطبيق بيستخدم `1234`.** إعداد «أرقام عربية شرقية» اتشال من
 * الأربع كنترولات (`SettingsScreen` · `MoreFragment` · `P03Profile` · `Itm351`)،
 * فمفيش كاتب لـ`Prefs.arabicDigits`، والقيمة تفضل `false`، و`U.digits()` بترجّع النص
 * زي ما هو. القاعدة بقت مفروضة بالبنية — والتست ده بيمنع رجوعها.
 *
 * ## القاعدة (اللي اتقلبت)
 * **`[\u0660-\u0669]` (٠-٩) في أي نص بيوصل للمستخدم = فشل.**
 * مش «الرقم لازم يتلفّ في wrapper» — الجملة دي كان معناها «هيطلع لاتيني مهما اختار
 * المستخدم»، وبعد شيل الإعداد مالهاش معنى. الـwrappers تفضل في الكود (مصدر واحد)
 * بس مش هي اللي الحارس بيقيسها.
 *
 * ## الاستثناء الوحيد: `// quran-ok: سبب`
 * - على **نفس السطر** بس، والسبب ١٠ حروف على الأقل، وبيتكتب ليه: آية أو رقم شرعي
 *   (عدد ركعات، نصاب، آيات سورة) — مش «نص عربي».
 * - **أي `// quran-ok:` على سطر مش مخالف = فشل (`STALE`)** — عشان مفيش رشّ تعليقات.
 * - السطر المعلَّم مايكونش في البيسلاين.
 *
 * ## البيسلاين: `arabic-digits-baseline.txt` — بينقص بس
 * الـ١٦ موضع اللي كانوا في الشجرة يوم ١٨ ديسمبر. **أي إضافة = فشل**، وأي موضع
 * بيتصلح **لازم يتشال من الملف** — عشان السقف ينزل ومحدش يقدر يكبّره.
 *
 * ## الحدود المعروفة (مش ثقوب مخفية)
 * ١) الحارس بيقرا **السلاسل الحرفية** في سطور العرض. رقم مبني في متغيّر في ملف تاني
 *    (`val s = "١٠"` وبعدين `txt(s)`) مش هيبان — الفحص على مستوى السطر.
 * ٢) التعليقات خارج النطاق بقصد: الشرح العربي بيستخدم ٠-٩ طبيعي.
 * ٣) `assets/` و`res/values/strings.xml` خارج النطاق — لو النصوص ات نقلت لهناك،
 *    الحارس محتاج توسيع.
 */
class DigitsGuardTest {

    private val sinks = Regex(
        "\\b(B4|Q|Q2|S|SA|Ui|B2|B6|Ar|PK|S2|M|T|Depth|ToolBase)\\.[A-Za-z_]\\w*\\(" +
        "|setText\\(|\\.text\\s*=|TextView\\(|txt\\(|label\\(|card\\(|toast\\(|" +
        "setMessage\\(|setTitle\\(|setHint\\(|contentDescription\\s*=|setItems\\(|makeText\\("
    )
    private val literals = Regex("\"([^\"\\\\]|\\\\.)*\"")
    private val arabicIndic = Regex("[\\u0660-\\u0669]")
    private val okMark = Regex("//\\s*quran-ok\\s*:\\s*(.*)$")
    private val shadowDecl = Regex("fun\\s+(digits|pct|ar)\\s*\\(")
    private val blockComment = Regex("(?s)/\\*.*?\\*/")

    private fun mainRoot(): File {
        var dir: File? = File("").absoluteFile
        repeat(4) {
            val cand = File(dir, "src/main/java")
            if (cand.isDirectory) return cand
            val mod = File(dir, "app/src/main/java")
            if (mod.isDirectory) return mod
            dir = dir?.parentFile
        }
        error("مش لاقي src/main/java — الحارس مش قادر يفحص، والفحص الغائب مش نجاح.")
    }

    private fun baselineFile(): File {
        var dir: File? = File("").absoluteFile
        repeat(4) {
            val cand = File(dir, "src/test/resources/arabic-digits-baseline.txt")
            if (cand.isFile) return cand
            val mod = File(dir, "app/src/test/resources/arabic-digits-baseline.txt")
            if (mod.isFile) return mod
            dir = dir?.parentFile
        }
        error("مش لاقي arabic-digits-baseline.txt — الحارس بلا بيسلاين = فحص أعمى.")
    }

    private fun baseline(): Set<String> =
        baselineFile().readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()

    private class Hit(val key: String, val marked: Boolean, val reason: String)

    /** سطر واحد: نداء عرض + سترنج فيه ٠-٩؟ السترنج كامل، مش حروف مفردة. */
    private fun hitsInLine(line: String): Boolean {
        val code = line.substringBefore("//")
        if (!sinks.containsMatchIn(code)) return false
        return literals.findAll(code).any { arabicIndic.containsMatchIn(it.value) }
    }

    private fun scan(): List<Hit> {
        val root = mainRoot()
        val hits = ArrayList<Hit>()
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.sortedBy { it.path }.forEach { f ->
            val rel = f.relativeTo(root).path.replace('\\', '/')
            val text = blockComment.replace(f.readText(Charsets.UTF_8)) { m -> "\n".repeat(m.value.count { it == '\n' }) }
            text.split('\n').forEach { line ->
                if (!hitsInLine(line)) return@forEach
                val m = okMark.find(line)
                val key = rel + "|" + line.substringBefore("//").trim().replace(Regex("\\s+"), " ")
                hits.add(Hit(key, m != null, m?.groupValues?.get(1)?.trim() ?: ""))
            }
        }
        return hits
    }

    @Test
    fun `a literal with three Arabic-Indic digits is one violating line, not three`() {
        assertTrue("سطر عرض فيه ٣ أرقام هندية لازم يتحسب ١", hitsInLine("tv.text = \"أول ١٠ وأخيرًا ٣\""))
        assertTrue("سطرين على نفس السطر لسه ١", hitsInLine("tv.text = \"١\"; other.text = \"٢\""))
        assertFalse("تعليق مش سطر عرض", hitsInLine("// tv.text = \"أول ١٠\""))
        assertFalse("أرقام لاتينية مش مخالفة", hitsInLine("tv.text = \"أول 10\""))
        assertFalse("سترنج مفيهوش أرقام", hitsInLine("tv.text = \"أول عشر\""))
    }

    @Test
    fun `no Arabic-Indic digits in user-facing text`() {
        val base = baseline()
        val fresh = scan().filter { it.key !in base }
        assertTrue(
            "فيه ${fresh.size} سطر عرض بيطلع أرقام هندية (٠-٩). التطبيق بيستخدم 1234:\n" +
            fresh.take(40).joinToString("\n") { "  " + it.key } +
            "\nحوّل الرقم لـ1234، أو لو ده نص قرآني اكتب // quran-ok: السبب على نفس السطر.",
            fresh.isEmpty()
        )
    }

    @Test
    fun `a quran-ok mark must have a reason and must sit on a real violation`() {
        val weak = scan().filter { it.marked && it.reason.length < 10 }
        assertTrue(
            "فيه ${weak.size} سطر عليه // quran-ok: بلا سبب كافٍ (١٠ حروف على الأقل):\n" +
            weak.take(40).joinToString("\n") { "  " + it.key },
            weak.isEmpty()
        )
        val marked = scan().filter { it.marked }.map { it.key }.toSet()
        val allHits = scan().map { it.key }.toSet()
        assertTrue("مفيش تعليق quran-ok على سطر مش مخالف ممكن أصلاً.", marked.all { it in allHits })
    }

    @Test
    fun `baseline only shrinks`() {
        val gone = baseline() - scan().map { it.key }.toSet()
        assertTrue(
            "البيسلاين فيه ${gone.size} موضع اتصلح — شيلهم عشان السقف ينزل:\n" +
            gone.take(40).joinToString("\n") { "  " + it },
            gone.isEmpty()
        )
    }

    // ملاحظة خارج نطاق التست ده: الشجرة فيها ٢٠ غلاف أرقام بره ملف Util
    // (في B2Live و B6 و Screens2 و B4Live5 و PrayKit)، ١٦ منهم بيفوّضوا للمنسّق الرسمي.
    // الأربعة اللي محتاجين مراجعة: B2Live:31 · B6:30 · MoneyKit:140 (بيستخدم Locale.US)
    // · Wiring:106. حارس «مصدر واحد» محتاج قاعدة أدق من مطابقة الاسم، ومش في التست ده.
}
