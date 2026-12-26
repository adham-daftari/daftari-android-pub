package com.daftari.app.library

import com.daftari.app.mushaf.core.Json
import com.daftari.app.mushaf.core.JsonParser

/** بند واحد في كتاب: جزء، صفحة مطبوعة، باب، ونص. */
data class LibraryItem(
    val bookId: String,
    val volume: String,
    val page: String,
    val chapter: String,
    val text: String,
    /** ترتيب السجل داخل الكتاب (1-based) — بديل موضعي لما الصفحة ما تكونش موجودة. */
    val recordNumber: Int = 0,
    /** نص الموضع الجاهز للعرض من الحزمة 1.1.1 (page_label). بيتعرض زي ما هو بلا تنسيق في الكود. */
    val pageLabel: String = "",
    /** رقم الحديث/البند — حقل منفصل، وما ينفعش يتعرض كرقم صفحة. */
    val hadithNumber: String = "",
    /**
     * ملف الحزمة اللي السجل جاي منه (مثال: `1673_fath-al-bari.002`)، ورقم السطر جواه (0-based).
     * الكتب متعددة الأجزاء بتتقسم على ملفات، ورقم السجل داخل الكتاب مش رقم سطر في ملف واحد —
     * الاعتماد عليه كان بيرجّع نص سجل تاني، فالمقتطف يطلع من غير كلمة البحث.
     */
    val srcFile: String = "",
    val srcLine: Int = 0
)

data class LibraryBook(
    val id: String,
    val title: String,
    val author: String,
    val items: List<LibraryItem>
)

/**
 * قاعدة الموضع الوحيدة للعرض — يستخدمها فهرس الذاكرة وفهرس الـFTS معًا، عشان مايبقاش
 * فيه مصدرين للحقيقة يختلفوا. `page_label` جاي جاهز من الحزمة وبيتعرض زي ما هو.
 */
object LibraryLocation {
    /**
     * الموضع اللي المستخدم بيقراه. **كل رقم فيه بيمر على مفتاح الأرقام** (`arabic`)،
     * لأن مفتاح في الإعدادات بيوعد بحاجة ولازم يعملها (قرار 2026-12-13 00:57).
     * `page_label` جاي من الحزمة بمسافات وأرقام لاتينية، فبيمر على المفتاح هو كمان.
     */
    fun of(item: LibraryItem, arabic: Boolean): String {
        val raw = when {
            item.pageLabel.isNotBlank() -> item.pageLabel
            item.page.isNotBlank() ->
                if (item.volume.isNotBlank()) "ج${item.volume} · ص${item.page}" else "ص${item.page}"
            item.volume.isNotBlank() -> "ج${item.volume} · سجل ${item.recordNumber}"
            else -> "سجل ${item.recordNumber}"
        }
        return com.daftari.app.U.digits(raw, arabic)
    }
}

/**
 * ترتيب القراءة. `volume` نص مش رقم: «1»، «2»، و«المقدمة»، «تقديم».
 * المجلدات الأمامية تيجي قبل «1» (مقدمة المحقق في المطبوع قبل المتن)، والصفحة بتبدأ من
 * جديد في كل مجلد فالمفتاح هو (volume_order, page) مش page لوحده.
 */
object LibraryOrder {
    fun volumeOrder(volume: String): Int {
        val v = volume.trim()
        if (v.isEmpty()) return 0
        return v.toIntOrNull() ?: 0
    }

    fun compare(a: LibraryItem, b: LibraryItem): Int {
        val va = volumeOrder(a.volume); val vb = volumeOrder(b.volume)
        if (va != vb) return va - vb
        val pa = a.page.toIntOrNull() ?: Int.MAX_VALUE
        val pb = b.page.toIntOrNull() ?: Int.MAX_VALUE
        if (pa != pb) return pa - pb
        return a.recordNumber - b.recordNumber
    }
}

