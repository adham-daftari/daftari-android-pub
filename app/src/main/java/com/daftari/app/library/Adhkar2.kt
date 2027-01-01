package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * الأذكار الجديدة: ٦٠ ذكرًا في مجموعات، من الصحيحين، بمقاطع (دعاء / كلام راوٍ).
 * النص يُعرض كما ورد، وكلام الراوي بلون أفتح مع سطر يوضّح ذلك.
 */
object Adhkar2 {

    /**
     * توكنات قوالب مبرمجة زي `{{need}}` و`{{deceasedName}}` موجودة في **حقل `narrator`**
     * اللي مش بيترندر. لو واحدة منهم دخلت حقل بيترندر، بتتشال هنا وقت العرض بس —
     * البيانات ما بتتغيّرش.
     */
    private val TEMPLATE by lazy { Regex("\\{\\{[^}]*\\}\\}") }

    fun cleanText(s: String): String = if (s.contains("{{")) TEMPLATE.replace(s, "").trim() else s

    data class Segment(val start: Int, val end: Int, val kind: String)

    /** صيغة أخرى للذكر: نصها ومصدرها كما وردا في الحزمة، بلا دمج ولا ترجيح من عندنا. */
    data class Variant(val text: String, val source: String, val number: Int?)
    /** حكم واحد على الذكر بقائله ومصدره، زي ما وصل من المدقق. */
    data class Ruling(val grade: String, val by: String, val source: String, val url: String)

    /** مقطع قرآني جوه المتن: [start,end) على `text`، وسورة/آياته. */
    data class QSpan(val start: Int, val end: Int, val surah: Int, val ayahFrom: Int, val ayahTo: Int)

