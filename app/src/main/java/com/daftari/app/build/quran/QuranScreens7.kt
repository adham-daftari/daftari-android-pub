package com.daftari.app.build.quran

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * الدفعة ٩ — الشاشات السبع اللي كان ليها محتوى مدقَّق ومفيش شاشة بتقراه.
 *
 * كلها نسخ نمط `QItm0035` في `QuranBatch6.kt`: نفس `Q.section` · `Q2.content` ·
 * `Q2.contentCard` · نفس `B4.screen` · نفس الترتيب. مفيش شكل جديد.
 *
 * القاعدة المشتركة: النص والمصدر من ملف المحتوى المدقَّق (`item_id,key,text,source,grade,note`)،
 * والسطر اللي من غير مصدر بيترفض في `Q2.content` نفسه — فمفيش سطر بيتعرض بلا مصدر.
 */

// ---------------------------------------------------------------- ITM-0049
/**
 * القاموس: مصطلحات شرعية · قرآنية · حديثية. `text` = اللفظ، `note` = التعريف.
 * الملف: `mustalahat.csv` بمفاتيح `shari` · `quran` · `nabawi`.
 */
class QItm0049 : Fragment() {
    private lateinit var col: LinearLayout

    private val topics = listOf(
        Triple("shari", "مصطلحات شرعية", "اللفظ وتعريفه"),
        Triple("quran", "مصطلحات قرآنية", "اللفظ وتعريفه"),
        Triple("nabawi", "مصطلحات حديثية", "اللفظ وتعريفه")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "mustalahat")
        val s = Q.section(c, col, "القاموس", "ثلاثة أبواب بمصادرها", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "المحتوى بيوصل من مسار المحتوى المدقَّق بصيغة item_id,key,text,source,grade,note — وsource إجباري.")
        topics.forEach { (key, title, sub) ->
            Q2.contentCard(c, col, title, sub, all.filter { it.key == key }, "محتاج مصدر — الباب ده مستني محتواه المدقَّق.")
        }
        B4.footer(c, col, "الأبواب ثابتة · النصوص بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "القاموس", "شرعية · قرآنية · حديثية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0462
/**
 * مواضع الأسماء: كل اسم، والمواضع اللي ورد فيها. البطاقات بتتبني من البيانات
 * نفسها (اسم لكل بطاقة) مش من قايمة مكتوبة.
 * الملف: `asma_occurrences.csv` بمفتاح `asma`، و`source` = سورة:آية.
 */
class QItm0462 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "asma_occurrences")
        val s = Q.section(c, col, "مواضع الأسماء", "كل اسم ومواضعه", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "المواضع محسوبة من نص المصحف، وكل موضع بمصدره (سورة:آية).")
        if (all.isEmpty()) {
            Q.note(c, s, "محتاج مصدر — مواضع الأسماء لسه ما وصلتش.")
        } else {
            val names = LinkedHashMap<String, Int>()
            all.forEach { r -> names[r.text] = (names[r.text] ?: 0) + 1 }
            names.forEach { (name, n) ->
                Q2.contentCard(c, col, name, Q2.n(c, n) + " موضعًا", all.filter { it.text == name }, "لا مواضع.")
            }
        }
        B4.footer(c, col, "المواضع بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مواضع الأسماء", "كل اسم ومواضعه")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0074
/**
 * مسارات التعلّم: أربعة فنون × ثلاثة مستويات. `grade` هنا معناه **المستوى**
 * (`مبتدئ` / `متوسط` / `متقدم`) مش درجة حديث — الملف ده مفيش فيه حديث.
 * الملف: `masarat.csv` بمفاتيح `aqida` · `fiqh` · `sira` · `tajwid`.
 */
class QItm0074 : Fragment() {
    private lateinit var col: LinearLayout