/** نتيجة بحث واحدة: الكتاب، الباب، الجزء والصفحة المطبوعة، ومقتطف من النص. */
data class LibraryHit(
    val bookId: String,
    val bookTitle: String,
    val chapter: String,
    val volume: String,
    val page: String,
    val snippet: String,
    val score: Int,
    /** سطر الموضع للعرض: رقم الصفحة المطبوعة إن وُجد، وإلا الجزء ورقم السجل. **ما ينفعش يبقى فاضي أو صفر.** */
    val location: String = "",
    /**
     * ٢٠ ديسمبر ٢٠٢٦ — ترتيب السجل في الكتاب. الضغط على النتيجة بيفتح القارئ على الموضع
     * ده بالظبط؛ قبله كانت النتيجة بتوعد بمقتطف ومفيش طريق توصله.
     */
    val recordNumber: Int = 0,
    /**
     * ٢١ ديسمبر ٢٠٢٦ — اسم ملف الجزء (`23708_bidaya-wa-nihaya.002`). الغلاف بيتحدد
     * بالجزء: البداية والنهاية لها غلافين، وبدون الحقل ده الشاشة كانت بترجع null
     * للجزئين وتاخد غلاف مطبعي بدل المحفور.
     */
    val srcFile: String = ""
)

/**
 * قراءة كتب المكتبة بصيغة JSONL: سطر أول = ترويسة الكتاب، وبعده بند لكل سطر.
 * لا تعتمد على أندرويد، فتُختبر على الـJVM.
 */
object LibraryJson {

    fun parse(id: String, jsonl: String, file: String = id): LibraryBook =
        parseLines(id, jsonl.lineSequence(), file)