    data class Entry(
        val id: String,
        val section: String,
        val text: String,
        val segments: List<Segment>,
        val source: String,
        val number: Int?,
        /** سند المؤلف كما ذكره (للمداخل المنقولة من حصن المسلم). */
        val sanad: String = "",
        /** اسم الباب كما في المصدر («باب: ما يقول إذا أصبح»). */
        val bab: String = "",
        /** صيغ أخرى لنفس الذكر (حزمة v9: dhikr-012 فيه ثلاث صيغ في مدخل واحد). */
        val variants: List<Variant> = emptyList(),
        /**
         * مداخل `narration`: المتن فاضي بقصد، والحكاية في `context`.
         * `displayNote` بيقول للمستخدم إنها حكاية عن فعل النبي ﷺ، مش ذكر يُتلى —
         * الفرق عقائدي مش تنسيقي.
         */
        val context: String = "",
        val displayNote: String = "",
        /** تعليمة الباب المرتبطة بالمدخل (v25: «يَبْدَأُ بِرِجْلِهِ اليُمْنَى»). */
        val instruction: String = "",
        /**
         * عدّ الذكر كما في المصدر («مائة مرة»). v26 الحقل فاضي في الـ٣٠٤ كلهم،
         * وv27 بتحطّه للـ١٦ اللي عدّهم ضايع. الشاشة **مابتضيفش سطر وهو فاضي**،
         * وبتعرضه أول ما يوصل — من غير أي تعديل كود تاني.
         */
        val countNote: String = "",
        /**
         * ٢٠ ديسمبر ٢٠٢٦ — الدرجة وقائلها. قاعدة صاحب التطبيق: البخاري ومسلم الصحة عندهم
         * ضمنية وما بيتكتبش «صحيح»؛ وغيرهم لازم درجة **وقائلها**؛ واللي مش متحقق
         * بيتعرض «الدرجة تحت المراجعة» ومش بيتحسب صحيح بالتقادم.
         */
        val grade: String = "",
        val grader: String = "",
        /**
         * ١ يناير ٢٠٢٧ — شرح الدرجة بالعربي (`grade_note_ar`): «ضعيف عند دار السلام · صحيح عند
         * الألباني». الدرجة لوحدها بتقول الحكم، والسطر ده بيقول **مين قال إيه** لما يكون فيه
         * خلاف أو لما الصفحة المصدر مش عارضة حكم خالص. بيتعرض سطر تاني تحت الدرجة، مش بدلها.
         */
        val gradeNoteAr: String = "",
        /**
         * ٢٠ ديسمبر ٢٠٢٦ — نوع المدخل من البيانات (`entry_type`): `hadith` · `narration` · `ruling`
         * · `athar`. **الأثر مش حديث ضعيف** — الأثر الموقوف على صحابي أو قول تابعي نوع تاني
         * خالص، وعرضه بدرجة حديث غلط في التصنيف مش نقص في الدرجة.
         */
        val entryType: String = "",
        /** قائل الأثر (`athar_by`) — «الحسن البصري» · «عبد الله بن الزبير». */
        val atharBy: String = "",
        /**
         * ٢٠ ديسمبر ٢٠٢٦ — **كل** الأحكام على الذكر لما يكون فيه خلاف. `hisn-209` عليه
         * تلاتة (حسن — الألباني · ضعيف — دار السلام · لم يصح — ابن العربي)، ولو الشاشة
         * كتبت واحد بس يبقى اختارت نيابة عن المستخدم. الترتيب زي ما وصل بالحرف —
         * مفيش ترتيب بالأقوى ولا ترجيح: ترتيب الأحكام حكم شرعي مش قرار عرض.
         */
        val rulings: List<Ruling> = emptyList(),
        /**
         * ٢٠ ديسمبر ٢٠٢٦ (قاعدة صاحب التطبيق) — **الذكر اللي متنه آية قرآنية يتعرض كآية**:
         * النص من `quran.db` بتشكيله، وسورة/آية في ترويسة، والإحالة الحديثية تبقى
         * «مرجع التفسير» تحتها مش مصدر المتن. `hisn-004` = آل عمران ١٩٠–٢٠٠.
         */
        /**
         * ٢٠ ديسمبر ٢٠٢٦ — مقاطع قرآنية **جوه** ذكر أطول (`quran_spans`): كل مقطع بموضعه
         * في النص وبسورته وآياته. الشاشة بتعرض المقطع من `quran.db`، والباقي ذكر عادي.
         */
        val quranSpans: List<QSpan> = emptyList(),
        val quranSurah: Int = 0,
        val quranFrom: Int = 0,
        val quranTo: Int = 0,
        val tafsirRef: String = ""
    ) {
        /** النص اللي بيتعرض فعلًا: المتن، وإلا الحكاية. */
        val displayText: String get() = if (text.isNotBlank()) text else context

        /**
         * نص الذكر اللي المستخدم بيقوله: مقاطع `dua` **و`quran`**.
         * `quran` كانت بتتسقط من المتن وتظهر في «الثواب» — آية قرآنية في خانة الثواب.
         */
        val duaText: String
            get() {
                val d = segments.filter { it.kind == "dua" || it.kind == "quran" }
                if (d.isEmpty()) return text
                return d.sortedBy { it.start }.joinToString(" ") { text.substring(it.start.coerceIn(0, text.length), it.end.coerceIn(0, text.length)).trim() }
            }

        /**
         * كلام الراوي ووصف الثواب والحكم: يتعرض منفصلًا معلَّم، مش مخلوط بالدعاء.
         * `quran` مستثنى: ده قرآن بيتقال جوّه الذكر، مكانه المتن مش بلوك «ملاحظة».
         */
        val otherParts: List<Pair<String, String>>
            get() = segments.filter { it.kind != "dua" && it.kind != "quran" }.sortedBy { it.start }.map {
                it.kind to text.substring(it.start.coerceIn(0, text.length), it.end.coerceIn(0, text.length)).trim()
            }
    }
    /** رابط داخلي لباب تاني في نفس الشاشة. */
    data class LinkRef(val label: String, val group: String)

    data class Group(
        val name: String,
        val entries: List<Entry>,
        /** ملاحظة الباب: للأبواب اللي المؤلف سرد فيها أسبابًا بإحالات بلا متون أذكار. */
        val note: String = "",
        val links: List<LinkRef> = emptyList(),
        /** اسم الباب نضيف من عنوان المرجع، بلا افتتاحية ذكر ولا مسافات جوه الحروف. */
        val titleClean: String = "",
        /** book = باب من الكتاب، app_category = تصنيف تحريري في التطبيق. */
        val kind: String = "",
        /**
         * تعليمة الباب (v19: «يَبْدَأُ بِرِجْلِهِ اليُمْنَى»). بتترندر تحت العنوان.
         * `chapter_instruction_source` **ما بيترندرش**: ده مصدر، مكانه شاشة المصادر.
         */
        val instruction: String = "",
        /** معرّف الباب في البيانات (`ch-132`) — ASCII، بيتستخدمه مسار الفحص بدل الاسم العربي. */
        val id: String = ""
    )

    private var cached: List<Group>? = null

