package com.daftari.app.tools

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.Tafsir3
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Ui

/**
 * شاشة التفسير: الآية من quran.db، وتحتها نصوص الكتب الثلاثة المسموح بها.
 * نصوص التفسير تُعرض كما وردت (اقتباسات المؤلف حرفية) ولا تُعدّل ولا تُختصر.
 * الآيات التي لا تفسير لها في المصدر تظهر بحالة صريحة، لا بصفحة فارغة.
 */
class Tafsir3Screen : ToolScreen() {
    override val screenTitle = "التفسير"

    private var sura = 1
    private var ayah = 1

    companion object {
        fun of(sura: Int, ayah: Int): Tafsir3Screen = Tafsir3Screen().apply {
            arguments = Bundle().apply { putInt("sura", sura); putInt("ayah", ayah) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sura = arguments?.getInt("sura", 1)?.coerceIn(1, 114) ?: 1
        ayah = arguments?.getInt("ayah", 1)?.coerceAtLeast(1) ?: 1
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        col.addView(Ui.muted(ctx, "سورة " + QuranDb.SURA_NAMES[sura - 1] + " • الآية " + U.digits("$ayah")))

        // ١) نص الآية: من قاعدة المصحف فقط
        val ayahCard = Ui.card(ctx, true)
        ayahCard.gravity = Gravity.RIGHT
        val ayahText = try {
            QuranDb.ayahs(ctx, sura).firstOrNull { it.first == ayah }?.second
        } catch (e: Throwable) { CrashGuard.log(e); null }
        val ayahTv = Ui.body(ctx, ayahText ?: "تعذّر قراءة نص الآية من قاعدة المصحف", 20f)
        try { ayahTv.typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {}
        // كارت الآية قابل للطي وبحد أقصى 40% من ارتفاع الشاشة؛ التفسير هو الهدف من الشاشة.
        val ayahScroll = android.widget.ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            addView(ayahTv)
            layoutParams = LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.4f).toInt())
            isVerticalScrollBarEnabled = false
        }
        ayahCard.addView(ayahScroll)
        var expanded = true
        ayahCard.addView(Ui.button(ctx, "طيّ الآية") {
            expanded = !expanded
            ayahScroll.layoutParams = LinearLayout.LayoutParams(-1, if (expanded) (resources.displayMetrics.heightPixels * 0.4f).toInt() else (resources.displayMetrics.density * 90).toInt())
            ayahScroll.requestLayout()
        })
        col.addView(ayahCard)

        // ٢) الكتب الثلاثة
        for (id in Tafsir3.BOOKS) {
            val card = Ui.card(ctx)
            val meta = Tafsir3.card(ctx, id)
            card.addView(Ui.heading(ctx, meta?.title ?: Tafsir3.label(ctx, id)))
            if (meta != null && meta.authors.isNotBlank()) {
                card.addView(Ui.muted(ctx, meta.authors + (if (meta.deathLine.isNotBlank()) " • " + meta.deathLine else "")))
            }
            val e = Tafsir3.entry(ctx, id, sura, ayah)
            if (e == null) {
                card.addView(Ui.muted(ctx, "هذا الكتاب غير متاح في هذه النسخة."))
            } else if (e.isDup) {
                // النص موجود بس مع الآية اللي قبلها — بنقول كده بدل «لم يرد».
                card.addView(Ui.muted(ctx, "التفسير مذكور مع الآية " + e.dupOf))
            } else if (e.isMissing) {
                card.addView(Ui.muted(ctx, Tafsir3.missingLabel(ctx, id)))
            } else {
                for (p in e.paragraphs) {
                    val t = Ui.body(ctx, p, 18f)
                    try { t.typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {}
                    t.setLineSpacing(0f, 1.45f)
                    card.addView(t)
                }
            }
            // ١ يناير ٢٠٢٧ — **مصدر السورة مش مصدر الكتاب.** لو السورة دي من طبعة تانية،
            // السطر بيسمّيها؛ ولو مش منها بنقول إن الكتاب فيه أكتر من مصدر بدل ما نسكت.
            val sline = meta?.sourceLine(sura) ?: ""
            if (sline.isNotBlank()) {
                card.addView(Ui.muted(ctx, "مصدر السورة: " + sline))
            } else if (meta != null && meta.partialNote.isNotBlank() && meta.suraSourceLines.isNotEmpty()) {
                card.addView(Ui.muted(ctx, meta.partialNote))
            }
            if (meta != null && meta.sourceUrl.isNotBlank()) {
                card.addView(Ui.muted(ctx, "المصدر: " + meta.sourceUrl))
            }
            col.addView(card)
        }

        // ٣) تنقّل بسيط بين الآيات
        val nav = Ui.card(ctx)
        nav.addView(Ui.heading(ctx, "انتقل إلى آية"))
        nav.addView(Ui.body(ctx, "أدخل رقم السورة ورقم الآية.", 13f))
        nav.addView(Ui.button(ctx, "تغيير الآية") {
            form("سورة:آية", listOf("رقم السورة (1-114)", "رقم الآية"), listOf("$sura", "$ayah"), setOf(0, 1)) { v ->
                val s = com.daftari.app.U.parseInt(v.getOrNull(0) ?: "") ?: sura
                val a = com.daftari.app.U.parseInt(v.getOrNull(1) ?: "") ?: ayah
                try {
                    parentFragmentManager.beginTransaction()
                        .replace(com.daftari.app.R.id.container, of(s.coerceIn(1, 114), a.coerceAtLeast(1)))
                        .addToBackStack(null).commit()
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        })
        col.addView(nav)

        // ٤) سطر الحقوق
        col.addView(TextView(ctx).apply {
            text = "نصوص التفسير ملك أصحابها ومصادرها، وتُعرض كما وردت بلا تعديل. الآية وحدها من قاعدة المصحف في التطبيق."
            textSize = resources.getDimension(R.dimen.text_px_10)
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.muted, null))
        })
    }
}
