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
import com.daftari.app.ui.design.Ui

/**
 * «عن النصوص»: حدود البيانات كما وردت من مصدر الحزم، نصًا كاملًا بلا اختصار.
 * ده بيان ما شُحن وما لم يُشحن، وبيتعرض زي ما هو.
 */
class TextsScreen : Fragment() {

    /**
     * ١٥ ديسمبر ٢٠٢٦: النص كان بيقول «الترقيم … **داخل كل كتاب**» — والملفات أرقامها متصلة
     * على الصحيح كله من أوله لآخره، مش مقسومة على الكتب. المدى بقى **مقروء من
     * `hadith/index.json`** (أول رقم في أول قسم، وآخر رقم في آخر قسم) مش مكتوب بالإيد.
     */
    private fun hadithNumbering(ctx: android.content.Context): String {
        val head = "المشحون من الصحيحين: صحيح البخاري وصحيح مسلم. الترقيم المذكور تحت كل حديث هو ترقيم النسخة الرقمية المنقولة عنها، "
        val tail = " وليس رقمًا لطبعة ورقية معيّنة، ولا يصح الاعتماد عليه للإحالة إلى نسخة مطبوعة."
        val spans = try {
            val js = org.json.JSONObject(ctx.assets.open("hadith/index.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            fun span(book: String): String {
                val secs = js.getJSONObject(book).getJSONArray("sections")
                if (secs.length() == 0) return ""
                val a = secs.getJSONObject(0).optInt("first")
                val b = secs.getJSONObject(secs.length() - 1).optInt("last")
                return "من " + com.daftari.app.U.digits("$a") + " إلى " + com.daftari.app.U.digits("$b")
            }
            val bk = span("bukhari"); val ms = span("muslim")
            if (bk.isBlank() || ms.isBlank()) null
            else "متصل داخل الصحيح كله — البخاري $bk ومسلم $ms — وفيه أرقام غير موجودة في النسخة المنقولة"
        } catch (e: Throwable) { null }
        return head + (spans ?: "متصل داخل الصحيح كله، وفيه أرقام غير موجودة في النسخة المنقولة") + tail
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(28))
        }
        col.addView(Ui.title(ctx, "عن النصوص"))
        col.addView(Ui.muted(ctx, "ما في هذا التطبيق من نصوص، ومن أين جاء، وما لم يُشمل."))

        // نص مكتوب للمستخدم بالفصحى. ملفات limits.txt الداخلية لا تُعرض هنا.
        val library = Ui.card(ctx)
        library.addView(Ui.heading(ctx, "القرآن الكريم"))
        library.addView(Ui.body(ctx, "نص المصحف في التطبيق برواية حفص عن عاصم، بالرسم العثماني، مأخوذ من مشروع Tanzil بلا تعديل في النص. وصور صفحات المصحف من طبعة مجمع الملك فهد لطباعة المصحف الشريف بالمدينة المنورة (طبعة 1441هـ).", 15f))
        library.addView(Ui.muted(ctx, "المصدر: tanzil.net — رخصة المشاع الإبداعي، النسبة 3.0"))
        col.addView(library)

        val hadith = Ui.card(ctx)
        hadith.addView(Ui.heading(ctx, "الحديث"))
        hadith.addView(Ui.body(ctx, hadithNumbering(ctx), 15f))
        hadith.addView(Ui.body(ctx, "لا يعرض التطبيق درجة صحة ولا حكمًا على حديث، ولا ينسب تصحيحًا أو تضعيفًا إلى أحد. ما ورد في الصحيحين يظهر كما ورد، وما لم يرد لا يُنسب إليهما.", 15f))
        hadith.addView(Ui.body(ctx, "بعض الأحاديث يظهر تحتها تنبيه منقول من المصدر نفسه: أن النص مبتور، أو أن الإسناد فقط هو ما ورد والمتن محال على الحديث الذي قبله، أو أن متنه محال على حديث سابق. هذه التنبيهات تظهر بنصها ولا تُخفى.", 15f))
        hadith.addView(Ui.muted(ctx, "كتب السنن والموطأ ورياض الصالحين غير مشحونة في هذه النسخة."))
        col.addView(hadith)

        val tafsir = Ui.card(ctx)
        tafsir.addView(Ui.heading(ctx, "التفسير"))
        tafsir.addView(Ui.body(ctx, "المشحون ثلاثة كتب: التفسير الميسر، والمختصر في تفسير القرآن الكريم، وتفسير الجلالين. نصوصها تُعرض كما كتبها أصحابها بلا تعديل ولا اختصار ولا تلخيص.", 15f))
        tafsir.addView(Ui.body(ctx, "آيات قليلة لا يوجد لها نص تفسير في المصدر، فتُذكر عندها هذه الحال صراحة، ولا يُكتب بديلًا عنها شيء.", 15f))
        col.addView(tafsir)

        val adhkar = Ui.card(ctx)
        adhkar.addView(Ui.heading(ctx, "الأذكار"))
        adhkar.addView(Ui.body(ctx, "الأذكار مأخوذة من الصحيحين. نص الذكر يُعرض وحده، وكلام الراوي أو بيان الثواب يظهر في سطر منفصل بخط أهدأ، حتى لا يختلط كلام النبي ﷺ بكلام غيره.", 15f))
        col.addView(adhkar)

        val notShipped = Ui.card(ctx)
        notShipped.addView(Ui.heading(ctx, "ما لم يُشمل"))
        notShipped.addView(Ui.body(ctx, "لم تُشمل في هذه النسخة كتب التفسير المسندة القديمة، ولا كتب السنن، ولا رياض الصالحين، ولا فتاوى، ولا درجات حديث. لا يذكر التطبيق نصًا دينيًا من تأليفه، ولا يفتي في حكم.", 15f))
        col.addView(notShipped)

        return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