    /**
     * آخر خطأ حصل في فك حزمة الأذكار، أو null لو الفك نجح.
     * الشاشات بتقراه عشان تفرّق بين «الحزمة فاضية» و«الفك فشل» — قبل كده كان الفشل
     * بيتبلع ويرجّع قائمة فاضية، فالشاشات كانت بتقع بعديه من غير سبب ظاهر.
     */
    @Volatile var lastError: Throwable? = null
        private set


    /**
     * مفتاح مقارنة العناوين: النص اللي المستخدم بيشوفه بعد شيل الحركات وتوحيد الألف والياء والتاء.
     * عنوانان بيتساووا هنا = المستخدم بيشوف بابين بنفس الاسم بالحرف. ده عيب ظاهر، مش تفصيلة بيانات،
     * ومش بيتحلّ بالعين لأن الفرق بيبقى حركات مش بتترندر.
     */
    fun titleKey(s: String): String {
        val noTashkeel = s.replace(Regex("[\u0617-\u061A\u064B-\u0652\u0670\u0640]"), "")
        val unified = noTashkeel
            .replace('\u0623', '\u0627').replace('\u0625', '\u0627')
            .replace('\u0622', '\u0627').replace('\u0671', '\u0627')
            .replace('\u0649', '\u064A').replace('\u0629', '\u0647')
        return unified.replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    /**
     * كل زوج أبواب عنوانه بيتطابق بعد شيل الحركات. المفروض يرجّع قائمة فاضية دايماً.
     * المقارنة بتستخدم `titleClean` (الاسم اللي بيتعرض) مش `name` الخام.
     */
    fun titleCollisions(gs: List<Group>): List<Pair<Group, Group>> {
        val byKey = LinkedHashMap<String, MutableList<Group>>()
        for (g in gs) {
            val shown = g.titleClean.ifBlank { g.name }
            byKey.getOrPut(titleKey(shown)) { ArrayList() }.add(g)
        }
        val out = ArrayList<Pair<Group, Group>>()
        for ((_, list) in byKey) if (list.size > 1) for (i in 1 until list.size) out.add(list[0] to list[i])
        return out
    }

    fun groups(ctx: Context): List<Group> {
        cached?.let { return it }
        lastError = null
        val out = ArrayList<Group>()
        try {
            val js = JSONObject(ctx.assets.open("library2/adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("groups") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                val ents = ArrayList<Entry>()
                val ea = g.optJSONArray("entries") ?: continue
                for (j in 0 until ea.length()) {
                    val e = ea.optJSONObject(j) ?: continue
                    val segs = ArrayList<Segment>()
                    e.optJSONArray("segments")?.let { sa ->
                        for (k in 0 until sa.length()) {
                            val s = sa.optJSONObject(k) ?: continue
                            segs.add(Segment(s.optInt("start"), s.optInt("end"), s.optString("kind")))
                        }
                    }
                    val src = e.optJSONObject("source")
                    val vars = ArrayList<Variant>()
                    e.optJSONArray("variants")?.let { va ->
                        for (k in 0 until va.length()) {
                            val v = va.optJSONObject(k) ?: continue
                            // v25 بيجي فيه الصيغة بشكلين: {text, role} (موضع الصيغة) أو
                            // {text, note, num, corpus_num}. بنعرض اللي موجود فعلًا ومش بنخترع مصدر.
                            val vs = v.optJSONObject("source")
                            val srcLine = listOf(vs?.optString("book") ?: "", vs?.optString("kitab") ?: "")
                                .filter { it.isNotBlank() }.joinToString(" • ")
                                .ifBlank { v.optString("role") }
                                .ifBlank { cleanText(v.optString("note")) }
                            vars.add(Variant(
                                text = cleanText(v.optString("text")),
                                source = srcLine,
                                number = vs?.optInt("number")?.takeIf { it > 0 }
                                    ?: v.optInt("num").takeIf { it > 0 }
                            ))
                        }
                    }
                    ents.add(
                        Entry(
                            id = e.optString("id"),
                            section = e.optString("section"),
                            text = cleanText(e.optString("text")),
                            segments = segs,
                            // رصاصة واحدة ما تطلعش لو حقل فاضي (كانت بتطلع « • » لوحده).
                            source = listOf(src?.optString("book") ?: "", src?.optString("kitab") ?: "")
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            bab = cleanText(src?.optString("bab") ?: ""),
                            number = src?.optInt("number"),
                            sanad = cleanText(e.optString("sanad")),
                            variants = vars,
                            context = cleanText(e.optString("context")),
                            displayNote = cleanText(e.optString("display_note_ar")),
                            instruction = cleanText(e.optString("chapter_instruction")),
                            countNote = cleanText(e.optString("count_note")),
                            grade = cleanText(e.optString("grade")),
                            grader = cleanText(e.optString("grader")),
                            gradeNoteAr = cleanText(e.optString("grade_note_ar")),
                            entryType = cleanText(e.optString("entry_type")),
                            atharBy = cleanText(e.optString("athar_by")),
                            quranSpans = buildList {
                                val sa = e.optJSONArray("quran_spans") ?: return@buildList
                                for (k in 0 until sa.length()) {
                                    val o = sa.optJSONObject(k) ?: continue
                                    val su = o.optInt("surah"); val f = o.optInt("ayah_from")
                                    if (su <= 0 || f <= 0) continue
                                    add(QSpan(o.optInt("start"), o.optInt("end"), su, f,
                                        o.optInt("ayah_to").takeIf { it >= f } ?: f))
                                }
                            },
                            quranSurah = e.optJSONObject("quran")?.optInt("surah") ?: 0,
                            quranFrom = e.optJSONObject("quran")?.optInt("ayah_from") ?: 0,
                            quranTo = e.optJSONObject("quran")?.optInt("ayah_to") ?: 0,
                            tafsirRef = cleanText(e.optString("tafsir_ref_ar")),
                            rulings = buildList {
                                val ra = e.optJSONArray("rulings") ?: return@buildList
                                for (k in 0 until ra.length()) {
                                    val r = ra.optJSONObject(k) ?: continue
                                    val g = cleanText(r.optString("grade"))
                                    val b = cleanText(r.optString("by"))
                                    if (g.isBlank() || b.isBlank()) continue
                                    add(Ruling(g, b, cleanText(r.optString("source")), r.optString("url")))
                                }
                            }
                        )
                    )
                }
                val links = ArrayList<LinkRef>()
                g.optJSONArray("links")?.let { la ->
                    for (k in 0 until la.length()) {
                        val l = la.optJSONObject(k) ?: continue
                        links.add(LinkRef(l.optString("label"), l.optString("group_name").ifBlank { l.optString("group") }))
                    }
                }
                // v25 بيحط `chapter_instruction` على المدخل (hisn-020/021) مش على الباب.
                // لو الباب كله بيشير لتعليمة واحدة، بتترندر تحت العنوان زي ما الطلب؛
                // لو مختلفة، كل واحدة بتترندر جوه كارت مدخلها.
                val entryInstr = ents.map { it.instruction }.filter { it.isNotBlank() }.distinct()
                val groupInstr = cleanText(g.optString("chapter_instruction"))
                    .ifBlank { if (entryInstr.size == 1) entryInstr.first() else "" }
                val name = g.optString("name")
                val clean = g.optString("title_clean").ifBlank { AdhkarTitle.clean(name) }
                out.add(Group(
                    name, ents, cleanText(g.optString("note")), links, clean,
                    g.optString("title_kind"), groupInstr, g.optString("id")
                ))
            }
        } catch (e: Throwable) {
            lastError = e
            CrashGuard.log(e)
        }
        // تعارض أسماء الأبواب: بنسجّله بصوت عالي في سجل الأعطال بدل ما يعدّي ساكت.
        // **ما بنرميش استثناء** — التطبيق ما بيقعش عشان تعارض بيانات؛ الشاشة بتفضل شغالة
        // والاختبار `AdhkarTitleCollisionTest` هو اللي بيفشل البناء لما التعارض يتصلّح.
        if (lastError == null) {
            val col = titleCollisions(out)
            if (col.isNotEmpty()) {
                try {
                    CrashGuard.log(IllegalStateException(
                        "adhkar title collision: " + col.joinToString(" | ") { (a, b) ->
                            "\"" + (a.titleClean.ifBlank { a.name }) + "\" (" + a.entries.size + ") == " +
                                "\"" + (b.titleClean.ifBlank { b.name }) + "\" (" + b.entries.size + ")"
                        }
                    ))
                } catch (e: Throwable) { }
            }
        }
        // بنخزّن النتيجة بس لو الفك نجح: لو فشل، المحاولة الجاية بتحاول تاني بدل ما تفضل فاضية للأبد.
        if (lastError == null) cached = out
        return out
    }

    fun total(ctx: Context): Int = groups(ctx).sumOf { it.entries.size }
}