    private val topics = listOf(
        Triple("aqida", "العقيدة", "مبتدئ · متوسط · متقدم"),
        Triple("fiqh", "الفقه", "مبتدئ · متوسط · متقدم"),
        Triple("sira", "السيرة", "مبتدئ · متوسط · متقدم"),
        Triple("tajwid", "التجويد", "مبتدئ · متوسط · متقدم")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "masarat")
        val s = Q.section(c, col, "مسارات التعلّم", "أربعة فنون × ثلاثة مستويات", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "عنوان كل درس اسم باب من كتابه، والمستوى في عمود grade — مش درجة حديث.")
        topics.forEach { (key, title, sub) ->
            val rows = all.filter { it.key == key }
            Q2.contentCard(c, col, title, sub, rows, "محتاج مصدر — مسار الباب ده لسه ما وصلش.")
        }
        B4.footer(c, col, "الأبواب ثابتة · الدروس بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مسارات التعلّم", "عقيدة · فقه · سيرة · تجويد")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0442
/**
 * خطط التدبر: لكل سورة نقل من تفسير بمصدره، وخطة تقسيم محسوبة من عدد آياتها.
 * `text` = نقل من التفسير، `note` = التقسيم. الوسم في الشاشة «تفسير» مش «وقفة».
 * الملف: `tadabbur_plans.csv` بمفتاح = رقم السورة كنص.
 */
class QItm0442 : Fragment() {
    private lateinit var col: LinearLayout

    private val suras = listOf(
        Triple("19", "سورة مريم", "تفسير · خطة تلاوة"),
        Triple("12", "سورة يوسف", "تفسير · خطة تلاوة"),
        Triple("18", "سورة الكهف", "تفسير · خطة تلاوة"),
        Triple("55", "سورة الرحمن", "تفسير · خطة تلاوة")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "tadabbur_plans")
        val s = Q.section(c, col, "خطط التدبر", "نقل من التفسير وتقسيم محسوب", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "النص نقل من تفسير بمصدره، والتقسيم محسوب من عدد آيات السورة — مفيش وقفة مؤلَّفة.")
        suras.forEach { (key, title, sub) ->
            Q2.contentCard(c, col, title, sub, all.filter { it.key == key }, "محتاج مصدر — خطة السورة دي لسه ما وصلتش.")
        }
        B4.footer(c, col, "التفسير بمصدره · التقسيم محسوب")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "خطط التدبر", "تفسير · تقسيم تلاوة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0082
/**
 * رسالة اليوم: حديث واحد بالتاريخ، بدرجته ومصدره. مفيش سطر من غير درجة.
 * الملف: `motivation.csv` بمفتاح `day`.
 */
class QItm0082 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "motivation")
        val s = Q.section(c, col, "رسالة اليوم", "حديث بدرجته ومصدره", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "كل حديث بدرجته كما في المصدر — مفيش حديث بلا درجة.")
        Q2.contentCard(c, col, "رسائل", "حديث · درجة · مصدر", all, "محتاج مصدر — رسائل اليوم لسه ما وصلتش.")
        B4.footer(c, col, "الحديث بدرجته ومصدره")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "رسالة اليوم", "حديث بدرجته")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0515
/**
 * مقدار الصاع: تعريفه، ومذهب كل قول في `note`.
 * الملف: `sa_definition.csv` بمفتاح `sa`.
 */
class QItm0515 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "sa_definition")
        val s = Q.section(c, col, "مقدار الصاع", "التقدير والخلاف", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "التقدير والمذهب منقولان من المصدر — والخلاف مكتوب في الملاحظة.")
        Q2.contentCard(c, col, "الصاع", "التقدير · المذهب", all, "محتاج مصدر — مقدار الصاع لسه ما وصلش.")
        B4.footer(c, col, "التقدير بمصدره")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مقدار الصاع", "التقدير والخلاف")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0078
/**
 * النحو والصرف: القاعدة وشرحها. الملف `nahw.csv` بمفتاحي `nahw` · `sarf`.
 */
class QItm0078 : Fragment() {
    private lateinit var col: LinearLayout

    private val topics = listOf(
        Triple("nahw", "النحو", "القاعدة وشرحها"),
        Triple("sarf", "الصرف", "القاعدة وشرحها")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "nahw")
        val s = Q.section(c, col, "النحو والصرف", "قواعد بمصادرها", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "القاعدة والشرح منقولان من المتون بمصادرها.")
        topics.forEach { (key, title, sub) ->
            Q2.contentCard(c, col, title, sub, all.filter { it.key == key }, "محتاج مصدر — قواعد الباب ده لسه ما وصلتش.")
        }
        B4.footer(c, col, "الأبواب ثابتة · القواعد بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "النحو والصرف", "نحو · صرف")
        col = c0; reload(); return sv
    }
}
