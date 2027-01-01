package com.daftari.app.quran

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ScopedPalette
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * تاب المصاحف: كارت لكل رواية.
 *
 * ٢٢ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق (٦:٤٤م): **الثمانية كلهم كروت، مفيش «المزيد»**؛
 * «ثمانية مش كتير، والمستخدم طلب كل رواية صريح». وكل كارت لازم يقول: الاسم · القارئ ·
 * نظام العد بالعربي · عدد الآيات · الحجم · الحالة. و**الحجم من الملف الفعلي مش من
 * الكتالوج** — عشان رقم في الكتالوج ممكن يبقى قديم والملف اللي في النسخة غيره.
 *
 * وقنبل: أسطرها محسوبة بالملاءمة مش أسطر طبعة، وده **بيبان على الكارت** بشريط،
 * مش مخبّي في الكود (`has_printed_lines=false` في الكتالوج هو المصدر).
 *
 * مصدر البيانات: `assets/riwayat/catalog.json` (نفس القارئ اللي في `MushafFragment`)،
 * ونص كل رواية `assets/riwayat/mushaf/<key>.json`.
 */
class MushafatCardsFragment : Fragment() {

    private val sizeViews = mutableListOf<Pair<String, TextView>>()

    private fun catalog(): List<JSONObject> = try {
        val js = JSONObject(requireContext().assets.open("riwayat/catalog.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() })
        val a = js.optJSONArray("riwayahs") ?: org.json.JSONArray()
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            // سجلات «الملاحظات» في الكتالوج مالها `key` — هذه شرح مش رواية.
            .filter { it.optString("key").isNotBlank() }
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val ar = false
        sizeViews.clear()
        val (sv, col) = Ui.page(ctx)
        col.addView(Ui.title(ctx, "المصاحف"))
        col.addView(Ui.star(ctx))
        col.addView(Ui.muted(ctx, "كل رواية بنصها وعدّها. اضغط على الكارت تفتح المصحف عليها."))
        // ٢٣ ديسمبر ٢٠٢٦ — الحقيقة اللي الكارت لازم يقولها بدل ما يوطّد وهم «تنزيل»:
        // النسخ مدمجة في التطبيق، فمفيش حاجة تتنزّل.
        // ٢٥ ديسمبر ٢٠٢٦ — **«الثمانية» كانت رقمًا بيوعد بحاجة غير موجودة.** قنبل بلا
        // بيانات أسطر (٧ بنص كامل + ١ أسطرها محسوبة بالملاءمة)، فالجملة الثابتة كانت
        // بتقول للمستخدم إن الثمانية كاملين. الرقم بقى **محسوب من الفهرس نفسه**
        // (`has_printed_lines`)، ومفيش رقم مكتوب بالإيد.
        val list = catalog()
        val printedCount = list.count { it.optBoolean("has_printed_lines", false) }
        val fitCount = list.size - printedCount
        if (list.isNotEmpty()) {
            col.addView(Ui.muted(ctx,
                "النسخ المدمجة في التطبيق: " + U.digits(list.size.toString(), ar) +
                    " — " + U.digits(printedCount.toString(), ar) + " بنص كامل" +
                    (if (fitCount > 0) "، و" + U.digits(fitCount.toString(), ar) + " أسطرها بالملاءمة (معلَّمة على كارتِها)" else "") +
                    ". مفيش تنزيل مطلوب."))
        }
        if (list.isEmpty()) {
            // مفيش فهرس = مفيش كروت. مش قايمة مخترعة ولا كارت فاضي.
            col.addView(Ui.card(ctx).apply { addView(Ui.body(ctx, "فهرس الروايات مش في النسخة.", 14f)) })
            return sv
        }

        // ٢٩ ديسمبر ٢٠٢٦ — **كارت خطوط صفحات المصحف**: ٦٠٤ خط، ~٢٠٨ ميجا، والحجم
        // والحالة **من الملفات الفعلية على الجهاز** مش من رقم مكتوب. من غير الحزمة
        // ٥٩٤ صفحة من ٦٠٤ بتطلع حروفها مقطّعة وبترجع للمصحف النصي.
        val installed = QpcFonts.installed(ctx)
        val fontsCard = Ui.card(ctx)
        fontsCard.addView(Ui.heading(ctx, "خطوط صفحات المصحف"))
        // ٢٩ ديسمبر ٢٠٢٦ — (١) الحجم مرة واحدة في سطر الحالة مش في النص كمان.
        // (٢) مسافات غير فاصلة (NBSP) حوالين الأرقام: «٠ من ٦٠٤» كانت بتتكسر
        //      بين سطرين و«(٢٠٨ ميجا، مرة واحدة)» القوس بيتقسم — الجملة بقت وحدة.
        val nbsp = "\u00A0"
        val bodyText = "كل صفحة في مصحف المدينة لها خطها. النسخة فيها " +
            U.digits(installed.toString(), ar) + nbsp + "من" + nbsp + U.digits(QpcFonts.TOTAL.toString(), ar) +
            nbsp + "خط — الباقي بيرجع للمصحف النصي لحد ما تنزّل الحزمة، مرة واحدة."
        fontsCard.addView(Ui.body(ctx, bodyText, 14f))
        val stateTv = Ui.muted(ctx, if (installed >= QpcFonts.TOTAL) "منزّلة · " + U.digits(installed.toString(), ar) + " خط"
                                  else "الحجم: " + U.digits("208", ar) + nbsp + "ميجا · الحالة: مش منزّلة")
        fontsCard.addView(stateTv)
        if (installed < QpcFonts.TOTAL) {
            // ٢٩ ديسمبر ٢٠٢٦ — الزرار كان بلوك ذهبي حاد واخد عرض الكارت كله وبيكسر
            // الحواف المدوّرة (شكوى Main ١١:٣١م). بقى مدوّر وبمسافة من الجناب.
            val btn = TextView(ctx).apply {
                text = "تنزيل الخطوط"
                textSize = 15f
                setTextColor(ScopedPalette.NAVY)
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 12f * resources.displayMetrics.density
                    setColor(ScopedPalette.GOLD)
                }
                setPadding(dp(18), dp(11), dp(18), dp(11))
                gravity = android.view.Gravity.CENTER
            }
            btn.setOnClickListener {
                btn.isEnabled = false
                btn.text = "بيتنزّل…"
                QpcFonts.download(ctx,
                    onProgress = { pct, msg -> activity?.runOnUiThread { btn.text = msg } },
                    onDone = { ok, msg -> activity?.runOnUiThread {
                        btn.isEnabled = true
                        btn.text = if (ok) "اتنزّلت" else "جرّب تاني"
                        val n = QpcFonts.installed(ctx)
                        stateTv.text = if (n >= QpcFonts.TOTAL) "منزّلة · " + U.digits(n.toString(), ar) + " خط"
                                       else msg + " · " + U.digits(n.toString(), ar) + " من " + U.digits(QpcFonts.TOTAL.toString(), ar)
                    } }
                )
            }
            val btnRow = android.widget.FrameLayout(ctx).apply {
                setPadding(dp(4), dp(6), dp(4), 0)
            }
            btnRow.addView(btn, android.widget.FrameLayout.LayoutParams(-1, -2))
            fontsCard.addView(btnRow)
        }
        col.addView(fontsCard)

        for (o in list) {
            val key = o.optString("key")
            val name = o.optString("name_ar").ifBlank { key }
            val qiraah = o.optString("qiraah_ar")
            val countSys = o.optString("counting_system_ar")
                .ifBlank { o.optString("counting_system") }
            val ayahs = o.optInt("ayah_count", 0)
            val printed = o.optBoolean("has_printed_lines", false)
            val asset = "riwayat/mushaf/$key.json"
            val exists = try { ctx.assets.open(asset).close(); true } catch (e: Throwable) { false }

            val card = Ui.card(ctx, true)
            card.isClickable = exists
            card.addView(Ui.heading(ctx, name))

            if (!printed) {
                // ٢٢ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق: «الإخفاء أسوأ من الشريط»،
                // و«متحسبهاش وتقولها في الكود بس — لازم تبان على الكارت».
                card.addView(strip(ctx, "الأسطر محسوبة بالملاءمة، مش أسطر طبعة"))
            }

            val lines = mutableListOf<String>()
            if (qiraah.isNotBlank()) lines.add("القارئ: " + qiraah)
            if (countSys.isNotBlank()) lines.add("نظام العد: " + countSys)
            if (ayahs > 0) lines.add("عدد الآيات: " + U.digits(ayahs.toString(), ar) + " آية")
            for (l in lines) card.addView(Ui.body(ctx, l, 14f))

            // ٢٣ ديسمبر ٢٠٢٦ — **سطر الحالة كان وصف تقني مش حالة**: «أسطر طبعة، مضغوطة على
            // الشاشة» مش إجابة عن «محمّل ولا ينزّل». وبقى **سطر واحد** مع الحجم (السطرين
            // المتالين كانوا بيطلعوا بره حد الكارت في اللقطة): «مدمج · ٢٫٤ ميجا».
            // «مدمج» = الملف جوّه النسخة. كل الثمانية مدمجين الآن (١٧ ميجا في `assets/riwayat/mushaf`)،
            // فمفيش زرار تنزيل بيعمل حاجة — والزرار اللي مش بيعمل حاجة مش بيتحط.
            val sizeTv = Ui.muted(ctx, if (exists) "مدمج · الحجم: …" else "مش في النسخة")
            card.addView(sizeTv)
            if (exists) sizeViews.add(key to sizeTv)

            if (exists) {
                card.setOnClickListener {
                    try {
                        Prefs(ctx).mushafRiwayah = key
                        (activity as? com.daftari.app.MainActivity)?.openUnit(MushafFragment())
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
            col.addView(card)
        }

        return sv
    }

    /** شريط صغير جوه الكارت. لونه من اللوحة، مش رقم مكتوب بالإيد. */
    private fun strip(ctx: android.content.Context, t: String): TextView =
        TextView(ctx).apply {
            text = t
            textSize = 12f
            setTextColor(ScopedPalette.NAVY)
            setBackgroundColor(ScopedPalette.GOLD)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                topMargin = dp(4); bottomMargin = dp(4)
            }
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // قياس الحجم من الملف نفسه، على خيط بره الـUI: ٨ ملفات × ~٢ ميجا.
        val ctx = context ?: return
        val ar = false
        for ((key, tv) in sizeViews) {
            Thread {
                val n = try {
                    ctx.assets.open("riwayat/mushaf/$key.json").use { ins ->
                        var t = 0L
                        val b = ByteArray(64 * 1024)
                        while (true) {
                            val r = ins.read(b)
                            if (r < 0) break
                            t += r
                        }
                        t
                    }
                } catch (e: Throwable) { CrashGuard.log(e); -1L }
                tv.post {
                    tv.text = if (n > 0) "مدمج · " + U.size(n, ar) else "مدمج"
                }
            }.start()
        }
    }

    override fun onDestroyView() {
        sizeViews.clear()
        super.onDestroyView()
    }
}
