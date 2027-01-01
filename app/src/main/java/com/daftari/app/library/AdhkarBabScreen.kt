package com.daftari.app.library

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.quran.AyahMarkers
import com.daftari.app.ui.design.Ui

/**
 * شاشة الباب: قراءة متتابعة، كارت لكل ذكر، وسطر السند آخر الكارت تحت خط شعرة.
 * عنوان الباب في الشريط العلوي، والموضع («١ من ٥») للباب المفتوح مش للإجمالي.
 */
class AdhkarBabScreen : Fragment() {

    companion object {
        private const val ARG = "group"
        private const val ARG_ID = "group_id"

        fun make(groupName: String): AdhkarBabScreen = AdhkarBabScreen().apply {
            arguments = Bundle().apply { putString(ARG, groupName) }
        }
        /**
         * ٢٤ ديسمبر ٢٠٢٦ — **باب افتراضي للمسار المجرّد `AdhkarBab`:** أول باب في الفهرس.
         * جولة اللقطات كتبت `AdhkarBab` بلا معرّف فطلعت `ROUTE_NOT_FOUND`، والشاشة دي فيها
         * زر التشغيل اللي مقاسه ٢px — يعني العيب كان بلا دليل.
         */
        fun first(): AdhkarBabScreen = AdhkarBabScreen()

        /** نفس الشاشة بمعرّف الباب (`ch-132`) — مسار الفحص، بيتفادى تحويل الاسم العربي. */
        fun makeById(groupId: String): AdhkarBabScreen = AdhkarBabScreen().apply {
            arguments = Bundle().apply { putString(ARG_ID, groupId) }
        }
    }


    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val name = arguments?.getString(ARG) ?: ""
        val gid = arguments?.getString(ARG_ID) ?: ""
        val group = Adhkar2.groups(ctx).let { gs ->
            when {
                gid.isNotBlank() -> gs.firstOrNull { it.id == gid }
                name.isNotBlank() -> gs.firstOrNull { it.name == name }
                // مسار مجرّد (`AdhkarBab`) — أول باب، مش شاشة «مش لاقيين القسم».
                else -> gs.firstOrNull()
            }
        }
        // ٢٠ ديسمبر ٢٠٢٦: اسم باب مش موجود كان بيرسم **صفحة فاضية بلا رسالة**
        // (شوفناها بالعين في رن f43aab8 لما الـroute وصل مقطوع). دلوقتي بتقولها وبتدّي رجوع.
        if (group == null) {
            return com.daftari.app.ui.doors.RouteMissingScreen.build(
                ctx,
                "الباب اللي بتحاول تفتحه مش في فهرس الأذكار. يمكن الاسم اتغيّر أو الرابط قديم.",
            ) {
                parentFragmentManager.beginTransaction()
                    .replace(com.daftari.app.R.id.container, Adhkar2Screen())
                    .commitAllowingStateLoss()
            }
        }
        // آخر باب اتفتح — بيغذّي صف «أكمل من حيث توقفت» في فهرس الأذكار.
        // (بيتكتب للباب الموجود بس: الاسم الغلط ما يلوّثش «أكمل من حيث توقفت».)
        if (name.isNotBlank()) prefs.putS("adh_last", name)
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // ٤٨dp ما كانتش كفاية: آخر سطر في الكارت كان بيستخبي تحت شريط التنقّل.
            // ٩٦dp = ارتفاع الشريط + هامش مريح (قرار المصمم ٢٠٢٦-١٢-١٣ ٠١:٠٠).
            setPadding(dp(16), dp(12), dp(16), dp(96))
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.accent, null), 24, pointRight = true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
            setOnClickListener { parentFragmentManager.popBackStack() }
        })
        bar.addView(TextView(ctx).apply {
            text = group?.let { it.titleClean.ifBlank { it.name } } ?: "الأذكار"
            textSize = 15f
            setTextColor(ctx.resources.getColor(R.color.heading, null))
            gravity = Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (group != null && group.entries.isEmpty() && group.note.isNotBlank()) {
            // باب ملاحظة فقط (hisn-ch-045): كلمة «ملاحظة» بدل عدّاد «٠ أذكار».
            // ٢٢ ديسمبر ٢٠٢٦ — **التباين:** `muted` (#6F727A) على `paper` (#F8F1E0)
            // = ٢٫١٢:١، والحد ٤٫٥ للنص العادي. الكلمة ١١sp (٢١px على الشاشة) فمش نص كبير.
            // بقت `heading` (#0F3D2E) = ١٠٫٨:١ على نفس الخلفية، وزيها زي العدّاد تحت.
            bar.addView(TextView(ctx).apply {
                text = "ملاحظة"
                textSize = 11f
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                setPaddingRelative(dp(8), 0, 0, 0)
            })
        }
        if (group != null && group.entries.isNotEmpty()) {
            bar.addView(TextView(ctx).apply {
                text = U.digits(AdhkarCounts.position(1, group.entries.size))
                textSize = 11f
                // ٢٢ ديسمبر ٢٠٢٦ — نفس عيب التباين: العدّاد ١١sp بـ`muted` = ٢٫١٢:١.
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                setPaddingRelative(dp(8), 0, 0, 0)
            })
        }
        col.addView(bar)
        if (group != null && group.note.isNotBlank()) {
            col.addView(TextView(ctx).apply {
                text = group.note; textSize = 15f; setLineSpacing(0f, 1.5f); gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.ink, null)); setPadding(0, dp(10), 0, dp(6))
            })
        }
        if (group != null && group.instruction.isNotBlank()) {
            col.addView(TextView(ctx).apply {
                text = group.instruction
                textSize = 12f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                setPadding(0, dp(4), 0, dp(2))
            })
        }
        group?.links?.forEach { link ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                contentDescription = link.label
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener {
                    try {
                        parentFragmentManager.beginTransaction()
                            .replace(com.daftari.app.R.id.container, AdhkarBabScreen.make(link.group))
                            .addToBackStack(null).commitAllowingStateLoss()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
            row.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.muted, null), 16).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(6) }
            })
            row.addView(TextView(ctx).apply {
                text = link.label
                textSize = 13f
                setTextColor(ctx.resources.getColor(R.color.ink, null))
                gravity = Gravity.RIGHT
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            col.addView(row)
        }
        group?.entries?.forEachIndexed { idx, e ->
            val card = Ui.card(ctx)
            // ٢٢ ديسمبر ٢٠٢٦ — **زرار التشغيل: بيظهر بس لو الذكر له مقطع مسجّل بمصدره.**
            // اللي مالهوش مقطع (٢٥ من ١٠٩) **مفيش له زرار خالص** — لا معطّل ولا رسالة خطأ
            // (قرار صاحب المشروع). والربط من البيانات: `adhkar_id` في `sounds/sounds.json`.
            try {
                if (AdhkarAudio.hasClip(ctx, e.id)) {
                    card.addView(playRow(ctx, e.id))
                }
            } catch (x: Throwable) { CrashGuard.log(x) }
            // ٢٠ ديسمبر ٢٠٢٦ (قاعدة صاحب التطبيق) — متنه آية؟ يتعرض كآية: ترويسة سورة/آية،
            // والنص من `quran.db` بتشكيله مش من نص الذكر، والإحالة الحديثية «مرجع تفسير» تحته.
            val quranText = if (e.quranSurah > 0 && e.quranFrom > 0) {
                try {
                    val to = if (e.quranTo >= e.quranFrom) e.quranTo else e.quranFrom
                    val parts = ArrayList<String>()
                    for (n in e.quranFrom..to) {
                        val a = com.daftari.app.build.sys.QKit.ayah(ctx, e.quranSurah, n)
                        if (a != null) parts.add(a.text.trim() + " \u06DD" + AyahMarkers.arabicNumber(n))
                    }
                    parts.joinToString(" ")
                } catch (x: Throwable) { "" }
            } else ""
            if (e.quranSurah > 0 && e.quranFrom > 0) {
                val to = if (e.quranTo >= e.quranFrom) e.quranTo else e.quranFrom
                val label = if (to > e.quranFrom)
                    com.daftari.app.build.sys.QKit.suraName(e.quranSurah) + " · الآيات " + e.quranFrom + "–" + to
                else com.daftari.app.build.sys.QKit.suraName(e.quranSurah) + " · الآية " + e.quranFrom
                card.addView(TextView(ctx).apply {
                    text = label
                    textSize = 12f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.heading, null))
                    setPadding(0, dp(2), 0, 0)
                })
            }
            addMatn(card, ctx, e, quranText)
            // ٢٠ ديسمبر ٢٠٢٦ — الآية مصدرها القرآن؛ الإحالة الحديثية مرجع تفسير تحتها.
            if (e.tafsirRef.isNotBlank()) card.addView(TextView(ctx).apply {
                text = e.tafsirRef
                textSize = 11f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(2), 0, dp(2))
            })
            // وقت الذكر (`context` = «إِذَا أَصْبَحَ»): سطر مستقل على الكارت، مش في ترويسة الباب.
            // باب «الصباح والمساء» جامع الاتنين، فالمستخدم لازم يشوف الوقت على الذكر نفسه.
            if (e.text.isNotBlank() && e.context.isNotBlank()) card.addView(TextView(ctx).apply {
                text = e.context
                textSize = 12f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(2), 0, dp(2))
            })
            // عدّ الذكر: بيتعرض بس لما الحزمة توفّره. v26 فاضي في الـ٣٠٤، فمفيش سطر فاضي.
            if (e.countNote.isNotBlank()) card.addView(TextView(ctx).apply {
                text = e.countNote
                textSize = 12f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                setPadding(0, dp(2), 0, dp(2))
            })
            if (e.instruction.isNotBlank() && group?.instruction.isNullOrBlank()) card.addView(TextView(ctx).apply {
                text = e.instruction
                textSize = 12f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                setPadding(0, dp(2), 0, dp(2))
            })
            if (e.displayNote.isNotBlank()) card.addView(TextView(ctx).apply {
                text = e.displayNote
                textSize = 11f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(2), 0, dp(4))
            })
            for ((kind, txt) in e.otherParts) {
                // ١٧ ديسمبر ٢٠٢٦: **`instruction` عدد/تعليمة، مش كلام راوي.**
                // كان بيتعرض تحت «كلام الراوي» — و«(ثلاثًا وثلاثين)» عدد مش قول راوي،
                // فالعنوان ده كان بيوهم المستخدم بحاجة غلط. بقى سطر مميّز بلونه
                // وبلا عنوان، و«كلام الراوي» بقت للحكاية (`narrator`) بس.
                if (kind == "instruction") {
                    card.addView(TextView(ctx).apply {
                        text = txt; textSize = 14f; gravity = Gravity.RIGHT
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                        setPadding(0, dp(3), 0, dp(3))
                    })
                    continue
                }
                val label = when (kind) {
                    "narrator" -> "كلام الراوي"
                    "ruling" -> "حكم"
                    "reward" -> "الثواب"
                    else -> "ملاحظة"
                }
                card.addView(TextView(ctx).apply {
                    text = "[$label] $txt"; textSize = 15f; gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null)); setPadding(0, dp(2), 0, dp(2))
                })
            }
            if (e.variants.isNotEmpty()) {
                card.addView(TextView(ctx).apply {
                    text = "صيغ أخرى"
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                    setPadding(0, dp(10), 0, dp(2))
                })
                for (v in e.variants) {
                    if (v.text.isBlank()) continue
                    card.addView(TextView(ctx).apply {
                        text = v.text
                        textSize = 15f
                        try { typeface = resources.getFont(R.font.daftari_meem) } catch (x: Throwable) {}
                        setLineSpacing(0f, 1.5f); gravity = Gravity.RIGHT
                        setTextColor(ctx.resources.getColor(R.color.ink, null))
                        setPadding(0, dp(4), 0, 0)
                    })
                    val numTxt = v.number?.let { U.digits(it.toString()) } ?: ""
                    val line = listOf(v.source, numTxt).filter { it.isNotBlank() }.joinToString(" · ")
                    if (line.isNotBlank()) card.addView(TextView(ctx).apply {
                        text = line
                        textSize = 10f
                        gravity = Gravity.RIGHT
                        setTextColor(ctx.resources.getColor(R.color.muted, null))
                        setPadding(0, dp(2), 0, 0)
                    })
                }
            }
            if (e.sanad.isNotBlank()) {
                card.addView(View(ctx).apply {
                    setBackgroundColor(ctx.resources.getColor(R.color.line, null))
                    layoutParams = LinearLayout.LayoutParams(-1, 1).apply { topMargin = dp(8); bottomMargin = dp(6) }
                })
                card.addView(TextView(ctx).apply {
                    // سند المؤلف: أرقام لاتينية زي كل التطبيق (النص نفسه ما بيتغيّرش).
                    // ١ يناير ٢٠٢٧ — **الأرقام عربي-هندي** (قرار Main): كان بيحوّل السند
                    // لأرقام لاتينية بـ`AdhkarSources.latin`، والقاعدة إن كل رقم بيشوفه
                    // المستخدم عربي-هندي. السند بيتعرض زي ما هو في البيانات.
                    text = e.sanad; textSize = 10f; gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                })
                // ١ يناير ٢٠٢٧ — **الأرقام اللي في السند مش ترقيم التطبيق.** السند بينقل عن
                // طبعة رسالة الحرمين بالجزء والصفحة والرقم، ورقم الطبعة يفرق عن ترقيم سنّة.كوم
                // بواحد أو اتنين. من غير السطر ده المستخدم بيقارن الرقمين ويفتكر إن فيه تناقض.
                // سطر صغير باهت تحت السند — مش تعديل على نص السند نفسه.
                card.addView(TextView(ctx).apply {
                    text = "أرقام السند من طبعة رسالة الحرمين — ممكن تفرق بواحد أو اتنين عن ترقيم التطبيق"
                    textSize = 9.5f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    setPadding(0, dp(2), 0, 0)
                })
            }
            // سطر المصدر الكامل: الكتاب • الباب • رقم الحديث — **بأرقام عربي-هندي** (قاعدة التطبيق).
            // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): لو فيه مصدر مراجَع للذكر، السطر بيبقى `source_line`
            // **حرفيًا** من `adhkar_sources.json` — ما يتجمّعش من حقول. والقديم يفضل رجوع.
            val mapped = com.daftari.app.library.AdhkarSources.of(ctx, e.id)
            // ١٩ ديسمبر ٢٠٢٦ — تشخيص: أي مدخل بيرسم، وهل لقى مصدر. بيتقرا من logcat
            // في الفحص عشان «السطر مش ظاهر» يبان سببه مش يتخمّن.
            try {
                android.util.Log.i("DAFTARI_ADHKAR", "card id=" + e.id + " mapped=" + (mapped != null) +
                    " type=" + (mapped?.type ?: "-"))
            } catch (x: Throwable) { }
            val srcLine = mapped?.sourceLine?.takeIf { it.isNotBlank() }
                ?: listOf(e.source, e.bab, e.number?.let { U.digits(it.toString()) })
                    .filter { !it.isNullOrBlank() }.joinToString(" • ")
            if (srcLine.isNotBlank()) {
                val srcRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, 0)
                }
                srcRow.addView(TextView(ctx).apply {
                    text = srcLine; textSize = 10f; gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                // علامة الاستفهام: تفتح شاشة المصدر بالتفاصيل (`refs`)، والسطر يفضل زي ما هو.
                val refsList = mapped?.refs.orEmpty()
                val mappedType = mapped?.type ?: ""
                if (refsList.isNotEmpty()) {
                    // ٢٣ ديسمبر ٢٠٢٦ — **«؟» كانت غامضة.** المراجع شافها كأنها أيقونة ناقصة
                    // (علامة استفهام لوحدها تحت سطر المصدر). هي في الحقيقة زرار بيفتح حوار
                    // «مصدر الذكر». بقت مكتوبة بكلمتها: «المصدر».
                    srcRow.addView(TextView(ctx).apply {
                        text = "المصدر"; textSize = 10f; gravity = Gravity.CENTER
                        setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                        setPadding(dp(8), 0, 0, 0)
                        setOnClickListener {
                            val msg = refsList.joinToString("\n\n")
                            try {
                                com.daftari.app.ui.design.Dlg.build(ctx)
                                    .setTitle("مصدر الذكر" + if (mappedType.isNotBlank()) " — " + mappedType else "")
                                    .setMessage(msg)
                                    .setPositiveButton("تمام", null).show()
                            } catch (x: Throwable) { com.daftari.app.CrashGuard.log(x) }
                        }
                    })
                }
                card.addView(srcRow)
            }
            // ٢٠ ديسمبر ٢٠٢٦ — سطر الدرجة (قاعدة صاحب التطبيق):
            // البخاري ومسلم: مفيش سطر خالص — الكتاب نفسه هو الحكم، وكتابة «صحيح» بتوهم
            //   إن ده حكم حد.
            // غيرهم: الدرجة **وقائلها** لما تكون في البيانات؛ وإلا «الدرجة تحت المراجعة»
            //   بخط واضح مش باهت، لأنها معلومة المستخدم بيبني عليها.
            // ٢٠ ديسمبر ٢٠٢٦ — الخلاف على الذكر: كل حكم بقائله، والترتيب زي ما وصل.
            // «حسن — الألباني · ضعيف — دار السلام» كفاية، ومفيش سطر شرح ولا ترجيح.
            // ٢٠ ديسمبر ٢٠٢٦ — الأثر نوع مستقل، مش درجة. الموقوف على صحابي أو قول تابعي
            // ما يتعرضش كحديث بدرجة، ولا كحديث ضعيف: «أثر — قائله» بلون محايد.
            val isAthar = e.entryType.equals("athar", ignoreCase = true)
            val gradeLine = if (isAthar) {
                "أثر — " + e.atharBy.ifBlank { "القائل مش مذكور في المصدر" }
            } else when {
                e.rulings.size > 1 -> e.rulings.joinToString(" · ") { it.grade + " — " + it.by }
                e.source.contains("البخاري") || e.source.contains("مسلم") -> ""
                e.rulings.size == 1 -> e.rulings[0].grade + " — " + e.rulings[0].by
                e.grade.isNotBlank() && e.grader.isNotBlank() -> e.grade + " — " + e.grader
                e.grade.isNotBlank() -> e.grade + " — القائل مش متحقق"
                else -> "الدرجة تحت المراجعة"
            }
            if (gradeLine.isNotBlank()) {
                // ٢٠ ديسمبر ٢٠٢٦ — «ضعيف» كانت بتتقرا زي «صحيح» بالظبط (نفس اللون ونفس الحجم).
                // التصنيف على نوع الدرجة (`GradeKind`)، والتمييز بتوكن `error` الموجود في اللوحة
                // **وبعلامة نصية** معاه — اللون لوحده مش كفاية. مفيش لون جديد ومفيش تكبير خط.
                val weak = !isAthar && (e.rulings.any { GradeKind.of(it.grade) == GradeKind.Kind.WEAK } ||
                    GradeKind.of(e.grade) == GradeKind.Kind.WEAK)
                card.addView(TextView(ctx).apply {
                    text = GradeKind.marker(if (weak) GradeKind.Kind.WEAK else GradeKind.Kind.OTHER) + gradeLine
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(
                        ctx.resources.getColor(
                            when {
                                isAthar -> R.color.muted
                                weak -> R.color.error
                                else -> R.color.heading
                            }, null
                        )
                    )
                    setPadding(0, dp(2), 0, 0)
                })
            }
            // ١ يناير ٢٠٢٧ — شرح الدرجة (`grade_note_ar`): سطر تاني تحت الدرجة بنفس محاذاتها،
            // بخط أصغر ولون `muted` — لأنه شرح مش حكم. مش بيتكتب وهو فاضي، ومفيش لون جديد.
            if (e.gradeNoteAr.isNotBlank()) {
                card.addView(TextView(ctx).apply {
                    text = e.gradeNoteAr
                    textSize = 10.5f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    setPadding(0, dp(1), 0, 0)
                })
            }
            col.addView(card)

            // عدّ الذكر بالضغط (١٧ ديسمبر ٢٠٢٦): العدّ كان ضايع — مفيش كاتب للمفتاح.
            // المفتاح من `DhikrCount.key` بنفس الشكل اللي `Adhkar2Screen` بتقراه،
            // واليوم من `T.today()` فالمفتاح بيتغيّر كل يوم لوحده (تصفير يومي).
            try {
                val day = com.daftari.app.tools.T.today()
                // **مصدر واحد للمفتاح** (١٧ ديسمبر ٢٠٢٦): `AdhkarStore` بيبني أبوابه من
                // `Adhkar2.groups` بنفس الترتيب و`id = index + 1`، و`Adhkar2Screen` بتقرا
                // `adh_<يوم>_<s.id>_<فهرس>`. فالمفتاح هنا لازم يكون بنفس المعرّف الرقمي،
                // مش باسم الباب — اسم الباب في مفتاح تاني = نفس مرض «مفيش كاتب».
                // العدد من جدول المدقق بالـ`id` (بيانات `DhikrCounts`)، مش من نص:
                // ممنوع (فعل النبي ﷺ) → بلا عدّاد · بلا عدد → عدّاد مفتوح · رقم → سقف.
                val row = com.daftari.app.library.DhikrCounts.of(ctx, e.id)
                val kind = com.daftari.app.library.DhikrCount.kindOf(row.kind)
                if (!kind.counts || e.text.isBlank()) return@forEachIndexed

                // **مدخل بمشتقات** (hisn-106): الأصلي ما بيعرضش كارت، والمشتقات
                // بتتعرض كروت بعددها — كل كارت بمفتاحه (فهرس العنصر × ١٠ + رقم المشتق)
                // عشان التلات عدّادات يبقوا مستقلين فعلًا.
                val derived = com.daftari.app.library.DhikrCounts.derived(ctx, e.id)
                if (derived.isNotEmpty()) {
                    val phrases = com.daftari.app.library.DhikrCount.phrasesForDerived(
                        e.displayText, e.segments.map { Triple(it.start, it.end, it.kind) })
                    if (phrases.size == derived.size) {
                        val day = com.daftari.app.tools.T.today()
                        val gi = com.daftari.app.library.Adhkar2.groups(ctx).indexOfFirst { it.name == group?.name }
                        if (gi < 0) return@forEachIndexed
                        val sp = com.daftari.app.tools.T.sp(ctx)
                        val digits: (String) -> String = { v -> U.digits(v) }
                        phrases.forEachIndexed { k, phrase ->
                            val dRow = derived[k]
                            val dKind = com.daftari.app.library.DhikrCount.kindOf(dRow.kind)
                            val cap = dRow.cap ?: 0
                            val dck = com.daftari.app.library.DhikrCount.key(day, "${gi + 1}", idx * 10 + k)
                            val c2 = Ui.card(ctx)
                            c2.addView(TextView(ctx).apply {
                                text = phrase
                                textSize = 18f
                                try { typeface = resources.getFont(R.font.daftari_meem) } catch (x: Throwable) {}
                                setLineSpacing(0f, 1.6f); gravity = Gravity.RIGHT
                                setTextColor(ctx.resources.getColor(R.color.ink, null))
                                setPadding(0, dp(4), 0, dp(6))
                            })
                            val counter2 = TextView(ctx).apply {
                                text = com.daftari.app.library.DhikrCount.label(sp.getInt(dck, 0), cap, dKind, digits)
                                textSize = 12f; gravity = Gravity.RIGHT
                                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                                setPadding(0, dp(2), 0, dp(2))
                            }
                            if (prefs.getB("adh_counter", true)) c2.addView(counter2)
                            c2.isClickable = true
                            c2.setOnClickListener {
                                try {
                                    val now = com.daftari.app.library.DhikrCount.afterTap(sp.getInt(dck, 0), cap, dKind)
                                    sp.edit().putInt(dck, now).apply()
                                    counter2.text = com.daftari.app.library.DhikrCount.label(now, cap, dKind, digits)
                                } catch (x: Throwable) { CrashGuard.log(x) }
                            }
                            col.addView(c2)
                        }
                        return@forEachIndexed
                    }
                }
                val gi = com.daftari.app.library.Adhkar2.groups(ctx).indexOfFirst { it.name == group?.name }
                val sectionId = gi + 1
                val ck = com.daftari.app.library.DhikrCount.key(day, "$sectionId", idx)
                val sp = com.daftari.app.tools.T.sp(ctx)
                // **صفر استخراج رقم من نص حر** (قرار المدقق): «مائة مرة في اليوم» هدف يومي
                // مش عدد جلسة. العدد من `DhikrCounts` (جدول صريح)؛ واللي مش في الجدول
                // أو عدده مش رقم واحد → عدّ مفتوح.
                val cap = row.cap ?: 0
                val digits: (String) -> String = { v -> U.digits(v) }
                val counter = TextView(ctx).apply {
                    text = com.daftari.app.library.DhikrCount.label(sp.getInt(ck, 0), cap, kind, digits)
                    textSize = 12f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                    setPadding(0, dp(2), 0, dp(2))
                }
                // لو الباب مش موجود في قايمة المصدر، مفيش معرّف نكتب بيه: مانكتبش مفتاح
                // محدش بيقراه. (ده بالظبط اللي كان بيحصل قبل كده.)
                if (gi < 0) return@forEachIndexed
                // ٢٣ ديسمبر ٢٠٢٦ — **«0» في آخر كل كارت كان بلا معنى.** العدّاد ده عدّاد
                // ضغطات الذكر، ومكانه لما يكون للذكر عدد (cap > 1). الذكر اللي عدده مفتوح
                // أو مرة واحدة كان بياخد «0» ثابت — رقم مش بيعبّر عن حاجة. بقى مايتعرضش.
                if (prefs.getB("adh_counter", true) && cap > 1) card.addView(counter)
                if (row.note.isNotBlank()) card.addView(TextView(ctx).apply {
                    text = row.note
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    setPadding(0, dp(2), 0, dp(2))
                })
                card.isClickable = true
                card.setOnClickListener {
                    try {
                        val now = com.daftari.app.library.DhikrCount.afterTap(sp.getInt(ck, 0), cap, kind)
                        sp.edit().putInt(ck, now).apply()
                        counter.text = com.daftari.app.library.DhikrCount.label(now, cap, kind, digits)
                        if (prefs.getB("adh_vib", true) &&
                            com.daftari.app.library.DhikrCount.isDone(now, cap, kind)) {
                            try {
                                val v = ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                                if (android.os.Build.VERSION.SDK_INT >= 26)
                                    v?.vibrate(android.os.VibrationEffect.createOneShot(35, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                                else @Suppress("DEPRECATION") v?.vibrate(35)
                            } catch (x: Throwable) { CrashGuard.log(x) }
                        }
                    } catch (x: Throwable) { CrashGuard.log(x) }
                }
            } catch (x: Throwable) { CrashGuard.log(x) }
        }
        return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            // ٢٢ ديسمبر ٢٠٢٦ — **٤٧٪ من الشاشة كانت سودة مسطحة في باب «ملاحظة فقط»**
            // (hisn-ch-045، لقطة `adhkar-note-only`: من y=958 لـ2080 بلون `#12100E`).
            // السبب: `col` لونها `paper` بس ارتفاعها wrap_content، فالمساحة اللي تحتها
            // بتاخد خلفية الحاوية (navy). الخلفية بقت على الـScrollView نفسه — أي شاشة
            // محتواها أقصر من الشاشة بتطلع ورقة كاملة، مش نص فوق فراغ أسود.
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
    }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ (قاعدة صاحب التطبيق) — **كلام الله يبان كلام الله** حتى جوه ذكر:
     * لو المتن فيه مقطع قرآني (`quran_spans`)، المقطع بيتعرض من `quran.db` بتشكيله وبرقم
     * سورته وآياته في ترويسة، والباقي نص ذكر عادي. النص المخزّن مش بيتعرض مكان الآية.
     */
    /**
     * ٢٢ ديسمبر ٢٠٢٦ — صف التشغيل. **MediaPlayer واحد** في الشاشة كلها (جوّه `AdhkarAudio`)،
     * فأي ذكر تاني بيتشغّل بيوقف اللي قبله، والخروج من الشاشة بيوقّفه.
     * الصوت المختار من البيانات: الدخين لو موجود، وإلا أول صوت متاح.
     */
    private fun playRow(ctx: android.content.Context, adhkarId: String): LinearLayout {
        val clip = AdhkarAudio.clipFor(ctx, adhkarId)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, 0, 0, dp(6))
        }
        val btn = TextView(ctx).apply {
            text = "\u25B6 تشغيل"
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTextColor(ctx.resources.getColor(R.color.cream, null))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(ctx.resources.getColor(R.color.accent, null))
            }
            contentDescription = "تشغيل صوت الذكر" + (clip?.voice?.let { " — " + it } ?: "")
            isClickable = true
            setOnClickListener {
                try {
                    if (AdhkarAudio.playingId() == adhkarId) {
                        AdhkarAudio.stop()
                        text = "\u25B6 تشغيل"
                    } else {
                        val ok = AdhkarAudio.play(ctx, adhkarId)
                        text = if (ok) "\u25A0 إيقاف" else "\u25B6 تشغيل"
                    }
                } catch (x: Throwable) { CrashGuard.log(x) }
            }
        }
        // ٢٤ ديسمبر ٢٠٢٦ — **الزر اتقاس ٢ بكسل في الـXML وهو شغال فعلًا.**
        // المستخدم بيقول «الصوت مش شغال» واللوج بيقول `state=started`. الصورة مش كفاية
        // تفرّق بين «الارتفاع اتحسب صفر» و«الأب قصّه»: السطر ده بيقول الأرقام الاتنين
        // بعد التخطيط، فالجولة الجاية تجيب سبب مش تخمين.
        row.post {
            try {
                val parent = row.parent as? android.view.View
                android.util.Log.i(
                    "ADHKAR_PLAYBTN",
                    "btn_h=" + btn.height + " btn_measured=" + btn.measuredHeight +
                        " row_h=" + row.height + " row_measured=" + row.measuredHeight +
                        " parent_h=" + (parent?.height ?: -1) +
                        " density=" + ctx.resources.displayMetrics.density
                )
            } catch (x: Throwable) { CrashGuard.log(x) }
        }
        row.addView(btn)
        if (clip != null) {
            row.addView(TextView(ctx).apply {
                text = clip.voice
                textSize = 11f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                setPadding(dp(8), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
        }
        return row
    }

    override fun onDestroyView() {
        // القاعدة: المشغّل بيتوقف لما تخرج من الشاشة.
        try { AdhkarAudio.stop() } catch (e: Throwable) { CrashGuard.log(e) }
        super.onDestroyView()
    }

    private fun addMatn(card: LinearLayout, ctx: android.content.Context, e: com.daftari.app.library.Adhkar2.Entry, quranText: String) {
        if (e.quranSpans.isEmpty()) {
            card.addView(matnView(ctx, if (quranText.isNotBlank()) quranText else e.displayText, true))
            return
        }
        val full = e.displayText
        var pos = 0
        for (sp in e.quranSpans.sortedBy { it.start }) {
            val a = sp.start.coerceIn(0, full.length)
            val b = sp.end.coerceIn(a, full.length)
            if (a > pos) {
                val pre = full.substring(pos, a)
                if (pre.isNotBlank()) card.addView(matnView(ctx, pre, true))
            }
            val to = if (sp.ayahTo >= sp.ayahFrom) sp.ayahTo else sp.ayahFrom
            val label = if (to > sp.ayahFrom)
                com.daftari.app.build.sys.QKit.suraName(sp.surah) + " · الآيات " + sp.ayahFrom + "–" + to
            else com.daftari.app.build.sys.QKit.suraName(sp.surah) + " · الآية " + sp.ayahFrom
            card.addView(TextView(ctx).apply {
                text = label
                textSize = 12f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                setPadding(0, dp(3), 0, 0)
            })
            var txt = ""
            for (n in sp.ayahFrom..to) {
                val ay = try { com.daftari.app.build.sys.QKit.ayah(ctx, sp.surah, n) } catch (x: Throwable) { null }
                if (ay != null) txt = (if (txt.isEmpty()) "" else txt + " ") + ay.text.trim() + " \u06DD" + AyahMarkers.arabicNumber(n)
            }
            val body = if (txt.isNotBlank()) txt else full.substring(a, b)
            card.addView(matnView(ctx, body, false))
            pos = b
        }
        if (pos < full.length) {
            val post = full.substring(pos)
            if (post.isNotBlank()) card.addView(matnView(ctx, post, true))
        }
    }

    private fun matnView(ctx: android.content.Context, body: String, dhikr: Boolean): TextView = TextView(ctx).apply {
        text = if (dhikr) run {
            val (shown, ranges) = AyahBreaks.apply(body, ReaderMark.marks(body))
            val ss = android.text.SpannableString(shown)
            val mark = ctx.resources.getColor(R.color.accent, null)
            for (r in ranges) if (r.last < shown.length) ss.setSpan(
                android.text.style.ForegroundColorSpan(mark), r.first, r.last + 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            ss
        } else body
        textSize = 18f
        try { typeface = resources.getFont(R.font.daftari_meem) } catch (x: Throwable) {}
        setLineSpacing(0f, 1.6f)
        gravity = Gravity.RIGHT
        setTextColor(ctx.resources.getColor(R.color.ink, null))
        setPadding(0, dp(4), 0, dp(6))
    }

}