    /**
     * نفس [parse] بس على تتابع سطور: الملف بيتقرا سطر سطر وبيتساب بعد الكتاب،
     * فمش بيتحمّل كامل في الذاكرة. ١٩ ديسمبر ٢٠٢٦: بناء الفهرس كان بيحمّل نص كل
     * كتاب (٢١٤ ميجا إجمالًا) قبل ما يبدأ، والقياس +١٦١٬٨٧٨KB على شاشة المكتبة.
     */
    fun parseLines(id: String, lines: Sequence<String>, file: String = id): LibraryBook {
        var title = id
        var author = ""
        val items = ArrayList<LibraryItem>(1024)
        var first = true
        var lineIndex = 0
        for (raw in lines) {
            if (raw.isBlank()) continue
            val o = JsonParser.parse(raw).asObj("سطر في $id")
            if (first) {
                first = false
                lineIndex++
                title = (o["book"] as? Json.Str)?.value ?: id
                author = (o["author"] as? Json.Str)?.value ?: ""
                continue
            }
            val item = itemOf(o, id, file, lineIndex, items.size + 1)
            lineIndex++
            if (item == null) continue
            items.add(item)
        }
        return LibraryBook(id, title, author, items)
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **بناء الفهرس بلا تجميع.**
     * `parseLines` بتحط كل سجلات الكتاب في `ArrayList` قبل الكتابة، فالذروة = أكبر كتاب
     * واحد بعد التحويل لكائنات. المقيس تقديرًا: شرح النووي (١٢٫١٥ ميجا) ⇒ **٥٠–٧٠ ميجا**
     * في الرام. على جهاز بمذاكرة ضيقة الـLMK بيقتل التطبيق في نص البناء، و`already`
     * تفضل `false` فكل إقلاع يعيد من الأول — «تقيل قوي وبيطلع لوحده».
     * النسخة دي بتبلّغ كل سجل أول ما يتقري وترجّع (العنوان، المؤلف، العدد) بس.
     * **نفس `itemOf` بالحرف**، فالناتج مطابق للسجلات والبحث.
     */
    fun streamLines(id: String, lines: Sequence<String>, file: String = id,
                    onHeader: (String, String) -> Unit = { _, _ -> },
                    onItem: (LibraryItem) -> Unit): Triple<String, String, Int> {
        var title = id
        var author = ""
        var n = 0
        var first = true
        var lineIndex = 0
        for (raw in lines) {
            if (raw.isBlank()) continue
            val o = JsonParser.parse(raw).asObj("سطر في $id")
            if (first) {
                first = false
                lineIndex++
                title = (o["book"] as? Json.Str)?.value ?: id
                author = (o["author"] as? Json.Str)?.value ?: ""
                // **الترويسة قبل أي سجل** — السجلات بتتكتب وفيها `book_title`، فلازم
                // العنوان يكون معروف قبل أول إدخال. ده اللي بيخلي البحث يرجّع عنوان الكتاب.
                onHeader(title, author)
                continue
            }
            val item = itemOf(o, id, file, lineIndex, n + 1)
            lineIndex++
            if (item == null) continue
            n++
            onItem(item)
        }
        return Triple(title, author, n)
    }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — بند واحد من كائن JSON. نفس رسم الحقول في [parseLines] بالحرف،
     * مكان واحد للاتنين: القارئ التدريجي بيقرا سجل سجل، والفهرس بيقرا الكتاب كله.
     */
    private fun itemOf(o: Json.Obj, id: String, file: String, lineIndex: Int, n: Int): LibraryItem? {
        val text = (o["text"] as? Json.Str)?.value ?: ""
        if (text.isBlank()) return null
        return LibraryItem(
            bookId = id,
            volume = (o["volume"] as? Json.Str)?.value ?: "",
            // بعض الملفات بتستخدم printed_number بدل page — نفس المعنى: رقم الصفحة في المطبوع.
            // الرقم المطبوع اختياري وغير مضمون (المحتوى بيقول إن 81% من السجلات ناقص فيها)،
            // وقيمته بتيجي مرة رقم ومرة نص ومرة null ومرة النص "None". كل الحالات بتترجع "".
            page = textOf(o["page"]) ?: "",
            pageLabel = textOf(o["page_label"]) ?: "",
            hadithNumber = textOf(o["hadith_number"]) ?: textOf(o["printed_number"]) ?: "",
            chapter = cleanChapter((o["chapter"] as? Json.Str)?.value ?: ""),
            text = text,
            recordNumber = n,
            srcFile = file,
            srcLine = lineIndex
        )
    }

    /** سجل واحد من سطر JSONL واحد (بلا ترويسة). للقارئ اللي بيقرا سطر سطر. */
    fun recordOf(id: String, raw: String, file: String, line: Int, n: Int): LibraryItem? = try {
        if (raw.isBlank()) null else itemOf(JsonParser.parse(raw).asObj("سطر في $id"), id, file, line, n)
    } catch (e: Throwable) { null }

    /**
     * ترويسة الكتاب: المصدر والشروط والأساس القانوني والطبعة. بتُقرأ من أول سطر في ملف الكتاب،
     * فإسناد كل كتاب بيجي من بياناته هو — مش كارت واحد للمكتبة كلها.
     */
    data class Header(
        val title: String, val author: String, val edition: String,
        val source: String, val terms: String, val lawfulBasis: String, val termsPage: String
    )

    fun headerOf(jsonl: String): Header? {
        val first = jsonl.lineSequence().firstOrNull { it.isNotBlank() } ?: return null
        val o = try { JsonParser.parse(first).asObj("ترويسة") } catch (e: Throwable) { return null }
        fun f(k: String) = (o[k] as? Json.Str)?.value?.trim() ?: ""
        return Header(f("book"), f("author"), f("edition"), f("source"), f("terms"), f("lawful_basis"), f("terms_page"))
    }

    /** قيمة حقل قد تكون نصًا أو رقمًا أو null أو النص "None"؛ بترجع null لو مش رقم صفحة حقيقي. */
    internal fun textOf(v: Json?): String? {
        val raw = when (v) {
            null, Json.Null -> return null
            is Json.Str -> v.value.trim()
            is Json.Num -> v.value.toLong().toString()
            else -> return null
        }
        if (raw.isEmpty() || raw.equals("none", true) || raw.equals("null", true) || raw == "0") return null
        return raw
    }

    /** الباب بييجي في الملف كنص لقائمة بايثون: "['الباب']" — بناخد النص جواها. */
    internal fun cleanChapter(s: String): String {
        if (s.isBlank()) return ""
        var t = s.trim()
        if (t.startsWith("[")) t = t.removePrefix("[")
        if (t.endsWith("]")) t = t.removeSuffix("]")
        t = t.replace("'", "").replace("\"", "").trim()
        return t.replace(Regex("\\s+"), " ")
    }
}

/**
 * فهرس بحث على نص الكتب كلها.
 *
 * التطبيع (توسيع رموز الترضي والتصلية + حذف التشكيل + توحيد الحروف) بيتم على النص **وقت
 * بناء الفهرس**، مش وقت البحث بس. يعني الصفحة اللي فيها ﷺ متسجلة في الفهرس تحت
 * «صلى الله عليه وسلم»، فالبحث بالعبارة يلاقيها، والبحث بالرمز يلاقيها برضه.
 *
 * العدّادات [totalItems] و[totalChars] بتيجي من الملفات نفسها، و[indexedItems] و
 * [indexedChars] من اللي دخل الفهرس فعلًا — والاختبار بيقارنهم، فما ينفعش نص يتوه.
 */
