package com.daftari.app.library

import android.content.Context
import android.graphics.drawable.GradientDrawable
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
import com.daftari.app.ui.design.Ui

/**
 * فهرس تصنيفات المكتبة (تصميم v4، باليت فاتح): ١٩ تصنيفًا و٩ كتب.
 *
 * - الرأس محسوب من البيانات: «١٩ تصنيفًا · ٩ كتب» — مفيش رقم مكتوب بالإيد.
 * - كل صف: اسم التصنيف · مصدره · وسم الرخصة · عدد المداخل بالجمع الصح.
 * - التصنيف اللي ليه شاشة جاهزة بيدخلها (علامات الساعة الكبرى)؛ والباقي «لسه بيتجهّز»
 *   بلا سهم ومش قابل للضغط — مفيش تصنيف بيودّي على لا شيء.
 * - تنبيه الطب النبوي بيظهر على التصنيف نفسه، مرة واحدة.
 */
class LibraryCatsScreen : Fragment() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(96))
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }

        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.accent, null), 24, pointRight = true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
            contentDescription = "رجوع"
            setOnClickListener { try { parentFragmentManager.popBackStack() } catch (e: Throwable) { CrashGuard.log(e) } }
        })
        bar.addView(TextView(ctx).apply {
            text = "المكتبة"
            textSize = 15f
            setTextColor(ctx.resources.getColor(R.color.heading, null))
            gravity = Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        col.addView(bar)

        val cat = LibraryCatalogLoader.load(ctx)
        if (cat == null) {
            col.addView(TextView(ctx).apply {
                text = "تعذّر تحميل فهرس المكتبة."
                textSize = 15f; gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(24), 0, 0)
            })
            return ScrollView(ctx).apply { addView(col) }
        }

        // 24 Dec 2026 - one logcat line per category when the screen opens. The screen
        // said preparing while the same data says every category is ready, and nobody could
        // tell why from a picture. This turns empty-screen-with-correct-code into
        // "category X is preparing, first missing file Y" in the log next to the shot.
        try {
            val byId = cat.books.associateBy { it.id }
            for (c in cat.categories) {
                val missing = if (c.ready) "" else
                    (c.bookIds.mapNotNull { byId[it] }.firstOrNull { !it.present }?.file ?: "(book not in index)")
                android.util.Log.i(
                    "DAFTARI_LIBCAT",
                    "cat=" + c.name + " state=" + (if (c.ready) "ready" else "preparing") +
                        " books=" + c.bookIds.size + " missing=" + missing
                )
            }
        } catch (e: Throwable) { CrashGuard.log(e) }

        col.addView(TextView(ctx).apply {
            text = cat.headerLine()
            textSize = 11f
            gravity = Gravity.RIGHT
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(2), 0, dp(6))
        })

        for (c in cat.categories) {
            val card = Ui.card(ctx)
            card.contentDescription = c.name
            // مصدر واحد للحقيقة: السهم والضغط بيقروا نفس المتغير، فمستحيل يفترقوا.
            // قبل كده السهم كان بيقرا `c.ready` والضغط بيقرا `c.ready && الاسم == SIGNS_CATEGORY`.
            // ٢٠ ديسمبر ٢٠٢٦ — التصنيف بيتفتح لو عنده كتب متنها موجود في الحزمة.
            // قبل كده كان تصنيف واحد بس (علامات الساعة) قابل للفتح، فمفيش طريق لأي كتاب.
            val hasBooks = cat.books.any { it.present && c.bookIds.contains(it.id) }
            val openable = (c.ready && hasBooks) || c.name == SIGNS_CATEGORY
            val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            if (openable) {
                head.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.muted, null), 16).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(6) }
                })
            }
            head.addView(TextView(ctx).apply {
                text = c.name
                textSize = 15f
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                gravity = Gravity.RIGHT
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            // v5.5: العلامة القصيرة جنب الاسم (`flag`)، بنفس شكل شارات الرخصة.
            if (c.flag.isNotBlank()) head.addView(TextView(ctx).apply {
                text = c.flag
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
                setPadding(dp(8), dp(2), dp(8), dp(2))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(0x00000000)
                    setStroke(dp(1), ctx.resources.getColor(R.color.gold, null))
                }
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) }
            })
            // شارة الرخصة **مش** على صف التصنيف: الترخيص مكانه صفحة الكتاب (قرار التصميم v5).
            card.addView(head)

            if (c.source.isNotBlank()) card.addView(TextView(ctx).apply {
                text = c.source
                textSize = 11f
                gravity = Gravity.RIGHT
                // ٢٣ ديسمبر ٢٠٢٦ — **«من وصايا الرسول» كانت بتحط ست كتب في خانة كتاب واحد.**
                // `source` ساعات بيبقى قايمة مصادر («صحيح البخاري، صحيح مسلم، سنن أبي داود…»)،
                // فالكارت كان بياخد سطرين (١٠٨px) وسط كروت سطر واحد (٥٢px). الخانة دي
                // مكانها **اسم كتاب واحد**: سطر واحد بقصّ، والقايمة الكاملة مكانها شاشة التصنيف.
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(2), 0, 0)
            })

            card.addView(TextView(ctx).apply {
                // ٢٢ ديسمبر ٢٠٢٦ — **الوعد الفاضي أسوأ من الغياب.** تصنيف مالوش أي كتاب
                // مربوط مكان يقول «قيد التجهيز» (اللي معناها «قريب»)، بيقول الحقيقة:
                // «مش متاح في النسخة دي». التصنيف اللي له كتاب ومتنه لسه مش في الحزمة
                // بيفضل «قيد التجهيز» لأنه فعلًا بيتجهّز.
                text = when {
                    c.ready -> LibraryCatalog.entriesCount(c.entries)
                    c.bookIds.isEmpty() -> "مش متاح في النسخة دي"
                    // ٢٣ ديسمبر ٢٠٢٦ — **«١١٢ مدخلًا» على تصنيفين مختلفين.** الرقم في
                    // `catalog.json` متكرر بالغلط (قصص الصحابة والناسخ والمنسوخ الاتنين 112)،
                    // والعدّاد بيعرض رقم مش مقيس من كتاب. طالما الكتاب مش في الحزمة،
                    // مفيش عدّ حقيقي يتقال: بنقول الحالة بلا رقم بدل رقم مخترع.
                    else -> "قيد التجهيز"
                }
                textSize = 11f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(4), 0, 0)
            })

            // السطر الطويل (`notice`) مكانه شاشة التصنيف مش القايمة — القايمة بتاخد `flag` بس.
            // النسخة القديمة اللي كانت بترسمه هنا اتشالت: الشكل انتقل للكارت (`flag` فوق).

            if (openable) {
                card.isClickable = true
                card.setOnClickListener {
                    try {
                        // تصنيف فيه كتب → قايمة كتبه؛ وإلا (علامات الساعة) الشاشة القديمة.
                        val next: androidx.fragment.app.Fragment =
                            if (hasBooks) BooksListScreen.make(c.name) else SignsScreen()
                        parentFragmentManager.beginTransaction()
                            .replace(com.daftari.app.R.id.container, next)
                            .addToBackStack(null).commitAllowingStateLoss()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
            col.addView(card)
        }

        // ٢٤ ديسمبر ٢٠٢٦ — **«كل الكتب» آخر التصنيفات: المدخل اللي يضمن مفيش كتاب ضايع.**
        // المقيس على الحزمة المشحونة: ٥٣ كتاب في الكتالوج، ٤٥ منهم بس مربوطين بتصنيف،
        // و٨ متون معرّفها في الفهرس (`mutoon-aqida-tahawiyya`) مش معرّفها في الكتالوج
        // (`aqida-tahawiyya`). الكتاب كان يتلاقى في البحث وما يتلاقاش في الرفّ.
        // المدخل ده بيقرا الفهرس نفسه، فمستحيل كتاب مفهرس يفضل برّه.
        // ٢٦ ديسمبر ٢٠٢٦ — نفس القاعدة: الشاشة بتنادي التجهيز بنفسها.
        try { LibraryBoot.start(ctx) { } } catch (e: Throwable) { CrashGuard.log(e) }
        val indexedCount = try { LibraryBoot.open(ctx)?.indexedBooks()?.size ?: 0 } catch (e: Throwable) { CrashGuard.log(e); 0 }
        val allCard = Ui.card(ctx)
        allCard.contentDescription = BooksListScreen.ALL_BOOKS
        val allHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        allHead.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.muted, null), 16).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(6) }
        })
        allHead.addView(TextView(ctx).apply {
            text = BooksListScreen.ALL_BOOKS
            textSize = 15f
            setTextColor(ctx.resources.getColor(R.color.heading, null))
            gravity = Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        allCard.addView(allHead)
        allCard.addView(TextView(ctx).apply {
            text = "الفهرس كله — بما فيه الكتب اللي مش مربوطة بتصنيف"
            textSize = 11f
            gravity = Gravity.RIGHT
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(2), 0, 0)
        })
        allCard.addView(TextView(ctx).apply {
            text = if (indexedCount > 0) LibraryCatalog.shelfLine(indexedCount) else "الفهرس لسه بيتجهّز"
            textSize = 11f
            gravity = Gravity.RIGHT
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(4), 0, 0)
        })
        allCard.isClickable = true
        allCard.setOnClickListener {
            try {
                parentFragmentManager.beginTransaction()
                    .replace(com.daftari.app.R.id.container, BooksListScreen.makeAll())
                    .addToBackStack(null).commitAllowingStateLoss()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        col.addView(allCard)
        return ScrollView(ctx).apply { addView(col) }
    }

    private fun tag(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 10f
        setPadding(dp(6), dp(2), dp(6), dp(2))
        setTextColor(ctx.resources.getColor(R.color.accent_ink, null))
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(0x00000000)
            setStroke(dp(1), ctx.resources.getColor(R.color.gold, null))
        }
    }

    companion object {
        /** التصنيف اللي شاشته جاهزة فعلًا. */
        const val SIGNS_CATEGORY = "علامات الساعة الكبرى"
    }
}
