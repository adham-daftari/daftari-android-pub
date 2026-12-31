package com.daftari.app.library

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.quran.QuranDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.daftari.app.data.Prefs
import com.daftari.app.data.AdminStore
import com.daftari.app.quran.TajweedStore
import com.daftari.app.ui.design.OrnamentView

/** عنصر عرض في قوائم المكتبة */
/** نص رفّ الحديث: من عند المساعد، وليس اختيارًا من المستخدم (بند ٣٨١). */
const val SHELF_HADITH_NOTE = "رفّ الحديث الموسّع: مدخل لكتب الحديث الموجودة في التطبيق، من الصحيحين إلى السنن والموطأ. الترتيب محرَّر من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. البخاري ومسلم بلا درجات في المصدر، وباقي الكتب فيها الصحيح والضعيف كما في المصدر، فلا تحتجّ بحديث قبل النظر في درجته."

/** بند ٣٨١ — كتب الرجال: مفيش مصدر مرخّص في التطبيق، فالمادة متسجّلة كناقصة صراحة. */
const val SHELF_RIJAL_MISSING = "كتب الرجال (تراجم الرواة وأحوالهم): لم تُضف بعد، وتحتاج إلى مرجع. لا يوجد في التطبيق مصدر مرخّص لها، ولا نكتبها من عندنا."

/** نص الرفّ: من عند المساعد، وليس اختيارًا من المستخدم (بند ٣٨٠). */
const val SHELF_USUL_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا."

/** سقف نتائج البحث — رقم واحد للحديث والأدب، والرسالة بتقرا منه. */
private const val SEARCH_CAP = 40

const val SHELF_USUL_NOTE = "رفّ الأصول والمنهج: ترتيب مقترح لقراءة الكتب الموجودة في التطبيق على ثلاث مراحل. الترتيب محرَّر من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. ابدأ بالمتون القصيرة. كل الكتب من ويكي مصدر العربية (CC BY-SA 4.0 للنقل الرقمي)، وكل كتاب يُفتح بمصدره ورخصته."


/** بند ٣٨٢: رفّ التفسير الموسّع — نصوص من المساعد فقط، ولا تفسير مكتوب من عندنا. */
const val SHELF_TAFSIR_NOTE = "رفّ التفسير الموسّع: مدخل لتفسير القرآن الكريم المتاح في التطبيق. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. نصوص التفاسير كما في مصادرها المذكورة تحت كل واحد، ولم نغيّر فيها شيئًا، ولم نكتب تفسيرًا من عندنا."

const val SHELF_TAFSIR_READ_HINT = "طريقة القراءة المقترحة من فريق دفتري: اختر السورة، ثم اقرأ الآية ومعها تفسيرها. التفسير الميسر مختصر لكل آية، وتفسير ابن كثير أوسع ويجمع الآيات في مقاطع. راجع طبعة محققة قبل الاستشهاد."

const val SHELF_TAFSIR_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا التفسير، ولا نكتبه من عندنا."


/** تفاصيل الرخصة في سطر واحد منفصل حتى لا يطول سطر المصدر تحت اسم كل تفسير. */
const val SHELF_TAFSIR_LICENCES = "التفسير الميسر: «التفسير الميسر» لمجمع الملك فهد لطباعة المصحف الشريف من بيانات QUL عبر مستودع spa5k/tafsir_api (MIT)، ورخصة النص موسومة Unlicense في QUL ولم يؤكد QUL سلسلة الحقوق (وسم فقط). تفسير ابن كثير: نقل ويكي مصدر العربية، رخصة CC BY-SA 4.0 للنقل الرقمي. التفاصيل الكاملة في شاشة التراخيص داخل التطبيق."

/** بند ٣٨٣: رفّ العقيدة والسنة — الكتب الموجودة فقط، وما ليس موجودًا مسجَّل كناقص. */
const val SHELF_AQIDA_NOTE = "رفّ العقيدة والسنة: ترتيب مقترح لقراءة كتب العقيدة وأصول السنة الموجودة في التطبيق، من المتون المختصرة إلى الشروح والمطولات. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. نصوص الكتب كما في مصادرها، وكل كتاب يُفتح بمصدره ورخصته."

const val SHELF_AQIDA_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا."


/** بند ٣٨٤: رفّ الفقه المقارن والخلاف — لا مقارنة ولا ترجيح ولا فتوى، ترتيب كتب موجودة فقط. */
const val SHELF_FIQH_NOTE = "رفّ الفقه المقارن والخلاف: ترتيب مقترح لما في التطبيق من كتب فيها أبواب الأحكام والهدي النبوي والأدب. الترتيب والوصف محرَّران من فريق دفتري. هذا الرفّ لا يقارن بين المذاهب ولا يرجّح قولًا ولا يفتي في مسألة، ولا يتضمن حكمًا على أحد؛ غايته ترتيب كتب موجودة أصلًا في التطبيق، والمسائل العملية تُرجع إلى أهل العلم."

const val SHELF_FIQH_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا، ولا نعرض خلافًا فقهيًا من عندنا."

const val SHELF_FIQH_CAUTION = "تنبيه من فريق دفتري: التطبيق لا يعرض مقارنة بين المذاهب ولا يرجّح بين الأقوال ولا يجيب عن مسألة عملية. ما هنا ترتيب كتب موجودة، وقراءة كتاب لا تُغني عن سؤال أهل العلم في النازلة."


/** بند ٣٨٥: رفّ التزكية والأخلاق — كتب موجودة فقط، بلا تزكية نفس ولا حكم على أحد. */
const val SHELF_TAZKIYA_NOTE = "رفّ التزكية والأخلاق: ترتيب مقترح لما في التطبيق من كتب في تزكية النفس والأخلاق والسلوك، من المختصر إلى الأطول. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا تزكية نفس ولا حكمًا على أحد ولا فتوى. نصوص الكتب كما في مصادرها، وكل كتاب يُفتح بمصدره ورخصته."

const val SHELF_TAZKIYA_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا."


const val SHELF_TAZKIYA_CAUTION = "تنبيه من فريق دفتري: قراءة كتاب في الرقائق لا تُغني عن العلم ولا عن سؤال أهل العلم، والتطبيق لا يزكّي نفسًا ولا يقيس إيمانًا ولا يرتّب أورادًا بأجر مخصوص."


/** بند ٣٨٦: رفّ السير والتراجم والتاريخ — كتب موجودة فقط، وما فيه ضعيف أو إسرائيليات يُنسب لمصدره. */
const val SHELF_SIYAR_NOTE = "رفّ السير والتراجم والتاريخ: ترتيب مقترح لما في التطبيق من كتب فيها السيرة والتاريخ وأخبار الأمم. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. نصوص الكتب كما في مصادرها، وكل كتاب يُفتح بمصدره ورخصته."

const val SHELF_SIYAR_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا."

const val SHELF_SIYAR_CAUTION = "تنبيه من فريق دفتري: كتب السير والتاريخ تنقل أخبارًا فيها الصحيح والضعيف، ومنها ما جاء عن أهل الكتاب. التطبيق ينقلها كما في مصدرها المذكور تحته ولا يصحّحها ولا يرجّحها من عنده، ويُرجع في التحقيق إلى أهل العلم بالحديث والتاريخ."

/** بند ٣٨٧: رفّ نساء العلم — مدخل لما في التطبيق، والباقي مسجّل ناقص، بلا ترجمة ولا ترتيب بفضل من عندنا. */
const val SHELF_NISA_NOTE = "رفّ نساء العلم: ترتيب مقترح للقراءة في أخبار النساء العالمات وتراجمهن. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا تزكية امرأة ولا حكمًا على أحد ولا فتوى. ولا نكتب ترجمة ولا اسمًا من عندنا: كل ترجمة تُنقل من مصدرها المذكور، وما لا يوجد له نص مرخّص متحقّق في التطبيق يُسجَّل «لم يُضف بعد»."

const val SHELF_NISA_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا، ولا نكتب ترجمة من عندنا."

const val SHELF_NISA_CAUTION = "تنبيه من فريق دفتري: تراجم النساء العالمات مفرّقة في كتب التراجم العامة، ومنها ما لا يوجد له في التطبيق نص مرخّص متحقّق. التطبيق لا يقدّم ترجمة من عنده، ولا يفضّل امرأة على أخرى، ولا يرتّب النساء بفضل ولا بدرجة، ويُرجع في التراجم إلى الكتب المحققة وأهل العلم."

/** بند ٣٨٨: رفّ اللغة والأدب — لا قواعد ولا أحكام لغوية من عندنا، والباقي مسجّل ناقص. */
const val SHELF_LUGHA_NOTE = "رفّ اللغة والأدب: ترتيب مقترح للقراءة في اللغة العربية والأدب. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. ولا نكتب قاعدة لغوية ولا حكمًا على كلام من عندنا: كل نص يُنقل من مصدره المذكور، وما لا يوجد له نص مرخّص متحقّق في التطبيق يُسجَّل «لم يُضف بعد»."

const val SHELF_LUGHA_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا، ولا نكتب قاعدة لغوية من عندنا."

const val SHELF_LUGHA_CAUTION = "تنبيه من فريق دفتري: التطبيق لا يقدّم قواعد ولا أحكامًا لغوية من عنده، ولا يصحّح لغة المستخدم ولا يحكم على كلامه، ولا يضيف نصًّا أدبيًّا بلا مصدر مرخّص متحقّق. والمرجع في اللغة كتبها المحققة وأهلها."

/** بند ٣٨٩: رفّ العلوم والحضارة والرحلات — لا خبر ولا رقم من عندنا، والباقي مسجّل ناقص. */
const val SHELF_ULUM_NOTE = "رفّ العلوم والحضارة والرحلات: ترتيب مقترح للقراءة في أخبار العلوم والحضارة والرحلات. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. ولا نكتب خبرًا ولا وصفًا ولا رقمًا من عندنا: كل نص يُنقل من مصدره المذكور، وما لا يوجد له نص مرخّص متحقّق في التطبيق يُسجَّل «لم يُضف بعد»."

const val SHELF_ULUM_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الكتاب، ولا نكتبه من عندنا، ولا نكتب خبرًا من عندنا."

const val SHELF_ULUM_CAUTION = "تنبيه من فريق دفتري: التطبيق لا يقدّم خبرًا ولا رقمًا علميًا من عنده، ولا يحكم على أمة ولا على شخص، ولا يرجّح بين الأخبار. وما يُنقل يُنقل بمصدره المذكور تحته، ويُرجع في التحقيق إلى الكتب المحققة وأهلها."

/** بند ٣٩٠: أدلّة القراءة الموصى بها — بطاقات تفتح رفوفًا موجودة أو روابط متحقّقة، بلا نص جديد. */
const val SHELF_DALIL_NOTE = "أدلّة القراءة الموصى بها: بطاقات تفتح رفوفًا موجودة في التطبيق أو صفحات كتب على ويكي مصدر. الترتيب والوصف محرَّران من فريق دفتري، ولا يتضمن تزكية كتاب ولا حكمًا على أحد ولا فتوى. والدليل لا يغني عن سؤال أهل العلم."

const val SHELF_DALIL_MISSING = "لم يُضف بعد — يحتاج مراجع: لا يوجد في التطبيق نص مرخّص متحقّق لهذا الدليل، ولا نكتبه من عندنا."

const val SHELF_DALIL_CAUTION = "تنبيه من فريق دفتري: الروابط الخارجية تُفتح في متصفح جهازك، ومحتواها عند أصحابها وليس عندنا، ولا نضمن بقاءها ولا سلامة نسختها. وراجع الكتاب بمصدره ورخصته، والمسائل العملية تُرجع إلى أهل العلم."

/** روابط ويكي مصدر التي تحقّقنا منها بأنفسنا (فُتحت الصفحة المطلوبة). لا يُضاف رابط لم يُفتح. */
const val DALIL_URL_ZAD = "https://ar.wikisource.org/wiki/زاد_المعاد_في_هدي_خير_العباد"
const val DALIL_URL_QISAS = "https://ar.wikisource.org/wiki/قصص_الأنبياء_لابن_كثير"
const val DALIL_URL_ADAB = "https://ar.wikisource.org/wiki/الأدب_المفرد"

/** نص شاشة التراجم: من عند المساعد، وليس اختيارًا من المستخدم. */
const val PEOPLE_NOTE = "التراجم هنا منقولة حرفيًا من كتب التراجم المضمّنة في التطبيق، وتحت كل ترجمة اسم الكتاب ومؤلفه ورقم الترجمة في النسخة المضمّنة ورخصتها. اختيار الأسماء وترتيب الأقسام محرَّر من فريق دفتري. ما لا يوجد له نص في مصدر مضمّن لا يُعرض، ولا نكتب ترجمة ولا حكمًا على أحد من عندنا. الرموز في أول بعض التراجم (مثل «ب د ع») هي رموز المصنّف في المصدر ونقلناها كما هي بلا تفسير من عندنا."

const val PEOPLE_LICENCE = "رخصة النصوص: نقل OpenITI (مستودع OpenITI/RELEASE على GitHub، ونسخة Zenodo برقم 17767721) بترخيص CC BY-NC-SA 4.0 للنقل الرقمي. النصوص تراثية، والنقل الرقمي قد يحوي أخطاء طباعية، فراجع طبعة محققة قبل النقل أو الاستشهاد. التطبيق مجاني وغير تجاري ولا يبيع شيئًا."

data class LibRow(val kind: Int, val text: String, var sub: String = "", val color: Int? = null, val onClick: (() -> Unit)? = null)

object LibNote {
    const val TAFSIR = "النص من مجموعة House of Islam، مطابق لمصدره حرفيًا. النسخ الرقمية من تفسير ابن كثير تختلف صياغتها عن بعضها، فراجع طبعة مطبوعة عند الاستشهاد."
    const val ADAB = "المصدر: «الأدب المفرد» للإمام البخاري (ت 256هـ)، نقل ويكي مصدر العربية (ar.wikisource.org/wiki/الأدب_المفرد)، الرخصة CC BY-SA 4.0 للنقل الرقمي. 1322 حديثًا بأرقامها. النص كما في المصدر بلا تعليق ولا حكم من عندنا، وقد يحوي النقل أخطاء طباعية."
    const val USUL = "المصدر: ويكي مصدر العربية، «الأصول الثلاثة» للشيخ محمد بن عبد الوهاب (ت 1206هـ). الرخصة CC BY-SA 4.0 للنقل الرقمي. النص كما في المصدر."
    const val HADITH = "المصدر: بيانات fawazahmed0/hadith-api (github.com/fawazahmed0/hadith-api، إصدارات ara-bukhari وara-muslim وara-abudawud وara-tirmidhi وara-nasai وara-ibnmajah وara-malik)، مرخّصة بـThe Unlicense على ملفات المستودع (github.com/fawazahmed0/hadith-api/blob/main/LICENSE)، والمستودع لا يعلن مصدر البيانات الأصلي. تنبيه: الوسم من الجامع، وحقوق الطبعة العربية التي جُمعت منها لم نتحقق منها بأنفسنا. الترقيم هو ترقيم هذه البيانات وقد يختلف عن ترقيم الطبعات المطبوعة (خاصة مسلم). البخاري ومسلم بلا درجات في المصدر؛ أما السنن والموطأ ففيها درجات علماء مسمّين كما في المصدر، وأصل هذه الدرجات من أعمالهم وليس لنا فيها شيء ولم نتحقق من رخصتها بأنفسنا. لا نضيف شيئًا من عندنا. نص الآية بين {} كما في المصدر. أسماء الأبواب بالإنجليزية كما في المصدر. استبعدنا الأحاديث الفارغة أو التالفة في المصدر وأرقامها مذكورة في آخر القائمة. هذا نص حديث وليس فتوى."
    const val MIXED = "تنبيه مهم: هذا الكتاب فيه الصحيح والحسن والضعيف، فلا تحتجّ بحديث منه قبل النظر في درجته. الدرجات المعروضة تحت كل حديث هي أقوال العلماء المسمّين كما وردت في بيانات المصدر (fawazahmed0/hadith-api، نقلناها بلا تعديل وعرّبنا المصطلح فقط؛ ما لم نعرّبه تركناه بالإنجليزية)، وقد تختلف بين العلماء. ليست فتوى منا، وراجع أهل العلم. الأحاديث بلا درجة في المصدر نكتب تحتها ذلك."
    /** مصدر التفسير الميسر كما هو مسجّل في `credits.json` — مش من عندنا، ومفيش فيه أثر لمصدر قديم. */
    const val MUYASSAR = "المصدر: «التفسير الميسر» — مجمع الملك فهد لطباعة المصحف الشريف، منشور على QuranEnc.com. النص منشور بلا تعديل ولا حذف، ومطابق آية بآية للنسخة المنشورة (6236 آية). شروط النشر: نسبة الناشر والمصدر QuranEnc.com، وذكر رقم الإصدار، والتحديث لآخر إصدار. رقم الإصدار وتاريخه مش معروضين هنا لأن حزمة الملف ما فيها الحقلين؛ بيتعرضوا أول ما يتسجّلوا في الملف نفسه. هذا تفسير وليس فتوى."
    const val QISAS = "المصدر: «قصص الأنبياء» لابن كثير (ت 774هـ)، نقل ويكي مصدر العربية (ar.wikisource.org، الجزء الأول والثاني). الرخصة CC BY-SA 4.0 للنقل الرقمي. ويكي مصدر مفتوحة للتحرير فقد يحوي النقل أخطاء أو إضافات، فراجع طبعة محققة قبل الاستشهاد. النص كما في المصدر بلا تعليق منا."
    const val HEALTH = "تنبيه: كل بند مكتوب تحته «كتاب، رقم الحديث في بيانات المصدر» نصُّه منقول من كتب الحديث المشحونة مع التطبيق، والدرجة المنشورة تحته قول العالم المسمّى كما في بيانات المصدر، وما لا مصدر له مكتوب تحته «كتابة التطبيق (عامة)» وهو كلامنا العام وليس نصًا شرعيًا. وفي القسم كله لا فتوى ولا نصيحة طبية ولا بديل عن الطبيب: راجع طبيبك قبل أي تغيير في الغذاء أو الرياضة، خاصة مع الأمراض المزمنة أو الحمل أو الإصابات. وما تضيفه أنت من لوحة الإدارة من مسؤوليتك ومصدرك."
    const val RUQYA = "الرقية الشرعية: نصوصها من القرآن (نص Tanzil، CC BY 3.0) ومن الأحاديث المنقولة بنصها من بيانات صحيح البخاري ومسلم (fawazahmed0/hadith-api) مع رقمها في تلك البيانات. لا توجد درجات في المصدر؛ الكتابان موضوعان لجمع الصحيح. هذا جمع لنصوص واردة وليس فتوى ولا بديلًا عن العلاج الطبي. لا ندّعي نتيجة محددة لأي نص."
    const val QAWAID = "المصدر: ويكي مصدر العربية، «القواعد الأربع» للشيخ محمد بن عبد الوهاب (ت 1206هـ). الرخصة CC BY-SA 4.0 للنقل الرقمي. النص كما في المصدر."
}

class LibScreenFragment : Fragment() {
    companion object {
        fun make(mode: String, a: Int = 0, q: String = ""): LibScreenFragment = LibScreenFragment().apply {
            arguments = Bundle().apply { putString("mode", mode); putInt("a", a); putString("q", q) }
        }
    }
    private var rv: RecyclerView? = null
    private var msg: TextView? = null
    private var search: EditText? = null
    private var adab: List<Pair<String, List<Pair<Int, String>>>>? = null
    private var scopedHub = false
    /** آخر صفوف اتحطّت في القائمة — عشان عناصر الواجهة (زرار الحجم/المفتاح) تتحط بشرط. */
    private var lastRows: List<LibRow> = emptyList()

    /** بعد ما نتيجة البحث تترسم، الكيبورد لازم ينزل — وإلا بيغطي النص اللي المستخدم
     *  بحث عنه. بيتنادى بعد الرسم مش بعد الضغط، لأن الضغط نفسه مش بيغيّر الشاشة. */
    private fun hideKb() {
        try {
            val c = context ?: return
            val imm = c.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            val v = search ?: return
            imm?.hideSoftInputFromWindow(v.windowToken, 0)
            v.clearFocus()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun open(f: Fragment) {
        try { parentFragmentManager.beginTransaction().replace(R.id.container, f).addToBackStack(null).commit() }
        catch (e: Throwable) { CrashGuard.log(e) }
    }
    private fun txt(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null)); setLineSpacing(0f, 1.3f)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private val prefs by lazy { Prefs(requireContext()) }
    private var mp: android.media.MediaPlayer? = null
    private var bodySize = 18f
    /** شريط العنوان وجذر الشاشة — عناصر القراءة (زرار الحجم/مفتاح الألوان) بتتضاف عليهم بعد التحميل. */
    private var barRef: LinearLayout? = null
    private var colRef: LinearLayout? = null
    private var sizeBtnsAdded = false
    private var legendAdded = false

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        // «العادات» كانت بتفتح شاشة بيضا بعنوان «المكتبة الإسلامية»: `make("habits")` مالوش فرع
        // في `when` (لا العنوان ولا الجسم)، فالعنوان بيقع على الافتراضي والجسم بيفضل فاضي.
        // الشاشة الحقيقية `health_cat` بفلتر `habits` — فبنحوّل الطلب قبل أي قراءة.
        arguments?.let { b -> if (b.getString("mode") == "habits") { b.putString("mode", "health_cat"); b.putString("q", "habits") } }
        val mode = arguments?.getString("mode") ?: "hub"
        scopedHub = mode == "hub"
        bodySize = prefs.readerSize
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding((18*resources.displayMetrics.density).toInt(), (14*resources.displayMetrics.density).toInt(), (18*resources.displayMetrics.density).toInt(), (8*resources.displayMetrics.density).toInt()); setBackgroundColor(resources.getColor(if (scopedHub) R.color.scoped_cream else R.color.cream, null)) }
        colRef = col; barRef = null; sizeBtnsAdded = false; legendAdded = false; lastRows = emptyList()
        val title = when (mode) {
            "tafsir_list" -> "تفسير ابن كثير"
            "tafsir_sura" -> "تفسير سورة " + QuranDb.SURA_NAMES.getOrElse((arguments?.getInt("a") ?: 1) - 1) { "" }
            "adab", "adab_ch" -> "الأدب المفرد"
            "usul" -> "الأصول الثلاثة"
            "qawaid" -> "القواعد الأربع"
            // **بلا `q` العنوان بيطلع فاضي.** `HadithStore.label("")` بترجّع `""`، فـ`hd_secs`
            // لو اتفتح من غير كتاب (زي ما بيحصل من الباب) بيعرض عنوان فاضي فوق «تعذّر تحميل الكتاب».
            "hd_secs", "hd_sec", "hd_one" -> (arguments?.getString("q") ?: "").substringBefore("#")
                .let { if (it.isBlank()) "أقسام الحديث" else HadithStore.label(it) }
            "mu_list" -> "التفسير الميسر"
            // ١٥ ديسمبر ٢٠٢٦: قارئ السورة كان بيوري «التفسير الميسر» بس، من غير اسم السورة،
            // في قارئ فيه ١١٤ سورة. الاسم موجود أصلًا في `setLast` (:404) — هنا بس ما كانش بيتعرض.
            "mu_sura" -> "التفسير الميسر: سورة " + QuranDb.SURA_NAMES.getOrElse((arguments?.getInt("a") ?: 1) - 1) { "" }
            "qisas_list", "qisas_sec" -> "قصص الأنبياء"
            "people_hub", "people_sec" -> "التراجم"
            "people_one" -> run { try { peopleJson().getJSONArray("sections").getJSONObject(arguments?.getInt("a") ?: 0).getJSONArray("items").getJSONObject((arguments?.getString("q") ?: "0").toIntOrNull() ?: 0).getString("n") } catch (e: Throwable) { "التراجم" } }
            "health_hub", "health_cat" -> "الصحة والعادات"
            "ruqya" -> "الرقية الشرعية"
            "routine" -> "الروتين الثابت"
            "bookmarks" -> "علاماتي المرجعية"
            "taj_legend" -> "دليل ألوان التجويد"
            "wb_list", "wb_book", "wb_sec" -> "كتب أخرى"
            "shelf_usul" -> "رفّ الأصول والمنهج"
            "shelf_hadith" -> "رفّ الحديث وكتب الرجال"
            "shelf_tafsir" -> "رفّ التفسير الموسّع"
            "shelf_aqida" -> "رفّ العقيدة والسنة"
            "shelf_fiqh" -> "رفّ الفقه المقارن والخلاف"
            "shelf_tazkiya" -> "رفّ التزكية والأخلاق"
            "shelf_siyar" -> "رفّ السير والتراجم والتاريخ"
            "shelf_nisa" -> "رفّ نساء العلم"
            "shelf_lugha" -> "رفّ اللغة والأدب"
            "shelf_ulum" -> "رفّ العلوم والحضارة والرحلات"
            "shelf_dalil" -> "أدلّة القراءة الموصى بها"
            "user_entry" -> "من إضافتي"
            else -> "المكتبة الإسلامية"
        }
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        barRef = bar
        val tt = txt(title, 22f, if (scopedHub) R.color.scoped_navy else R.color.accent_text, true); try { tt.typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
        bar.addView(tt, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(bar)
        // ٢٧ ديسمبر ٢٠٢٦ — **الفاصل الزخرفي بيتشال من المكتبة.** `OrnamentView` بيرسم
        // خطين ذهبيين تحت العنوان (C9A227) على أي خلفية، وأصل ٣٦ مفيهوش سطر تحت
        // العنوان خالص — والقياس على أصل ٣٦: ٢٢٧ بكسل ذهبي عندنا، صفر عنده.
        // الأصل هو الحكم، والسطر الزيادة بيتشال بدل ما يتلوّن.
        val orn = OrnamentView(ctx)
        val m = txt("", 13f, R.color.muted); msg = m; col.addView(m)
        val searchModes = setOf("adab", "tafsir_list", "mu_list", "hd_secs")
        if (mode in searchModes) {
            val et = EditText(ctx).apply {
                hint = when (mode) { "adab" -> "ابحث في الأحاديث والأبواب"; "hd_secs" -> "رقم حديث أو كلمة ثم اضغط بحث"; else -> "ابحث عن سورة" }
                setSingleLine(); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                val d = resources.displayMetrics.density.toInt()
                setBackgroundResource(R.drawable.bg_field); setPadding(14 * d, 10 * d, 14 * d, 10 * d); minHeight = 52 * d
                setTextColor(resources.getColor(R.color.ink, null)); setHintTextColor(resources.getColor(R.color.muted, null)); textSize = 14f
            }
            search = et; col.addView(et)
        }
        val list = RecyclerView(ctx).apply { layoutManager = LinearLayoutManager(ctx); setHasFixedSize(false); clipToPadding = false }
        rv = list
        val frame = android.widget.FrameLayout(ctx).apply { setBackgroundColor(resources.getColor(R.color.cream, null)) }
        frame.addView(list, android.widget.FrameLayout.LayoutParams(-1, -1))
        col.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 8; bottomMargin = 8 })
        try { if (!loadMore(mode)) load(mode) } catch (e: Throwable) { CrashGuard.log(e); m.text = "تعذّر فتح هذا القسم." }
        // ٢٧ ديسمبر ٢٠٢٦ — **المكتبة بقت بتترسم بشكل أصل ٣٦** بدل القائمة الكريمية.
        // قياس fitcheck قبل التغيير على `Lib:hub` مقابل أصل ٣٦: كريمي ٧٧٫١٩٪ مقابل ٤٢٫٢٥٪،
        // كحلي ١٧٫٣١٪ مقابل ٥١٫٩٣٪، وذهبي في الجسم ١٠٤٨٧ بكسل مقابل ١٤٥٥. الشاشة كانت
        // قائمة صفوف على كريمي، والأصل صفحة كحلية بإطار ذهبي وعنوان في النص وشيبس وبحث.
        if (scopedHub) return hubV5(ctx)
        // قاعدة المالك (١٨ ديسمبر ٢٠٢٦): أي عنصر واجهة بلا وظيفة في الوضع الحالي = بيتشال أو بيتشرط.
        // القرار بيتاخد في `applyReadingChrome` بعد ما الصفوف توصل — مش هنا: بعض الأوضاع
        // (زي فتح كتاب) بتحمّل الصفوف بشكل غير متزامن، فالسطر هنا كان بيشوف `lastRows` فاضية
        // ويخفي الزرار في شاشة فيها نص فعلًا.
        // وضع التركيز (ضياء، البند ٩) على شاشات القراءة دي: تلاوة/تفسير/أدب/كتب.
        // ضغطة تُخفي الشريط والزخرفة والرسالة والبحث، والقرص يغيّر حجم النص.
        val chromeViews = mutableListOf<View>(bar, m)
        search?.let { chromeViews.add(it) }
        // الإيماءات بتتثبّت على جذر الشاشة مش على القائمة: القائمة بتتبدّل مع تحميل القسم،
        // وأول ضغطة كانت بتضيع لما تتوجّه للنسخة القديمة.
        com.daftari.app.ui.design.FocusTouch.attach(
            col, com.daftari.app.ui.design.FocusTouch.Chrome(chromeViews),
            onPinch = { scale ->
                bodySize = com.daftari.app.quran.FocusMode.sizeAfterPinch(bodySize, scale)
                prefs.readerSize = bodySize
                rv?.adapter?.notifyDataSetChanged()
            }
        )
        return col
    }


    // ───────── أقسام 3.0 ─────────
    private fun assetJson(path: String) = JSONObject(requireContext().assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() })
    private var peopleCache: JSONObject? = null
    private fun peopleJson(): JSONObject = peopleCache ?: assetJson("people.json").also { peopleCache = it }
    private fun paras(t: String, out: MutableList<LibRow>) { t.split("\n").filter { it.isNotBlank() }.forEach { out.add(LibRow(4, it.trim())) } }
    private fun setLast(mode: String, a: Int, q: String, title: String) { prefs.libLast = "$mode|$a|$q|$title" }
    private fun fastNorm(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            val c = ch.code
            if ((c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 || c == 0x0640) continue
            sb.append(when (ch) { 'أ', 'إ', 'آ', 'ٱ' -> 'ا'; 'ى' -> 'ي'; 'ة' -> 'ه'; else -> ch })
        }
        return sb.toString()
    }
    private fun userRows(cat: String): List<LibRow> {
        val out = mutableListOf<LibRow>()
        AdminStore.byCat(requireContext(), cat).forEach { e ->
            out.add(LibRow(3, e.title, "من إضافتك" + (if (e.author.isNotBlank()) " | المؤلف: " + e.author else "") + (if (e.source.isNotBlank()) " | المصدر: " + e.source else "")))
            paras(e.body, out)
            if (e.url.isNotBlank()) out.add(LibRow(2, "فتح الرابط", e.url) { openUrl(e.url) })
            out.add(LibRow(5, ""))
        }
        return out
    }
    private fun openUrl(u: String) {
        try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))) }
        catch (e: Throwable) { android.widget.Toast.makeText(requireContext(), "تعذّر فتح الرابط", android.widget.Toast.LENGTH_SHORT).show() }
    }
    private fun bmKey(book: String, n: String) = "hd|$book|$n"
    private fun bmTitle(book: String, n: String) = HadithStore.label(book) + " حديث " + n
    private fun toggleBm(book: String, n: String): Boolean {
        val set = prefs.libBookmarks().toMutableSet()
        val key = bmKey(book, n)
        val had = set.removeAll { it == key || it.startsWith("$key|") }
        if (!had) set.add(key + "|" + bmTitle(book, n))
        prefs.saveLibBookmarks(set); return !had
    }
    private fun isBm(book: String, n: String) = prefs.libBookmarks().any { it.startsWith(bmKey(book, n) + "|") }

    val TAJ_MEANING = mapOf(
        'h' to "همزة تُنطق عند الابتداء بالكلمة وتسقط عند وصلها بما قبلها.",
        's' to "حرف يُكتب ولا يُنطق عند وصل الكلام.",
        'l' to "لام «ال» تسقط في النطق وتُدغم في الحرف الشمسي بعدها.",
        'n' to "مدّ بقدر حركتين، بسببه حرف مدّ ليس بعده همز ولا سكون.",
        'p' to "مدّ يجوز فيه القصر أو التوسط أو الإطالة (2 أو 4 أو 6 حركات) بحسب الحالة والرواية.",
        'm' to "مدّ بعد حرفه سكون أصلي، يُمدّ ست حركات.",
        'q' to "نبرة في صوت الحرف الساكن عند النطق به، وحروفها (ق ط ب ج د).",
        'o' to "مدّ بعد حرفه همزة في الكلمة نفسها، يُمدّ أربع أو خمس حركات.",
        'c' to "إخفاء الميم الساكنة عند الباء مع غنة.",
        'f' to "نطق النون الساكنة أو التنوين بين الإظهار والإدغام مع غنة عند حروف الإخفاء.",
        'w' to "إدغام الميم الساكنة في ميم بعدها مع غنة.",
        'i' to "قلب النون الساكنة أو التنوين ميمًا مخفاة عند الباء مع غنة.",
        'a' to "إدغام النون الساكنة أو التنوين في (ي ن م و) مع غنة.",
        'u' to "إدغام النون الساكنة أو التنوين في (ل ر) بلا غنة.",
        'd' to "إدغام حرفين متفقين في المخرج مختلفين في الصفة.",
        'b' to "إدغام حرفين متقاربين في المخرج أو الصفة.",
        'g' to "صوت يخرج من الأنف في النون والميم المشددتين، بقدر حركتين.")

    /** يرجع true إذا عالج الوضع */
    private fun loadMore(mode: String): Boolean {
        val ctx = requireContext()
        val a = arguments?.getInt("a") ?: 0
        val q = arguments?.getString("q") ?: ""
        when (mode) {
            "hub" -> {
                // ٢٧ ديسمبر ٢٠٢٦ — الفقرة الطويلة اللي كانت في وش المكتبة اتشالت (قرار الوالد):
                // اللي بيفتح المكتبة عايز يقرا، مش يقرا سياسة التحرير قبل الكتب. سطر واحد
                // + لينك لشاشة المصادر، والتفاصيل الكاملة هناك.
                // ٣١ ديسمبر ٢٠٢٦ — **السطر اتشال بقرار الوالد** (المراجعة البصرية: مش في اللوحة).
                val rows = mutableListOf<LibRow>()
                rows.add(LibRow(2, "المصادر والتراخيص", "من أين جاء كل نص، وبرخصة إيه") { open(com.daftari.app.blk2.S55Sources()) })
                val last = prefs.libLast.split("|")
                if (last.size >= 4) rows.add(LibRow(2, "تابع القراءة", last[3]) { open(make(last[0], last[1].toIntOrNull() ?: 0, last[2])) })
                rows.add(LibRow(2, "علاماتي المرجعية", "الأحاديث التي حفظتَها") { open(make("bookmarks")) })
                rows.add(LibRow(3, "الحديث"))
                rows.add(LibRow(2, "صحيح البخاري", "حديث · البخاري · الترخيص في سجل التراخيص") { open(make("hd_secs", 0, "bukhari")) })
                rows.add(LibRow(2, "صحيح مسلم", "حديث · مسلم · الترخيص في سجل التراخيص") { open(make("hd_secs", 0, "muslim")) })
                for (k in listOf("abudawud", "tirmidhi", "nasai", "ibnmajah", "malik")) rows.add(LibRow(2, HadithStore.label(k), "حديث · بدرجات العلماء كما في المصدر · ببحث") { open(make("hd_secs", 0, k)) })
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا، ويكي مصدر") { open(make("adab")) })
                rows.add(LibRow(2, "الأربعون النووية", "42 حديثًا بتخريج المصنف") { open(LibraryFragment()) })
                rows.add(LibRow(2, "علامات الساعة الكبرى", "ستة مداخل من الصحيحين بتخريج المصنف — الأرقام من حزمة التصنيف") { open(SignsScreen()) })
                rows.add(LibRow(3, "التفسير"))
                rows.add(LibRow(2, "تفسير القرآن العظيم لابن كثير", "تفسير كامل · 114 سورة · بلا ترقيم آيات") { open(make("tafsir_list")) })
                rows.add(LibRow(2, "التفسير الميسر", "مجمع الملك فهد · QuranEnc 1٫0٫1 · 6236 آية") { open(make("mu_list")) })
                rows.add(LibRow(3, "الكتب"))
                rows.add(LibRow(2, "قصص الأنبياء لابن كثير", "ويكي مصدر، CC BY-SA 4.0") { open(make("qisas_list")) })
                rows.add(LibRow(2, "الأصول الثلاثة", "محمد بن عبد الوهاب") { open(make("usul")) })
                rows.add(LibRow(2, "القواعد الأربع", "محمد بن عبد الوهاب") { open(make("qawaid")) })
                rows.add(LibRow(2, "كتب أخرى لأئمة أهل السنة", "ابن القيم وابن تيمية وغيرهما، من ويكي مصدر") { open(make("wb_list")) })
                rows.add(LibRow(2, "رفّ الأصول والمنهج", "ترتيب قراءة على ثلاث مراحل — ترتيب محرَّر") { open(make("shelf_usul")) })
                rows.add(LibRow(2, "رفّ الحديث وكتب الرجال", "من الصحيحين إلى السنن والموطأ — ترتيب محرَّر") { open(make("shelf_hadith")) })
                rows.add(LibRow(2, "رفّ التفسير الموسّع", "التفسير الميسر وابن كثير، وما لم يُضف بعد — ترتيب محرَّر") { open(make("shelf_tafsir")) })
                rows.add(LibRow(2, "رفّ العقيدة والسنة", "من المتون إلى الشروح، وما لم يُضف بعد — ترتيب محرَّر") { open(make("shelf_aqida")) })
                rows.add(LibRow(2, "رفّ الفقه المقارن والخلاف", "كتب الأحكام والهدي النبوي في التطبيق، وما لم يُضف بعد — بلا فتوى") { open(make("shelf_fiqh")) })
                rows.add(LibRow(2, "رفّ التزكية والأخلاق", "الرقائق والسلوك في التطبيق، وما لم يُضف بعد — بلا تزكية نفس") { open(make("shelf_tazkiya")) })
                rows.add(LibRow(2, "رفّ السير والتراجم والتاريخ", "السيرة وأخبار الأمم في التطبيق، وما لم يُضف بعد — بلا تصحيح من عندنا") { open(make("shelf_siyar")) })
                rows.add(LibRow(2, "رفّ نساء العلم", "أخبار النساء العالمات وتراجمهن، وما لم يُضف بعد — بلا ترجمة من عندنا") { open(make("shelf_nisa")) })
                rows.add(LibRow(2, "رفّ اللغة والأدب", "اللغة والأدب في التطبيق، وما لم يُضف بعد — بلا قاعدة لغوية من عندنا") { open(make("shelf_lugha")) })
                rows.add(LibRow(2, "رفّ العلوم والحضارة والرحلات", "أخبار العلوم والرحلات، وما لم يُضف بعد — بلا خبر من عندنا") { open(make("shelf_ulum")) })
                rows.add(LibRow(2, "أدلّة القراءة الموصى بها", "بطاقات تفتح الرفوف وروابط كتب تحقّقنا منها — بلا نص جديد") { open(make("shelf_dalil")) })
                rows.add(LibRow(3, "الصحة والروتين"))
                rows.add(LibRow(2, "الصحة والعادات والتمارين والوصفات", "معلومات عامة كتبناها، وليست نصيحة طبية") { open(make("health_hub")) })
                rows.add(LibRow(2, "التراجم: الصحابة والصحابيات والتابعون وأوائل التابعين", "من كتب تراجم مضمّنة، كل ترجمة بمصدرها ورخصتها") { open(make("people_hub")) })
                rows.add(LibRow(2, "الرقية الشرعية", "آيات وأحاديث بمصادرها وأرقامها") { open(make("ruqya")) })
                rows.add(LibRow(2, "الروتين الثابت", "أضف عاداتك الثابتة إلى مهام اليوم") { open(make("routine")) })
                rows.add(LibRow(3, "ملفاتي"))
                rows.add(LibRow(2, "لوحة الإدارة", "أضف كتبًا وقصصًا وصوتيات وروابط ودروسًا بنفسك، مع تصدير واستيراد") { open(com.daftari.app.ui.misc.AdminFragment()) })
                set(rows)
            }
            "hd_secs" -> {
                // ٢٥ ديسمبر ٢٠٢٦ — **`Lib:hd_secs` بلا `q` كان بيقول «تعذّر تحميل الكتاب».**
                // ده مش عطل: المسار ناقصه وسيط (`q=<bookId>`، زي `Lib:hd_secs?q=bukhari`)،
                // و`HadithStore.book("")` بترجّع null. رسالة عطل على مسار ناقص الوسيط
                // بتوهم المستخدم إن الكتاب بايظ. الفرّق بين الحالتين مقصود:
                // وسيط ناقص ⇒ تعليمات · كتاب مطلوب مش موجود ⇒ عطل.
                if (q.isBlank()) {
                    android.util.Log.e("HD_SECS", "q=<blank> — مسار ناقص الوسيط، مش عطل")
                    msg?.text = "اختار كتاب الحديث من البحث."
                    set(listOf(
                        LibRow(3, "أقسام الحديث"),
                        LibRow(4, "الصفحة دي بتفتح كتاب حديث معيّن (البخاري، مسلم، السنن…). " +
                            "اكتب اسم الكتاب في خانة البحث فوق، أو افتحه من قائمة المكتبة."),
                    ))
                    return true
                }
                val b = HadithStore.book(ctx, q) ?: run {
                    android.util.Log.e("HD_SECS", "q=" + q + " — الكتاب مش في البيانات")
                    msg?.text = "تعذّر تحميل الكتاب."; return true
                }
                val rows = mutableListOf(LibRow(1, LibNote.HADITH)); if (HadithStore.mixed(q)) rows.add(LibRow(1, LibNote.MIXED))
                b.secs.forEachIndexed { i, s -> rows.add(LibRow(2, "${i + 1}. ${s.name}", com.daftari.app.ArCount.count(s.count.toLong(), "حديث واحد", "حديثان", "أحاديث", "حديثًا")) { open(make("hd_sec", i, q)) }) }
                rows.add(LibRow(1, "أرقام استبعدناها لخلوّها أو تلف نصها في المصدر (" + U.digits("${b.excluded.size}") + "): " + b.excluded.joinToString("، ")))
                set(rows)
                search?.setOnEditorActionListener { v, _, _ ->
                    val t = v.text.toString().trim()
                    if (t.isNotEmpty()) {
                        // الكيبورد ينزل بعد الرسم: البحث بالرقم بيفتح شاشة جديدة،
                        // فبنخفيه بعد ما الـtransaction تخلص بدل ما يغطي الحديث.
                        if (t.all { it.isDigit() || it == '.' }) {
                            open(make("hd_one", 0, q + "#" + t))
                            v.post { hideKb() }
                        } else hdSearch(q, t)
                    }
                    true
                }
            }
            "hd_sec" -> {
                val b = HadithStore.book(ctx, q); val sec = b?.secs?.getOrNull(a)
                if (b == null || sec == null) { msg?.text = "تعذّر فتح الباب."; return true }
                setLast(mode, a, q, b.label + ": " + sec.name)
                msg?.text = "جارٍ التحميل…"
                lifecycleScope.launch {
                    val items = withContext(Dispatchers.IO) { try { HadithStore.items(ctx, sec.file) } catch (e: Throwable) { CrashGuard.log(e); null } }
                    if (!isAdded) return@launch
                    if (items == null) { msg?.text = "تعذّر تحميل هذا الباب."; return@launch }
                    msg?.text = sec.name + " (" + items.size + ")"
                    val rows = ArrayList<LibRow>(items.size * 3 + 2)
                    rows.add(LibRow(1, "الترقيم كما في بيانات المصدر. اضغط على رقم الحديث لحفظه في علاماتي."))
                    for ((n, t) in items) rows.add(hadithHead(q, n)).also { rows.add(LibRow(4, t)); gradeRow(sec.file, n)?.let { rows.add(it) }; rows.add(LibRow(5, "")) }
                    rows.add(LibRow(1, "المصدر: fawazahmed0/hadith-api (ترخيص المستودع Unlicense). لا درجات في المصدر."))
                    set(rows)
                }
            }
            "hd_one" -> {
                val parts = q.split("#"); val book = parts[0]; val n = parts.getOrElse(1) { "" }
                val r = HadithStore.find(ctx, book, n)
                if (r == null) { set(listOf(LibRow(1, "لا يوجد حديث بهذا الرقم في هذه البيانات (قد يكون من المستبعد لخلوّه أو تلفه)."), LibRow(1, LibNote.HADITH))); return true }
                set(listOf(hadithHead(book, n), LibRow(1, r.first.name), LibRow(4, r.second)) + listOfNotNull(gradeRow(r.first.file, n)) + listOf(LibRow(5, ""), LibRow(1, LibNote.HADITH)))
            }
            // ٢٤ ديسمبر ٢٠٢٦ — **«تمارين» و«العادات» كانوا مسجّلين في `Routes.labels`
            // ومفيش فرع ليهم في `when (mode)`، فالمسار بيفتح عنوان وفراغ.** المسار اللي
            // المستخدم بيشوفه لازم يوصّل لمحتواه، أو يقول له ليه مفيش محتوى.
            // ٢٤ ديسمبر ٢٠٢٦ — «العادات» مش هنا: `onCreate` بيحوّلها لـ`health_cat` مع
            // `q=habits` قبل ما `mode` تتقرا، ففرع ليها هنا كان بيبقى كود ميت.
            "exercises" -> {
                val cat = "exercise"
                val rows = mutableListOf<LibRow>()
                rows.addAll(userRows(cat))
                if (rows.isEmpty()) {
                    rows.add(LibRow(1, "لسه مفيش تمارين أضفتها. التمارين اللي بتكتبها بنفسك بتظهر هنا."))
                }
                set(rows)
            }
            "bookmarks" -> {
                val rows = mutableListOf<LibRow>()
                prefs.libBookmarks().sorted().forEach { k ->
                    val p = k.split("|"); if (p.size >= 4 && p[0] == "hd") rows.add(LibRow(2, p[3], "اضغط للفتح") { open(make("hd_one", 0, p[1] + "#" + p[2])) })
                }
                if (rows.isEmpty()) rows.add(LibRow(1, "لا علامات بعد. افتح باب حديث واضغط على رقم الحديث لحفظه."))
                set(rows)
            }
            "mu_list" -> {
                msg?.text = "التفسير الميسر لكل آيات القرآن. اضغط على السورة."
                val all = (1..114).map { n -> n to QuranDb.SURA_NAMES[n - 1] }
                fun show(t: String) {
                    val nq = LibraryLogic.norm(t); val rows = mutableListOf(LibRow(1, LibNote.MUYASSAR))
                    all.filter { nq.isBlank() || SearchText.matches(it.second, t) }.forEach { (n, name) ->
                        rows.add(LibRow(2, "$n. سورة $name", com.daftari.app.ArCount.count(QuranDb.SURA_AYAH_COUNTS[n - 1].toLong(), "آية واحدة", "آيتان", "آيات", "آية")) { open(make("mu_sura", n)) })
                    }
                    set(rows)
                }
                show(""); watch { show(it) }
            }
            "mu_sura" -> {
                setLast(mode, a, q, "التفسير الميسر: سورة " + QuranDb.SURA_NAMES.getOrElse(a - 1) { "" })
                msg?.text = "جارٍ التحميل…"
                lifecycleScope.launch {
                    val rows = withContext(Dispatchers.IO) {
                        try {
                            val quran = QuranDb.ayahs(ctx, a).toMap()
                            val out = ArrayList<LibRow>(); out.add(LibRow(1, LibNote.MUYASSAR))
                            val last = QuranDb.SURA_AYAH_COUNTS.getOrElse(a - 1) { 0 }
                            // 2026-12-13: من `tafsir3/muyassar.json` (نسخة QuranEnc المتحقَّقة) بدل `mu/` اللي خرجت من الحزمة.
                            for (n in 1..last) {
                                val e = Tafsir3.entry(ctx, "muyassar", a, n) ?: continue
                                if (e.ayahStart != n) continue // مقطع مجمَّع: اتعرض عند أول آية فيه
                                val end = if (e.ayahEnd in n..last) e.ayahEnd else n
                                val verse = (n..end).joinToString(" ") { k -> (quran[k] ?: "") + " ﴿" + U.ayahNum(k) + "﴾" }   // رقم الآية عربي-هندي (قرار ٦:٤٧م)
                                out.add(LibRow(3, verse))
                                if (e.isMissing) out.add(LibRow(1, Tafsir3.missingLabel(ctx, "muyassar")))
                                else paras(e.paragraphs.joinToString("\n\n"), out)
                                out.add(LibRow(5, ""))
                            }
                            out
                        } catch (e: Throwable) { CrashGuard.log(e); null }
                    }
                    if (!isAdded) return@launch
                    if (rows == null) msg?.text = "تعذّر تحميل هذه السورة." else { msg?.text = ""; set(rows) }
                }
            }
            "qisas_list" -> {
                val js = assetJson("books/qisas.json"); val s = js.getJSONArray("sections")
                val rows = mutableListOf(LibRow(1, "المؤلف: ابن كثير. " + LibNote.QISAS))
                for (k in 0 until s.length()) { val o = s.getJSONObject(k)
                    rows.add(LibRow(2, o.getString("h"), "الجزء " + o.optInt("part")) { open(make("qisas_sec", k)) }) }
                set(rows)
            }
            "qisas_sec" -> {
                val o = assetJson("books/qisas.json").getJSONArray("sections").getJSONObject(a)
                setLast(mode, a, q, "قصص الأنبياء: " + o.getString("h"))
                val rows = mutableListOf(LibRow(3, o.getString("h"))); paras(o.getString("b"), rows)
                rows.add(LibRow(5, "")); rows.add(LibRow(1, "المؤلف: ابن كثير. " + LibNote.QISAS)); set(rows)
            }
            "people_hub" -> {
                val js = peopleJson(); val secs = js.getJSONArray("sections")
                val rows = mutableListOf<LibRow>(LibRow(1, PEOPLE_NOTE))
                for (k in 0 until secs.length()) {
                    val s = secs.getJSONObject(k)
                    val n = s.getJSONArray("items").length()
                    rows.add(LibRow(2, s.getString("title"), U.digits("$n") + " ترجمة، كل واحدة بكتابها ورقمها") { open(make("people_sec", k)) })
                }
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, PEOPLE_LICENCE))
                set(rows)
            }
            "people_sec" -> {
                val js = peopleJson()
                val secs = js.getJSONArray("sections")
                val s = secs.getJSONObject(a.coerceIn(0, secs.length() - 1))
                setLast(mode, a, q, s.getString("title"))
                val items = s.getJSONArray("items")
                val rows = mutableListOf<LibRow>(LibRow(1, PEOPLE_NOTE))
                for (k in 0 until items.length()) {
                    val it = items.getJSONObject(k)
                    val bk = js.getJSONObject("sources").getJSONObject(it.getString("b"))
                    val numTxt = if (it.optInt("num") > 0) "، الترجمة رقم " + U.digits(it.getInt("num").toString()) else "، بلا ترقيم في النسخة المضمّنة"
                    rows.add(LibRow(2, it.getString("n"), "«" + bk.getString("title") + "» لـ" + bk.getString("author") + numTxt) { open(make("people_one", a, k.toString())) })
                }
                rows.add(LibRow(5, "")); rows.add(LibRow(1, PEOPLE_LICENCE))
                set(rows)
            }
            "people_one" -> {
                val js = peopleJson()
                val secs = js.getJSONArray("sections")
                val s = secs.getJSONObject(a.coerceIn(0, secs.length() - 1))
                val items = s.getJSONArray("items")
                val idx = (q.toIntOrNull() ?: 0).coerceIn(0, items.length() - 1)
                val it = items.getJSONObject(idx)
                setLast(mode, a, q, it.getString("n"))
                val src = js.getJSONObject("sources").getJSONObject(it.getString("b"))
                val rows = mutableListOf<LibRow>(LibRow(3, it.getString("n")))
                val ps = it.optJSONArray("paras")
                if (ps == null || ps.length() == 0) rows.add(LibRow(4, "لم يُضف بعد — يحتاج مراجع"))
                else for (j in 0 until ps.length()) rows.add(LibRow(4, ps.getString(j)))
                rows.add(LibRow(5, ""))
                val numTxt = if (it.optInt("num") > 0) "، الترجمة رقم " + U.digits(it.getInt("num").toString()) + " في هذه النسخة" else "، بلا ترقيم في هذه النسخة"
                rows.add(LibRow(1, "المصدر: «" + src.getString("title") + "» لـ" + src.getString("author") + "، " + src.getString("edition") + numTxt + ". الرخصة: " + src.getString("licence") + ". النص منقول كما هو بلا تعديل من عندنا."))
                rows.add(LibRow(2, "فتح صفحة المصدر", src.getString("uri")) { openUrl(src.getString("uri")) })
                set(rows)
            }
            "health_hub" -> {
                val rows = mutableListOf(LibRow(1, LibNote.HEALTH))
                val cats = try { assetJson("health.json").optJSONArray("cats") } catch (e: Throwable) { null }
                if (cats == null || cats.length() == 0) {
                    rows.add(LibRow(4, "الملف مش موجود"))
                } else {
                    for (i in 0 until cats.length()) {
                        val c = cats.getJSONObject(i)
                        val n = c.getJSONArray("items").length()
                        rows.add(LibRow(2, c.getString("t"), U.digits("$n") + " بند") { open(make("health_cat", 0, c.getString("k"))) })
                    }
                }
                set(rows)
            }
            "health_cat" -> {
                val rows = mutableListOf(LibRow(1, LibNote.HEALTH))
                val cats = try { assetJson("health.json").optJSONArray("cats") } catch (e: Throwable) { null }
                var found = false
                if (cats != null) for (k in 0 until cats.length()) {
                    val c = cats.getJSONObject(k); if (c.getString("k") != q) continue
                    found = true
                    msg?.text = c.getString("t")
                    val it = c.getJSONArray("items")
                    for (j in 0 until it.length()) {
                        val e = it.getJSONObject(j)
                        val src = e.optJSONObject("src")
                        if (src != null) {
                            val book = src.optString("book"); val num = src.optInt("n")
                            val r = if (book.isNotBlank() && num > 0) HadithStore.find(ctx, book, num.toString()) else null
                            if (r == null) {
                                rows.add(LibRow(3, e.optString("h"), "الحديث غير موجود في البيانات المشحونة"))
                                rows.add(LibRow(1, "الرقم " + U.digits(num.toString()) + " في " + (if (book.isBlank()) "كتاب غير معروف" else HadithStore.label(book)) + " غير موجود في نسخة البيانات المشحونة مع التطبيق، فلم نعرض نصًا."))
                            } else {
                                rows.add(LibRow(3, e.optString("h"), HadithStore.label(book) + "، رقم " + U.digits(num.toString()) + " في بيانات المصدر"))
                                paras(r.second, rows)
                                val g = HadithStore.grades(ctx, r.first.file, num.toString())
                                // ٢٢ ديسمبر ٢٠٢٦ — **الصحيحان مابيعرضوش سطر حكم لكل حديث.**
                                // الحكم على مستوى الكتاب في الترويسة («من الصحيحين»)،
                                // وممنوع «بلا حكم» عليهما — دي إهانة للصحيحين.
                                val gl = HadithStore.gradeLine(g, book)
                                if (gl.isNotBlank()) rows.add(LibRow(1, gl))
                            }
                        } else {
                            rows.add(LibRow(3, e.getString("h"), "كتابة التطبيق (عامة)"))
                            paras(e.optString("b"), rows)
                        }
                        rows.add(LibRow(5, ""))
                    }
                }
                // ٢٤ ديسمبر ٢٠٢٦ — «الملف مش موجود» كانت كدبة: الملف موجود، المسار بس
                // جاي بلا قسم. `Lib-health_cat` من غير `q` بقى يعرض الأقسام، واللي مش
                // موجود بقى يقول «مفيش قسم بالاسم ده» مش «الملف مش موجود».
                if (!found) {
                    if (q.isBlank()) {
                        rows.add(LibRow(1, "اختار قسم من أقسام الصحة والعادات:"))
                        if (cats != null) for (k in 0 until cats.length()) {
                            val c = cats.getJSONObject(k)
                            rows.add(LibRow(2, c.optString("t"), "افتح القسم") { open(make("health_cat", 0, c.optString("k"))) })
                        }
                        if (cats == null || cats.length() == 0) rows.add(LibRow(1, "ملف الصحة والعادات مش في الحزمة."))
                    } else {
                        rows.add(LibRow(1, "مفيش قسم بالاسم «" + q + "» في ملف الصحة والعادات."))
                    }
                }
                val mine = when (q) { "habits" -> userRows("habit"); "exercises" -> userRows("exercise"); "recipes" -> userRows("recipe"); else -> emptyList() }
                if (mine.isNotEmpty()) { rows.add(LibRow(3, "ما أضفتَه")); rows.addAll(mine) }
                rows.add(LibRow(2, "إضافة أو تعديل من لوحة الإدارة", "") { open(com.daftari.app.ui.misc.AdminFragment()) })
                set(rows)
            }
            "ruqya" -> {
                val js = assetJson("ruqya.json"); val rows = mutableListOf(LibRow(1, LibNote.RUQYA))
                rows.add(LibRow(3, "من القرآن"))
                val v = js.getJSONArray("verses")
                for (k in 0 until v.length()) { val o = v.getJSONObject(k); val s = o.getInt("s")
                    val ay = QuranDb.ayahs(ctx, s).filter { it.first in o.getInt("a")..o.getInt("b") }
                    rows.add(LibRow(3, o.getString("t"), "سورة " + QuranDb.SURA_NAMES[s - 1] + "، الآيات " + o.getInt("a") + " إلى " + o.getInt("b") + " (نص Tanzil)"))
                    rows.add(LibRow(4, ay.joinToString(" ") { it.second + " ﴿" + U.ayahNum(it.first) + "﴾" })); rows.add(LibRow(5, "")) }   // رقم الآية عربي-هندي (قرار ٦:٤٧م)
                rows.add(LibRow(3, "من السنة"))
                val h = js.getJSONArray("hadith")
                for (k in 0 until h.length()) { val o = h.getJSONObject(k); val r = HadithStore.find(ctx, o.getString("book"), o.getInt("n").toString()) ?: continue
                    rows.add(LibRow(3, o.getString("t"), HadithStore.label(o.getString("book")) + "، رقم " + o.getInt("n") + " في بيانات المصدر، بلا درجة منفصلة في المصدر"))
                    rows.add(LibRow(4, r.second)); rows.add(LibRow(5, "")) }
                val mine = userRows("ruqya")
                if (mine.isNotEmpty()) { rows.add(LibRow(3, "ما أضفتَه")); rows.addAll(mine) }
                set(rows)
            }
            "routine" -> {
                val presets = listOf("صلاة الضحى", "وردي من القرآن", "أذكار الصباح", "أذكار المساء", "السنن الرواتب", "صلاة الوتر", "أذكار النوم", "صيام الاثنين والخميس", "صدقة ولو قليلة", "مراجعة المحفوظ", "شرب الماء", "مشي أو تمرين خفيف", "النوم في موعد ثابت")
                val rows = mutableListOf(LibRow(1, "عناوين عادات ثابتة تضيفها إلى «المهام الثابتة» في صفحة اليوم. هذه عناوين فقط بلا أحكام ولا فضائل من عندنا؛ راجع أهل العلم في أحكامها."))
                fun add(t: String) { lifecycleScope.launch {
                    val dao = com.daftari.app.data.AppDb.get(ctx).dao()
                    val ex = withContext(Dispatchers.IO) { dao.allTasks() }
                    if (ex.any { it.title == t }) { android.widget.Toast.makeText(ctx, "موجودة من قبل", android.widget.Toast.LENGTH_SHORT).show(); return@launch }
                    withContext(Dispatchers.IO) { dao.saveTask(com.daftari.app.data.FixedTask(0, t, ex.size, true)) }
                    android.widget.Toast.makeText(ctx, "أضيفت إلى المهام الثابتة", android.widget.Toast.LENGTH_SHORT).show() } }
                presets.forEach { t -> rows.add(LibRow(2, "＋ $t", "اضغط لإضافتها للمهام الثابتة") { add(t) }) }
                AdminStore.byCat(ctx, "routine").forEach { e -> rows.add(LibRow(2, "＋ " + e.title, "من إضافتك، اضغط لإضافتها للمهام الثابتة") { add(e.title) }) }
                rows.add(LibRow(2, "إضافة روتين مخصص", "من لوحة الإدارة") { open(com.daftari.app.ui.misc.AdminFragment()) })
                set(rows)
            }
            "taj_legend" -> {
                val rows = mutableListOf(LibRow(1, "الشرح بصياغتنا من أحكام التجويد المشهورة، ولم يراجعه معلّم بعد، فراجع دورة التجويد في التطبيق أو معلمًا قبل الاعتماد."))
                for ((k, p) in TajweedStore.RULES) rows.add(LibRow(3, "■■ " + p.first, TAJ_MEANING[k] ?: "", p.second))
                set(rows)
            }
            // بند ٣٨١: رفّ الحديث الموسّع وكتب الرجال — مدخل لكتب الحديث الموجودة، وكتب الرجال متسجّلة كناقصة.
            "shelf_hadith" -> {
                val rows = mutableListOf(LibRow(1, SHELF_HADITH_NOTE))
                rows.add(LibRow(3, "الصحيحان", "بلا درجات في المصدر"))
                for (k in listOf("bukhari", "muslim")) {
                    rows.add(LibRow(2, HadithStore.label(k), "حديث · بدرجات العلماء كما في المصدر · ببحث") { open(make("hd_secs", 0, k)) })
                }
                rows.add(LibRow(3, "السنن والموطأ", "فيها الصحيح والضعيف كما في المصدر"))
                for (k in listOf("abudawud", "tirmidhi", "nasai", "ibnmajah", "malik")) {
                    rows.add(LibRow(2, HadithStore.label(k), "مع درجات العلماء · مع بحث") { open(make("hd_secs", 0, k)) })
                }
                rows.add(LibRow(3, "جوامع ومختارات"))
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا، ويكي مصدر") { open(make("adab")) })
                rows.add(LibRow(2, "الأربعون النووية", "42 حديثًا بتخريج المصنف") { open(LibraryFragment()) })
                rows.add(LibRow(3, "كتب الرجال", "تراجم الرواة وأحوالهم"))
                rows.add(LibRow(1, SHELF_RIJAL_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, "الترتيب والوصف محرَّران من فريق دفتري. نصوص الأحاديث ودرجاتها كما في مصادرها المذكورة تحت كل كتاب، وراجع أهل العلم قبل العمل."))
                set(rows)
            }
            // بند ٣٨٦: رفّ السير والتراجم والتاريخ — كتب موجودة، والباقي مسجّل ناقص، بلا حكم على الأخبار.
            "shelf_siyar" -> {
                val rows = mutableListOf(LibRow(1, SHELF_SIYAR_NOTE))
                rows.add(LibRow(3, "السيرة النبوية", "في كتب موجودة أصلًا في التطبيق"))
                rows.add(LibRow(2, "زاد المعاد في هدي خير العباد", "ابن قيم الجوزية · خمسة مجلدات · ويكي مصدر") { open(make("wb_list")) })
                rows.add(LibRow(3, "أخبار الأنبياء والأمم"))
                rows.add(LibRow(2, "قصص الأنبياء لابن كثير", "ابن كثير · ويكي مصدر") { open(make("qisas_list")) })
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب سير وتراجم وتاريخ لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "سيرة ابن هشام",
                    "البداية والنهاية لابن كثير",
                    "الطبقات الكبرى لابن سعد",
                    "سير أعلام النبلاء للذهبي",
                    "تاريخ الرسل والملوك للطبري"
                )) rows.add(LibRow(2, t, SHELF_SIYAR_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_SIYAR_CAUTION))
                set(rows)
            }
            // بند ٣٨٧: رفّ نساء العلم — مدخل لكتب موجودة، والباقي مسجّل ناقص، بلا ترجمة ولا ترتيب بفضل من عندنا.
            "shelf_nisa" -> {
                val rows = mutableListOf(LibRow(1, SHELF_NISA_NOTE))
                rows.add(LibRow(3, "أين تقرأ في التطبيق", "كتب موجودة، والبحث داخلها هو الطريق إلى ما ورد فيها"))
                for (k in listOf("bukhari", "muslim")) {
                    rows.add(LibRow(2, HadithStore.label(k), "حديث · بدرجات العلماء كما في المصدر · ببحث") { open(make("hd_secs", 0, k)) })
                }
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا، ويكي مصدر") { open(make("adab")) })
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب تراجم تُطلب منها تراجم النساء العالمات، ولا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "أخبار النساء",
                    "الإصابة في تمييز الصحابة",
                    "الطبقات الكبرى لابن سعد",
                    "سير أعلام النبلاء للذهبي",
                    "الوافي بالوفيات للصفدي"
                )) rows.add(LibRow(2, t, SHELF_NISA_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_NISA_CAUTION))
                set(rows)
            }
            // بند ٣٨٨: رفّ اللغة والأدب — ما في التطبيق قريب من الموضوع، والباقي مسجّل ناقص، بلا حكم لغوي من عندنا.
            "shelf_lugha" -> {
                val rows = mutableListOf(LibRow(1, SHELF_LUGHA_NOTE))
                rows.add(LibRow(3, "قريب من الموضوع في التطبيق", "ليس كتاب لغة، ومكتوب ذلك في كل صف"))
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "أحاديث في الأدب والأخلاق، وليس كتاب لغة") { open(make("adab")) })
                rows.add(LibRow(2, "كتب أخرى لأئمة أهل السنة", "منها «الفوائد» وفيه لطائف لغوية، وليست كتب لغة") { open(make("wb_list")) })
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب لغة وأدب لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "البيان والتبيين للجاحظ",
                    "الكامل في اللغة والأدب للمبرد",
                    "أدب الكاتب لابن قتيبة",
                    "الخصائص لابن جني",
                    "المزهر في علوم اللغة للسيوطي",
                    "دلائل الإعجاز للجرجاني"
                )) rows.add(LibRow(2, t, SHELF_LUGHA_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_LUGHA_CAUTION))
                set(rows)
            }
            // بند ٣٨٩: رفّ العلوم والحضارة والرحلات — الحالة الصادقة: لا كتاب مخصّص في التطبيق بعد.
            "shelf_ulum" -> {
                val rows = mutableListOf(LibRow(1, SHELF_ULUM_NOTE))
                rows.add(LibRow(3, "الحالة الآن", "مكتوبة كما هي بلا تجميل"))
                rows.add(LibRow(1, "لا يوجد في التطبيق كتاب مخصّص للعلوم والحضارة والرحلات. الكتب الموجودة الآن في التفسير والحديث والعقيدة والفقه والتزكية والسير واللغة، وليست من هذا الباب، فلا نضعها هنا لنملأ الرفّ."))
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب علوم وحضارة ورحلات لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "الفهرست لابن النديم",
                    "عيون الأنباء في طبقات الأطباء لابن أبي أصيبعة",
                    "نزهة المشتاق في اختراق الآفاق للإدريسي",
                    "رحلة ابن جبير",
                    "تحفة النظار في غرائب الأمصار (رحلة ابن بطوطة)",
                    "المقدمة لابن خلدون"
                )) rows.add(LibRow(2, t, SHELF_ULUM_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_ULUM_CAUTION))
                set(rows)
            }
            // بند ٣٩٠: أدلّة القراءة — بطاقات فقط، وكل رابط خارجي فُتح وتحقّقنا منه.
            "shelf_dalil" -> {
                val rows = mutableListOf(LibRow(1, SHELF_DALIL_NOTE))
                rows.add(LibRow(3, "أدلّة داخل التطبيق", "كل بطاقة تفتح رفًّا موجودًا فعلًا"))
                for (p in listOf(
                    Triple("دليل العقيدة والسنة", "من المتون إلى الشروح", "shelf_aqida"),
                    Triple("دليل التفسير", "التفسير الميسر وابن كثير، وما لم يُضف بعد", "shelf_tafsir"),
                    Triple("دليل الحديث وكتب الرجال", "من الصحيحين إلى السنن والموطأ", "shelf_hadith"),
                    Triple("دليل الفقه بلا فتوى", "كتب الأحكام والهدي النبوي، بلا مقارنة ولا ترجيح", "shelf_fiqh"),
                    Triple("دليل التزكية والأخلاق", "الرقائق والسلوك، بلا تزكية نفس", "shelf_tazkiya"),
                    Triple("دليل السير والتراجم", "السيرة وأخبار الأمم، بلا تصحيح من عندنا", "shelf_siyar"),
                    Triple("دليل اللغة والأدب", "اللغة والأدب، بلا قاعدة لغوية من عندنا", "shelf_lugha"),
                    Triple("دليل الأصول والمنهج", "ترتيب قراءة على ثلاث مراحل", "shelf_usul")
                )) rows.add(LibRow(2, p.first, p.second) { open(make(p.third)) })
                rows.add(LibRow(3, "روابط خارجية تحقّقنا منها", "ويكي مصدر — تُفتح في المتصفح"))
                rows.add(LibRow(2, "زاد المعاد في هدي خير العباد", "ويكي مصدر — الصفحة تحقّقت") { openUrl(DALIL_URL_ZAD) })
                rows.add(LibRow(2, "قصص الأنبياء لابن كثير", "ويكي مصدر — الصفحة تحقّقت") { openUrl(DALIL_URL_QISAS) })
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "ويكي مصدر — الصفحة تحقّقت") { openUrl(DALIL_URL_ADAB) })
                rows.add(LibRow(1, "أي رابط لم نفتحه ونرَ صفحته لا يُضاف هنا. وما يحتاج مصدرًا شرعيًا ولم يوجد يُسجَّل ناقصًا."))
                // سطر النقص الصريح (حارس ShelfDalilTest): أي دليل ناقص بيتقال بصراحة، مش بيتسكت عنه.
                rows.add(LibRow(3, "ما لم يُضف بعد", "بلا نص من عندنا"))
                rows.add(LibRow(1, SHELF_DALIL_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_DALIL_CAUTION))
                set(rows)
            }
            // بند ٣٨٥: رفّ التزكية والأخلاق — ترتيب كتب موجودة، بلا تزكية نفس ولا حكم على أحد.
            "shelf_tazkiya" -> {
                val rows = mutableListOf(LibRow(1, SHELF_TAZKIYA_NOTE))
                val meta = HashMap<String, Pair<String, String>>()
                try {
                    val arr = org.json.JSONArray(ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                    for (k in 0 until arr.length()) { val o = arr.getJSONObject(k); meta[o.getString("id")] = o.getString("title") to o.getString("author") }
                } catch (e: Throwable) { }
                val stages = listOf(
                    Triple("المرحلة 1 — مختصرات", "أقصر ما في الرفّ، تُقرأ أولًا", listOf("wabil", "fawaid", "risala")),
                    Triple("المرحلة 2 — الصبر والشكر والسلوك", "بعد المختصرات", listOf("iddat", "tariq")),
                    Triple("المرحلة 3 — المطولات", "كتب أطول تُقرأ على مهل", listOf("ighatha", "jawab"))
                )
                for ((head, sub, ids) in stages) {
                    rows.add(LibRow(3, head, sub))
                    for (id in ids) {
                        val m = meta[id]
                        if (m != null) rows.add(LibRow(2, m.first, m.second + " · ويكي مصدر") { open(make("wb_book", 0, id)) })
                        // **بلا معرّف خام في صف المستخدم** — نفس `shelf_aqida`.
                        else rows.add(LibRow(2, "كتاب لم يُضف بعد", SHELF_TAZKIYA_MISSING))
                    }
                }
                rows.add(LibRow(3, "الأدب النبوي"))
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا · ويكي مصدر") { open(make("adab")) })
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب رقائق وأخلاق لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "مدارج السالكين لابن القيم (مختارات)",
                    "رياض الصالحين للنووي",
                    "الزهد لابن المبارك",
                    "الرقائق لابن قدامة",
                    "صفة الصفوة لابن الجوزي"
                )) rows.add(LibRow(2, t, SHELF_TAZKIYA_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_TAZKIYA_CAUTION))
                set(rows)
            }
            // بند ٣٨٤: رفّ الفقه المقارن والخلاف — ترتيب كتب موجودة فقط، بلا مقارنة ولا ترجيح ولا فتوى.
            "shelf_fiqh" -> {
                val rows = mutableListOf(LibRow(1, SHELF_FIQH_NOTE))
                rows.add(LibRow(3, "الهدي النبوي وأبواب الأحكام", "أوسع ما في التطبيق في هذا الباب"))
                for (id in listOf("zad1", "zad2", "zad3", "zad4", "zad5")) {
                    val t = when (id) {
                        "zad1" -> "زاد المعاد — المجلد الأول"
                        "zad2" -> "زاد المعاد — المجلد الثاني"
                        "zad3" -> "زاد المعاد — المجلد الثالث"
                        "zad4" -> "زاد المعاد — المجلد الرابع"
                        else -> "زاد المعاد — المجلد الخامس"
                    }
                    rows.add(LibRow(2, t, "ابن قيم الجوزية · ويكي مصدر") { open(make("wb_book", 0, id)) })
                }
                rows.add(LibRow(3, "الأدب والأخلاق العملية"))
                rows.add(LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا · ويكي مصدر") { open(make("adab")) })
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب فقه ومقارنة مذاهب لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "بداية المجتهد ونهاية المقتصد لابن رشد",
                    "المغني لابن قدامة",
                    "المجموع شرح المهذب للنووي",
                    "المحلى بالآثار لابن حزم",
                    "شرح معاني الآثار للطحاوي",
                    "نيل الأوطار للشوكاني"
                )) rows.add(LibRow(2, t, SHELF_FIQH_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, SHELF_FIQH_CAUTION))
                set(rows)
            }
            // بند ٣٨٣: رفّ العقيدة والسنة — كتب موجودة أصلًا، والباقي مسجّل «لم يُضف بعد — يحتاج مراجع».
            "shelf_aqida" -> {
                val rows = mutableListOf(LibRow(1, SHELF_AQIDA_NOTE))
                val meta = HashMap<String, Pair<String, String>>()
                try {
                    val arr = org.json.JSONArray(ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                    for (k in 0 until arr.length()) { val o = arr.getJSONObject(k); meta[o.getString("id")] = o.getString("title") to o.getString("author") }
                } catch (e: Throwable) { }
                val stages = listOf(
                    Triple("المرحلة 1 — المتون المختصرة", "تُقرأ أولًا، وهي أقصر ما في الرفّ", listOf("tahawi", "lumat", "usul", "qawaid")),
                    Triple("المرحلة 2 — التوسّع", "بعد إتمام متون المرحلة الأولى", listOf("wasitiyya", "tadmuriyya", "furqan"))
                )
                for ((head, sub, ids) in stages) {
                    rows.add(LibRow(3, head, sub))
                    for (id in ids) {
                        when (id) {
                            "usul" -> rows.add(LibRow(2, "الأصول الثلاثة", "محمد بن عبد الوهاب (ت 1206هـ) · ويكي مصدر") { open(make("usul")) })
                            "qawaid" -> rows.add(LibRow(2, "القواعد الأربع", "محمد بن عبد الوهاب (ت 1206هـ) · ويكي مصدر") { open(make("qawaid")) })
                            else -> {
                                val m = meta[id]
                                if (m != null) rows.add(LibRow(2, m.first, m.second + " · ويكي مصدر") { open(make("wb_book", 0, id)) })
// **بلا معرّف خام في صف المستخدم.** `id` زي `wasitiyya` معرّف ملف داخلي، ومكانه الكود مش
                                // القايمة. و`meta` مش فيه، فمفيش اسم كتاب نعرفه — واسم مخترع أسوأ من
                                // «لم يُضف بعد». نفس عيب `failOpen` اللي اتصلّح، في صف بدل رسالة.
                                else rows.add(LibRow(2, "كتاب لم يُضف بعد", SHELF_AQIDA_MISSING))
                            }
                        }
                    }
                }
                rows.add(LibRow(3, "ما لم يُضف بعد", "كتب في العقيدة والسنة لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "شرح العقيدة الطحاوية لابن أبي العز",
                    "السنة لعبد الله بن أحمد",
                    "الإبانة الكبرى لابن بطة",
                    "الشريعة للآجري",
                    "أصول السنة لابن أبي زمنين",
                    "شرح أصول اعتقاد أهل السنة للالكائي"
                )) rows.add(LibRow(2, t, SHELF_AQIDA_MISSING))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, "الترتيب والوصف محرَّران من فريق دفتري، ولا فتوى ولا تزكية لكتاب. النصوص كلها من ويكي مصدر العربية (CC BY-SA 4.0 للنقل الرقمي) كما هي في كل كتاب، وراجع طبعة محققة قبل الاستشهاد."))
                set(rows)
            }
            // بند ٣٨٢: رفّ التفسير الموسّع — مدخل للتفاسير المتاحة، والباقي مسجّل كناقص لا مخترَع.
            "shelf_tafsir" -> {
                val rows = mutableListOf(LibRow(1, SHELF_TAFSIR_NOTE))
                rows.add(LibRow(3, "تفسير كامل لكل آيات القرآن", "المتاح في التطبيق الآن"))
                rows.add(LibRow(2, "التفسير الميسر", "6236 آية · مجمع الملك فهد · QuranEnc") { open(make("mu_list")) })
                // ٢٠٢٦/١٢/٢٠ — المختصر والجلالين **متشحنين وموصولين** في `Tafsir3.BOOKS`
                // (muyassar · mukhtasar · jalalayn) وكانوا غايبين عن الرفّ: واحد مش مذكور
                // والتاني متسجّل «ما لم يُضف بعد». المستخدم كان بيشوف ناقص وهو موجود.
                rows.add(LibRow(2, "المختصر في تفسير القرآن الكريم", "6236 آية · مركز تفسير للدراسات القرآنية") {
                    open(com.daftari.app.tools.Tafsir3Screen.of(1, 1)) })
                rows.add(LibRow(2, "تفسير الجلالين", "جلال الدين المحلي (ت 864هـ) وجلال الدين السيوطي (ت 911هـ)") {
                    open(com.daftari.app.tools.Tafsir3Screen.of(1, 1)) })
                rows.add(LibRow(2, "تفسير القرآن العظيم لابن كثير", "تفسير كامل · 114 سورة · بلا ترقيم آيات") { open(make("tafsir_list")) })
                rows.add(LibRow(3, "طريقة القراءة", "من فريق دفتري"))
                rows.add(LibRow(1, SHELF_TAFSIR_READ_HINT))
                rows.add(LibRow(3, "ما لم يُضف بعد", "تفاسير مشهورة لا يوجد لها في التطبيق نص مرخّص متحقّق"))
                for (t in listOf(
                    "تفسير السعدي (تيسير الكريم الرحمن)",
                    "جامع البيان للطبري",
                    "الجامع لأحكام القرآن للقرطبي",
                    "معالم التنزيل للبغوي"
                )) rows.add(LibRow(2, t, SHELF_TAFSIR_MISSING))
                rows.add(LibRow(3, "الرخصة والمصدر", "بالتفصيل"))
                rows.add(LibRow(1, SHELF_TAFSIR_LICENCES))
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, "الترتيب والوصف وطريقة القراءة محرَّرة من فريق دفتري، ولا فتوى ولا تزكية لكتاب. النصوص كما في مصادرها، وراجع طبعة محققة قبل الاستشهاد."))
                set(rows)
            }
            // بند ٣٨٠: رفّ الأصول والمنهج — ترتيب قراءة مقترح للكتب الموجودة أصلًا في التطبيق.
            // مفيش أي نص شرعي جديد ولا تزكية كتاب: أسماء الكتب ومؤلفيها كما في بياناتها، والترتيب من عند المساعد.
            "shelf_usul" -> {
                val rows = mutableListOf(LibRow(1, SHELF_USUL_NOTE))
                val stages = listOf(
                    Triple("المرحلة 1 — البداية", "متون قصيرة تُقرأ أولًا", listOf("tahawi", "lumat", "usul", "qawaid")),
                    Triple("المرحلة 2 — التوسّع", "بعد إتمام متون المرحلة الأولى", listOf("wasitiyya", "tadmuriyya", "furqan")),
                    Triple("المرحلة 3 — المنهج والسلوك", "كتب أطول تُقرأ على مهل", listOf("iqtida", "ighatha", "wabil", "iddat", "tariq", "jawab", "risala", "fawaid"))
                )
                val meta = HashMap<String, Pair<String, String>>()
                try {
                    val arr = org.json.JSONArray(ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                    for (k in 0 until arr.length()) { val o = arr.getJSONObject(k); meta[o.getString("id")] = o.getString("title") to o.getString("author") }
                } catch (e: Throwable) { }
                for ((head, sub, ids) in stages) {
                    rows.add(LibRow(3, head, sub))
                    for (id in ids) {
                        when (id) {
                            "usul" -> rows.add(LibRow(2, "الأصول الثلاثة", "محمد بن عبد الوهاب (ت 1206هـ) — ويكي مصدر") { open(make("usul")) })
                            "qawaid" -> rows.add(LibRow(2, "القواعد الأربع", "محمد بن عبد الوهاب (ت 1206هـ) — ويكي مصدر") { open(make("qawaid")) })
                            else -> {
                                // **بلا سكوت.** الرفّ ده كان بيسقط أي كتاب ناقص بصمت (`if` بلا `else`)
                                // والرفوف العشرة التانية بتكتب صف «لم يُضف بعد» — يعني رفّ واحد
                                // بيوهم إن القائمة كاملة. نفس القاعدة على الرفوف كلها.
                                val m = meta[id]
                                if (m != null) rows.add(LibRow(2, m.first, m.second + " — ويكي مصدر") { open(make("wb_book", 0, id)) })
                                // **بلا معرّف خام في صف المستخدم** — نفس `shelf_aqida` و`shelf_tazkiya`.
                                else rows.add(LibRow(2, "كتاب لم يُضف بعد", SHELF_USUL_MISSING))
                            }
                        }
                    }
                }
                rows.add(LibRow(5, ""))
                rows.add(LibRow(1, "هذا الترتيب والوصف محرَّر من فريق دفتري، ولا فتوى ولا تزكية لكتاب. النصوص كلها من ويكي مصدر العربية (CC BY-SA 4.0 للنقل الرقمي) كما هي في كل كتاب، وراجع طبعة محققة قبل الاستشهاد."))
                set(rows)
            }
            "wb_list" -> {
                val rows = mutableListOf(LibRow(1, "كتب لأئمة أهل السنة من ويكي مصدر العربية (CC BY-SA 4.0 للنقل الرقمي). المؤلف والمصدر ظاهران لكل كتاب. النقل قد يحوي أخطاء طباعية فراجع الطبعات المحققة."))
                try {
                    val arr = org.json.JSONArray(ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                    for (k in 0 until arr.length()) { val o = arr.getJSONObject(k)
                        rows.add(LibRow(2, o.getString("title"), "المؤلف: " + o.getString("author")) { open(make("wb_book", 0, o.getString("id"))) }) }
                } catch (e: Throwable) { rows.add(LibRow(1, "لا كتب مضافة هنا بعد.")) }
                set(rows)
            }
            "wb_book" -> openBookAsync(q, { load(mode) }) { js ->
                val s = js.getJSONArray("sections")
                val rows = mutableListOf(LibRow(1, "المؤلف: " + js.optString("author") + " | المصدر: " + js.optString("source") + " | الرخصة: " + js.optString("licence")))
                for (k in 0 until s.length()) rows.add(LibRow(2, s.getJSONObject(k).optString("h").ifBlank { "(بلا عنوان)" }) { open(make("wb_sec", k, q)) })
                rows
            }
            "wb_sec" -> openBookAsync(q, { load(mode) }) { js ->
                val o = js.getJSONArray("sections").getJSONObject(a)
                setLast(mode, a, q, js.optString("title") + ": " + o.optString("h"))
                val rows = mutableListOf(LibRow(3, o.optString("h"), js.optString("title") + " | " + js.optString("author"))); paras(o.optString("b"), rows)
                rows.add(LibRow(5, "")); rows.add(LibRow(1, "المصدر: " + js.optString("source") + " | الرخصة: " + js.optString("licence"))); rows
            }
            "user_entry" -> {
                val e = AdminStore.get(ctx, q)
                if (e == null) { set(listOf(LibRow(1, "لم يعد هذا العنصر موجودًا."))); return true }
                val rows = mutableListOf(LibRow(3, e.title, AdminStore.catName(e.cat) + (if (e.author.isNotBlank()) " | المؤلف: " + e.author else "") + (if (e.source.isNotBlank()) " | المصدر: " + e.source else "")))
                paras(e.body, rows)
                if (e.url.isNotBlank()) rows.add(LibRow(2, "فتح الرابط", e.url) { openUrl(e.url) })
                if (e.file.isNotBlank()) rows.add(LibRow(2, "تشغيل أو إيقاف الصوت", "") { toggleAudio(e.file) })
                rows.add(LibRow(1, "أضفتَ هذا بنفسك، ومسؤولية مصدره ورخصته عليك."))
                set(rows)
            }
            else -> return false
        }
        return true
    }

    private fun gradeRow(file: String, n: String): LibRow? = try {
        val bk = file.substringAfterLast('/').substringBefore('_')
        val g = HadithStore.gradeLine(HadithStore.grades(requireContext(), file, n), bk)
        if (g.isNotEmpty()) LibRow(1, g) else null
    } catch (e: Throwable) { CrashGuard.log(e); null }
    private fun hadithHead(book: String, n: String): LibRow {
        var rr: LibRow? = null
        // ٢٤ ديسمبر ٢٠٢٦ — **الرقم اتشال من العنوان.** الترقيم من `fawazahmed0`، و`LibNote.HADITH`
        // نفسه بيقول إنه ممكن يختلف عن الطبعة المطبوعة. القاعدة: الرقم يظهر بس لو مطابق
        // لترقيم طبعة معروفة للمستخدم — ومش مطابق، فمش بيتعرض.
        val r = LibRow(3, "حديث", if (isBm(book, n)) "★ محفوظ" else "☆ اضغط للحفظ") {
            val on = toggleBm(book, n); rr?.sub = if (on) "★ محفوظ" else "☆ اضغط للحفظ"; rv?.adapter?.notifyDataSetChanged()
        }
        rr = r; return r
    }

    private var searchJob: kotlinx.coroutines.Job? = null
    private fun hdSearch(key: String, t: String) {
        val ctx = requireContext(); val nq = fastNorm(t)
        if (nq.length < 2) { msg?.text = "اكتب كلمتين أو أكثر من حرفين."; return }
        msg?.text = "جارٍ البحث…"
        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            val rows = withContext(Dispatchers.IO) {
                val out = ArrayList<LibRow>(); var cnt = 0
                try {
                    val b = HadithStore.book(ctx, key)
                    if (b == null) {
                        // الكتاب مش موجود: نقولها صريح بدل ما البحث يطلع «لا نتائج» وهو ما اشتغلش أصلًا.
                        out.add(LibRow(1, "الكتاب ده مش موجود في النسخة دي، فالبحث ما اشتغلش عليه."))
                        cnt = -1
                        return@withContext out
                    }
                    loop@ for (s in b.secs) for ((n, tx) in HadithStore.items(ctx, s.file)) {
                        if (SearchText.matches(tx, t)) {
                            out.add(hadithHead(key, n)); out.add(LibRow(1, s.name)); out.add(LibRow(4, tx)); gradeRow(s.file, n)?.let { out.add(it) }; out.add(LibRow(5, "")); cnt++
                            if (cnt >= SEARCH_CAP) break@loop
                        }
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
                if (cnt == 0) out.add(LibRow(1, "لا نتائج."))
                else if (cnt >= SEARCH_CAP) out.add(LibRow(1, "عُرضت أول " + SEARCH_CAP + " نتيجة، ضيّق البحث."))
                out
            }
            if (!isAdded) return@launch
            msg?.text = ""; set(rows); hideKb()
        }
    }

    private fun toggleAudio(path: String) {
        try {
            val p = mp
            if (p != null && p.isPlaying) { p.stop(); p.release(); mp = null; com.daftari.app.build.sys.SysBAudio.release(); return }
            val gate = com.daftari.app.build.sys.SysBAudio.claim(requireContext(), java.io.File(path).name)
            if (!gate.allowed) { android.widget.Toast.makeText(requireContext(), gate.reason, android.widget.Toast.LENGTH_SHORT).show(); return }
            mp?.release()
            mp = android.media.MediaPlayer().apply { setDataSource(path); setOnCompletionListener { it.release(); if (mp === it) mp = null; com.daftari.app.build.sys.SysBAudio.release() }; prepare(); start() }
        } catch (e: Throwable) { CrashGuard.log(e); mp = null; android.widget.Toast.makeText(requireContext(), "تعذّر تشغيل الملف", android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun set(rows: List<LibRow>) { lastRows = rows; rv?.adapter = RowsAdapter(rows); applyReadingChrome(rows) }

    /**
     * عناصر القراءة بتتضاف بعد وصول الصفوف، ومرة واحدة بس.
     *  - زرارا الحجم: أي نص متن (kind 4) — بدونهما مش بيأثروا في حاجة.
     *  - مفتاح الألوان: نص فيه تلوين `ReaderMark` فعلًا — بدونه بيشرح حاجة مش موجودة.
     */
    private fun applyReadingChrome(rows: List<LibRow>) {
        try {
            if (!sizeBtnsAdded && rows.any { it.kind == 4 }) {
                barRef?.let { b ->
                    b.addView(sizeBtnView("أ-", -2f))
                    b.addView(sizeBtnView("أ+", 2f))
                    sizeBtnsAdded = true
                }
            }
            if (!legendAdded && rows.any { it.kind == 4 && ReaderMark.hasMarks(it.text) }) {
                colRef?.let { c -> c.addView(legend(c.context)); legendAdded = true }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun sizeBtnView(label: String, d: Float): TextView {
        val ctx = requireContext()
        return TextView(ctx).apply {
            text = label; textSize = 18f; setPadding(26, 8, 26, 8)
            // ٢٢ ديسمبر ٢٠٢٦ — نص مش زينة: الذهبي كلون نص = gold_text دايمًا.
            setTextColor(resources.getColor(R.color.accent_ink, null)); isClickable = true
            contentDescription = if (d > 0) "تكبير الخط" else "تصغير الخط"
            setOnClickListener { prefs.readerSize = prefs.readerSize + d; bodySize = prefs.readerSize; rv?.adapter?.notifyDataSetChanged() }
        }
    }

    /**
     * فتح كتاب من assets خارج خيط الواجهة، بمهلة ثانيتين وحالة خطأ عربية واضحة.
     * سبب الإصلاح: التحليل على خيط الواجهة كان يجمّد الشاشة على الكتب الكبيرة،
     * وأي استثناء كان يبلع فيسيب الشاشة على اللودر بلا نهاية.
     */
    private fun openBookAsync(id: String, retry: () -> Unit, build: (org.json.JSONObject) -> List<LibRow>) {
        val name = id
        msg?.text = "جارٍ فتح الكتاب…"
        set(listOf(LibRow(1, "جارٍ فتح الكتاب…")))
        lifecycleScope.launch {
            val t0 = System.currentTimeMillis()
            val res = withContext(Dispatchers.IO) {
                try { org.json.JSONObject(requireContext().assets.open("books/w_$name.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
                catch (e: Throwable) { CrashGuard.log(e); null }
            }
            val took = System.currentTimeMillis() - t0
            if (!isAdded) return@launch
            if (res == null) { failOpen(name, "الملف غير موجود أو تالف داخل الحزمة", retry); return@launch }
            // **المهلة تفضل** (عشان الشاشة ما تتعلّقش)، **بس الكلام يتغيّر**: الكتاب مش تالف،
            // الفتح خد وقتًا. «تعذّر الفتح» على كتاب سليم بتخلي المستخدم يفتكر إن الملف بايظ.
            if (took > 2000) { failOpen(name, "خد وقتًا طويلًا في الفتح، وده مش معناه إن الملف تالف", retry); return@launch }
            val rows = try { build(res) } catch (e: Throwable) { CrashGuard.log(e); null }
            if (rows == null) { failOpen(name, "بنية الملف غير مكتملة (عنوان أو أقسام ناقصة)", retry); return@launch }
            msg?.text = ""
            set(rows)
        }
    }

    private fun failOpen(id: String, why: String, retry: () -> Unit) {
        msg?.text = ""
        set(listOf(
            // **بلا معرّف تقني وبلا مللي في وش المستخدم.** كان بيكتب «تعذّر فتح الكتاب «اسم الملف»:
            // … (١٨٤٧ مللي)» — معرّف داخلي ووحدة زمن داخلية، والاتنين مالهمش لازمة عند القارئ.
            LibRow(1, "تعذّر فتح الكتاب: " + why + ". لم نعرض كتابًا ناقصًا ولا نخترع نصًا."),
            LibRow(2, "إعادة المحاولة", "اضغط لإعادة فتح نفس الكتاب", null, retry)
        ))
    }

    private fun load(mode: String) {
        val a = arguments?.getInt("a") ?: 0
        when (mode) {
            "hub" -> set(listOf(
                LibRow(1, "الكتب والتفاسير: كلها من ويكي مصدر العربية برخصة CC BY-SA 4.0 للنقل الرقمي، والنصوص تراثية. لكل كتاب مصدره ورخصته في أول صفحته."),
                LibRow(2, "الأربعون النووية", "42 حديثًا بتخريج المصنف") { open(LibraryFragment()) },
                LibRow(2, "الأدب المفرد للإمام البخاري", "1322 حديثًا، مع بحث") { open(make("adab")) },
                LibRow(2, "تفسير القرآن العظيم لابن كثير", "تفسير كامل · 114 سورة · بلا ترقيم آيات") { open(make("tafsir_list")) },
                LibRow(2, "الأصول الثلاثة", "محمد بن عبد الوهاب") { open(make("usul")) },
                LibRow(2, "القواعد الأربع", "محمد بن عبد الوهاب") { open(make("qawaid")) }))
            "tafsir_list" -> {
                msg?.text = "تفسير ابن كثير لكل سور القرآن. اضغط على السورة."
                val all = (1..114).map { n -> n to QuranDb.SURA_NAMES[n - 1] }
                fun show(q: String) {
                    val nq = LibraryLogic.norm(q)
                    val rows = mutableListOf(LibRow(1, LibNote.TAFSIR))
                    all.filter { nq.isBlank() || SearchText.matches(it.second, q) }.forEach { (n, name) ->
                        rows.add(LibRow(2, "$n. سورة $name", com.daftari.app.ArCount.count(QuranDb.SURA_AYAH_COUNTS[n - 1].toLong(), "آية واحدة", "آيتان", "آيات", "آية")) { open(make("tafsir_sura", n)) })
                    }
                    set(rows)
                }
                show(""); watch { show(it) }
            }
            "tafsir_sura" -> {
                msg?.text = "جارٍ التحميل…"
                lifecycleScope.launch {
                    val rows = withContext(Dispatchers.IO) {
                        try {
                            // الملف مش موجود = رسالة صريحة وطريق رجوع، مش صفحة ترخيص فاضية
                            // ٢٥ ديسمبر ٢٠٢٦ — **رسالة عطل بتدّعي إن الملف موجود وهي مش متأكدة.**
                            // المقيس في `sharh8`: `Lib:tafsir_sura` عرض «ملف تفسير السورة موجود
                            // في النسخة لكن ما اتقريش» وهو مش عارف الملف موجود ولا لأ.
                            // بقى بيسأل الأول، ويسجّل اسم الملف المطلوب والنتيجة في اللوج،
                            // وبيفرّق بين «مش في الحزمة» و«موجود وما اتقريش».
                            val assetPath = java.lang.String.format(java.util.Locale.ROOT, "tafsir/ik_%03d.json", a)
                            val present = try {
                                requireContext().assets.open(assetPath).close(); true
                            } catch (e: Throwable) { false }
                            android.util.Log.e("TAFSIR_OPEN", "file=" + assetPath + " sura=" + a + " in_package=" + present)
                            if (!present) {
                                return@withContext TafsirPages.notInPackage { open(make("tafsir_list")) }
                            }
                            val text = try {
                                requireContext().assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                            } catch (e: Throwable) {
                                android.util.Log.e("TAFSIR_OPEN", "file=" + assetPath + " open_failed=" + e.javaClass.simpleName)
                                return@withContext TafsirPages.missing { open(make("tafsir_list")) }
                            }
                            TafsirPages.parse(text)
                        } catch (e: Throwable) { CrashGuard.log(e); null }
                    }
                    if (!isAdded) return@launch
                    if (rows == null) msg?.text = "تعذّر تحميل هذه السورة." else { msg?.text = ""; set(rows) }
                }
            }
            "usul", "qawaid" -> {
                val f = if (mode == "usul") "books/usul.json" else "books/qawaid.json"
                val note = if (mode == "usul") LibNote.USUL else LibNote.QAWAID
                val js = JSONObject(requireContext().assets.open(f).bufferedReader(Charsets.UTF_8).use { it.readText() })
                val rows = mutableListOf(LibRow(1, note))
                // **الملف مفيهوش أبواب.** `books/usul.json` و`qawaid.json` فيهم `title` و`text` بس،
                // فالقارئ كان جدار صفوف جسم بلا عنوان واحد. مفيش أبواب نخترعها — فبنقولها.
                if (!js.has("sections")) rows.add(LibRow(1, "الكتاب متصل بنصه كاملًا، بلا تقسيم إلى أبواب."))
                js.getString("text").split("\n").filter { it.isNotBlank() }.forEach { rows.add(LibRow(4, it)) }
                set(rows)
            }
            "adab" -> {
                msg?.text = "جارٍ التحميل…"
                lifecycleScope.launch {
                    val data = withContext(Dispatchers.IO) { loadAdab() }
                    if (!isAdded) return@launch
                    if (data == null) { msg?.text = "تعذّر تحميل الكتاب."; return@launch }
                    adab = data; msg?.text = ""
                    fun show(q: String) {
                        val nq = LibraryLogic.norm(q)
                        val rows = mutableListOf(LibRow(1, LibNote.ADAB))
                        if (nq.length < 2) {
                            data.forEachIndexed { idx, ch -> rows.add(LibRow(2, ch.first.ifBlank { "(بلا عنوان)" }, com.daftari.app.ArCount.count(ch.second.size.toLong(), "حديث واحد", "حديثان", "أحاديث", "حديثًا")) { open(make("adab_ch", idx)) }) }
                        } else {
                            var cnt = 0
                            loop@ for (ch in data) for (h in ch.second) {
                                if (SearchText.matches(h.second, q)) {
                                    // ٢٤ ديسمبر ٢٠٢٦ — الرقم اتشال زي رفّ الحديث: ترقيم `fawazahmed0` مش مطابق للطبعة المطبوعة،
                                    // و`LibNote.HADITH` نفسه بيقول كده. القاعدة: رقم بلا طبعة = ضوضاء.
                                    rows.add(LibRow(3, "حديث", ch.first)); rows.add(LibRow(4, h.second)); cnt++
                                    if (cnt >= SEARCH_CAP) break@loop
                                }
                            }
                            if (cnt == 0) rows.add(LibRow(1, "لا نتائج"))
                            else if (cnt >= SEARCH_CAP) rows.add(LibRow(1, "عُرضت أول " + SEARCH_CAP + " نتيجة، ضيّق البحث لنتائج أدق."))
                        }
                        set(rows)
                    }
                    show(""); watch { show(it) }
                }
            }
            "adab_ch" -> lifecycleScope.launch {
                val data = withContext(Dispatchers.IO) { loadAdab() }
                if (!isAdded) return@launch
                val ch = data?.getOrNull(a)
                if (ch == null) { msg?.text = "تعذّر فتح الباب."; return@launch }
                val rows = mutableListOf(LibRow(1, ch.first.ifBlank { "(بلا عنوان)" }))
                ch.second.forEach { rows.add(LibRow(3, "حديث")); rows.add(LibRow(4, it.second)) }
                rows.add(LibRow(1, LibNote.ADAB)); set(rows)
            }
        }
    }

    private var cache: List<Pair<String, List<Pair<Int, String>>>>? = null
    private fun loadAdab(): List<Pair<String, List<Pair<Int, String>>>>? {
        adab?.let { return it }
        return try {
            val js = JSONObject(requireContext().assets.open("books/adab.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val chs = js.getJSONArray("chapters")
            (0 until chs.length()).map { k ->
                val c = chs.getJSONObject(k); val it = c.getJSONArray("i")
                c.getString("h") to (0 until it.length()).map { j -> it.getJSONArray(j).let { p -> p.getInt(0) to p.getString(1) } }
            }
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    private fun watch(f: (String) -> Unit) {
        search?.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { try { f(s?.toString() ?: "") } catch (e: Throwable) { CrashGuard.log(e) } }
            override fun beforeTextChanged(a: CharSequence?, x: Int, y: Int, z: Int) {}
            override fun onTextChanged(a: CharSequence?, x: Int, y: Int, z: Int) {}
        })
    }

    override fun onDestroyView() { try { mp?.release() } catch (e: Throwable) {}; mp = null; searchJob?.cancel(); rv?.adapter = null; rv = null; msg = null; search = null; super.onDestroyView() }

    /**
     * مفتاح الألوان: سطر واحد مطوي تحت الصفحة، بيتفتح بالضغط.
     * النص بيوصف **اللي `ReaderMark` بتلاقيه فعلًا**: أقواس المصحف `{…}` و`﴿…﴾`، وصيغة الصلاة على النبي.
     * مفيش نوع تالت مخترع — لو `ReaderMark` ما لقطتش حاجة، المفتاح ما بيقولش حاجة عنها.
     */
    private fun legend(ctx: android.content.Context): View {
        val accent = resources.getColor(R.color.accent_text, null)
        val head = TextView(ctx).apply {
            text = com.daftari.app.U.bidi("مفتاح الألوان")
            textSize = 12f; setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, 4, 0, 4); isClickable = true
        }
        val body = TextView(ctx).apply {
            text = com.daftari.app.U.bidi(
                "الملوّن في المتن: الآية بين {…} أو ﴿…﴾، وصيغة الصلاة على النبي ﷺ.\n" +
                "الألوان بتتقرا من علامات المصدر نفسه — مفيش تلوين مخمّن، والنص ما بيتغيّرش."
            )
            textSize = 12f; setTextColor(resources.getColor(R.color.muted, null))
            setLineSpacing(0f, 1.4f); visibility = View.GONE
        }
        head.setOnClickListener { body.visibility = if (body.visibility == View.GONE) View.VISIBLE else View.GONE }
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 0, 4, 6)
            addView(head); addView(body)
        }
    }

    /** تلوين وجوه المتن من علامات المصدر نفسها فقط (ReaderMark). لا تخمين ولا تشكيل مضاف. */
    private fun bodySpanned(t: String, mark: Int): android.text.SpannableString {
        val ss = android.text.SpannableString(t)
        for (r in ReaderMark.marks(t)) {
            if (r.last < t.length) ss.setSpan(android.text.style.ForegroundColorSpan(mark), r.first, r.last + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return ss
    }


    // ───────── شكل المكتبة (أصل ٣٦) ─────────
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — الشاشة زي أصل ٣٦ بالحرف: صفحة كحلية بتدرّج، إطار ذهبي، عنوان
     * في النص وسطر تاريخ تحته، شيبس، خانة بحث حقيقية بتفلتر، وعناوين أقسام كريمي
     * وصفوف كريمي **بلا أي إطار ذهبي**.
     *
     * البحث هنا **بيفلتر فعلًا** — خانة بتكتب ومفيش حاجة بتحصل هي عيب بند ٨ في السجل.
     */
    private fun hubV5(ctx: Context): View {
        val d = resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        val K = com.daftari.app.build.blk5.B5
        val rows = lastRows
        val root = android.widget.FrameLayout(ctx)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF141E35.toInt(), 0xFF0B1223.toInt()))
        val frame = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = K.roundRect(dp(18f).toFloat(), android.graphics.Color.TRANSPARENT, K.GOLD, dp(1f))
            layoutParams = android.widget.FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(dp(6f), dp(6f), dp(6f), dp(6f))
            }
        }
        frame.addView(TextView(ctx).apply {
            text = "المكتبة"; textSize = 26f
            setTextColor(K.CREAM)
            gravity = android.view.Gravity.CENTER
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
            setPadding(0, dp(14f), 0, dp(2f))
        })
        frame.addView(TextView(ctx).apply {
            // U.digits مش بتحوّل كل الصيغ — تحويل صريح للأرقام اللاتينية هنا.
            text = com.daftari.app.blk2.B2.dateLine(ctx).map { ch ->
                if (ch in '0'..'9') ('٠' + (ch - '0')) else ch
            }.joinToString(""); textSize = 13f
            setTextColor(K.CREAM_65)
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, dp(6f))
        })

        // ٢٧ ديسمبر ٢٠٢٦ — **الشيبس في سطر واحد جوه كونتينر بحدود مدوّرة، والمفتوح
        // كحلي #1F3B6F بحد ذهبي** (تصميم ٣٦). الباقي نص عادي بلا خلفية.
        // ٣١ ديسمبر ٢٠٢٦ — **الشيبس كانت مقطوعة عند حرف الشاشة** (المراجعة البصرية):
        // كل شيبس كان `LayoutParams(0, -2, 1f)` أي خُمس العرض بالظبط، و«الأحاديث
        // القدسية» و«قصص الأنبياء» و«إعجاز القرآن» أطول من خُمس ١٠٨٠ ⇒ القصّ عند الحرف.
        // الحل: الشيبس بعرض المحتوى جوه HorizontalScrollView — النص كامل دايمًا،
        // والسطر بيتزحلق لو مش داخل. مفيش تصغير خط (الطلب: النص كامل).
        val chipRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = K.pill(ctx, K.NAVY_FIELD, K.NAVY_LINE)
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
        }
        listOf("الكل", "الأحاديث القدسية", "قصص الأنبياء", "الطب النبوي", "إعجاز القرآن")
            .forEachIndexed { i, label ->
                val on = i == 0
                chipRow.addView(TextView(ctx).apply {
                    text = label
                    // ٣١ ديسمبر ٢٠٢٦ — 11f → 10f: «إعجاز القرآن» كانت بتتقص عند حرف الشاشة
                    // (المراجعة: النص كامل من غير سحب). مع تقليل الحشو من 8dp لـ6dp الخمسة
                    // بيدخلوا في 1080px.
                    textSize = 10f
                    isSingleLine = true
                    maxLines = 1
                    gravity = android.view.Gravity.CENTER
                    setTextColor(if (on) K.CREAM else K.CREAM_65)
                    if (on) typeface = android.graphics.Typeface.DEFAULT_BOLD
                    background = if (on) K.pill(ctx, K.BLUE, K.GOLD) else null
                    setPadding(dp(6f), dp(8f), dp(6f), dp(8f))
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                        leftMargin = dp(3f); rightMargin = dp(3f)
                    }
                })
            }
        frame.addView(android.widget.HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12f); leftMargin = dp(14f); rightMargin = dp(14f)
            }
            addView(chipRow)
        })

        // خانة البحث: النص على اليمين وأيقونة البحث الذهبية على اليمين جنبه (تصميم ٣٦)
        val books = rows.count { it.kind == 2 }
        val field = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = K.pill(ctx, K.NAVY_FIELD, K.NAVY_LINE)
            setPadding(dp(14f), dp(4f), dp(14f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10f); leftMargin = dp(14f); rightMargin = dp(14f)
            }
        }
        field.addView(TextView(ctx).apply {
            text = "⌕"; textSize = 18f
            setTextColor(K.GOLD) // gold-ok: أيقونة بحث ذهبية على حقل كحلي — تصميم ٣٦
            gravity = android.view.Gravity.CENTER
            setPadding(dp(6f), 0, 0, 0)
        })
        val input = EditText(ctx).apply {
            hint = "ابحث في " + U.digits("$books") + " كتابًا"
            setHintTextColor(K.CREAM_65)
            setTextColor(K.CREAM)
            textSize = 14f
            setSingleLine(true)
            gravity = android.view.Gravity.RIGHT
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1f)
        }
        field.addView(input)
        frame.addView(field)

        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false; clipToPadding = false; isFillViewport = true
            setPadding(dp(14f), 0, dp(14f), dp(24f))
            addView(list)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8f) }
        }
        frame.addView(scroll)

        // عنوان قسم + عدّاد على الشمال (تصميم ٣٦: «جاهز للقراءة» · «كتاب واحد»)
        fun header(title: String, count: Int): View = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(4f), dp(12f), dp(4f), dp(4f))
            addView(TextView(ctx).apply {
                text = title; textSize = 14f
                setTextColor(K.CREAM)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                gravity = android.view.Gravity.RIGHT
            })
            addView(TextView(ctx).apply {
                text = when (count) { 0 -> ""; 1 -> "كتاب واحد"; 2 -> "كتابان"; else -> com.daftari.app.ArCount.count(count.toLong(), "كتاب", "كتابان", "كتب", "كتابًا", false) }
                textSize = 12f
                setTextColor(K.CREAM_65)
            })
        }

        fun render(q: String) {
            list.removeAllViews()
            val needle = q.trim()
            // «جاهز للقراءة» — كارت واحد كبير لأول كتاب قابل للفتح (بيانات حقيقية)
            // ٢٧ ديسمبر ٢٠٢٦ — الكارت للكتب بس: «المصادر والتراخيص» و«علاماتي المرجعية» مش كتب.
            val notBooks = setOf("المصادر والتراخيص", "علاماتي المرجعية", "تابع القراءة")
            val booksOnly = rows.filter { it.kind == 2 && it.onClick != null && it.text !in notBooks }
            val ready = booksOnly.firstOrNull()
            if (needle.isEmpty() && ready != null) {
                list.addView(header("جاهز للقراءة", 1))
                list.addView(hubV5ReadyCard(ctx, ready))
            }
            var shown = 0
            for (r in rows) {
                when (r.kind) {
                    3 -> if (needle.isEmpty()) {
                        // عنوان القسم من التصميم: أول قسم = «كتب المكتبة»
                        val title = if (r.text == "الحديث") "كتب المكتبة" else r.text
                        list.addView(header(title, rows.count { it.kind == 2 }))
                    }
                    2 -> {
                        if (needle.isNotEmpty() && !(r.text.contains(needle) || r.sub.contains(needle))) continue
                        list.addView(hubV5Row(ctx, r)); shown++
                    }
                    1 -> if (needle.isEmpty()) list.addView(TextView(ctx).apply {
                        text = U.latin(r.text); textSize = 12f
                        setTextColor(K.CREAM_65)
                        setLineSpacing(0f, 1.5f)
                        setPadding(dp(4f), dp(10f), dp(4f), dp(4f))
                    })
                }
            }
            if (needle.isNotEmpty() && shown == 0) list.addView(TextView(ctx).apply {
                text = "مفيش كتاب بالاسم ده."; textSize = 14f
                setTextColor(K.CREAM_65)
                gravity = android.view.Gravity.CENTER
                setPadding(0, dp(24f), 0, 0)
            })
        }
        render("")
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { render(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        root.addView(frame)
        return root
    }

    /** كارت «جاهز للقراءة» الكبير: أيقونة كحلية · عنوان ووصف · «لم تبدأ بعد» · شريط · زرار. */
    private fun hubV5ReadyCard(ctx: Context, r: LibRow): View {
        val d = resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        val K = com.daftari.app.build.blk5.B5
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = K.roundRect(dp(16f).toFloat(), K.CREAM)
            // ٢٧ ديسمبر ٢٠٢٦ — **الكارت اتضغط لمقاس أصل ٣٦ (٧٣dp).** كان ٢٢٧px في
            // لقطة e32f242 والأصل ١٤٧px: بادنج ١٠→٨dp · أيقونة ٤٤→٤٠dp · سطر «لم تبدأ
            // بعد» دخل تحت العنوان بدل سطر لوحده · الشريط والزرار في سطر واحد.
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10f) }
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                addView(K.iconCircle(ctx, K.ICON_BOOK, 40, true).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f))
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPaddingRelative(dp(10f), 0, dp(6f), 0)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(K.rowTitle(ctx, U.latin(r.text)))
                    addView(TextView(ctx).apply {
                        text = if (r.sub.isNotBlank()) U.latin(r.sub) + " · لم تبدأ بعد" else "لم تبدأ بعد"
                        textSize = 12f
                        setTextColor(K.MUTED_ON_CREAM)
                        setPadding(0, dp(2f), 0, 0)
                    })
                })
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(8f), 0, 0)
                addView(TextView(ctx).apply {
                    text = "ابدأ القراءة ‹"
                    textSize = 13f
                    setTextColor(K.CREAM)
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = android.view.Gravity.CENTER
                    background = K.pill(ctx, K.BLUE)
                    setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10f) }
                    isClickable = true
                    setOnClickListener { try { r.onClick?.invoke() } catch (e: Throwable) { CrashGuard.log(e) } }
                })
                addView(TextView(ctx).apply {
                    text = U.digits("0") + "%"; textSize = 11f
                    setTextColor(K.NAVY)
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setPadding(0, 0, dp(6f), 0)
                })
                addView(android.view.View(ctx).apply {
                    background = K.roundRect(dp(3f).toFloat(), K.CREAM_LINE)
                    layoutParams = LinearLayout.LayoutParams(0, dp(6f), 1f)
                })
            })
        }
    }

    /** صف كريمي زي أصل ٣٦: أيقونة في دايرة بحد ذهبي على اليمين · عنوان ووصف · شيفرون ‹ على الشمال. */
    private fun hubV5Row(ctx: Context, r: LibRow): View {
        val d = resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        val K = com.daftari.app.build.blk5.B5
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = K.roundRect(dp(14f).toFloat(), K.CREAM)
            // ٢٧ ديسمبر ٢٠٢٦ — مقاس أصل ٣٦: ارتفاع الصف ٧٣٫٥dp والفجوة ١٧٫٥dp.
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10f) }
            addView(K.iconCircle(ctx, K.ICON_BOOK, 40, false).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f))
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(dp(12f), 0, dp(8f), 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(K.rowTitle(ctx, U.latin(r.text)))
                if (r.sub.isNotBlank()) addView(K.rowSub(ctx, U.latin(r.sub)))
            })
            addView(TextView(ctx).apply {
                text = "‹"; textSize = 18f
                setTextColor(K.MUTED_ON_CREAM)
                textDirection = View.TEXT_DIRECTION_LTR
                gravity = android.view.Gravity.CENTER
            })
            if (r.onClick != null) {
                isClickable = true
                setOnClickListener { try { r.onClick.invoke() } catch (e: Throwable) { CrashGuard.log(e) } }
            }
        }
    }

    private inner class RowsAdapter(val rows: List<LibRow>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private val quranBrace by lazy { Regex("\\{[^}]*\\}") }
        override fun getItemCount() = rows.size
        override fun getItemViewType(p: Int) = rows[p].kind
        override fun onCreateViewHolder(parent: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val ctx: Context = parent.context
            if (t == 5) return object : RecyclerView.ViewHolder(OrnamentView(ctx).apply { layoutParams = RecyclerView.LayoutParams(-1, -2) }) {}
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; layoutParams = RecyclerView.LayoutParams(-1, -2)
                setPadding((16*resources.displayMetrics.density).toInt(), (10*resources.displayMetrics.density).toInt(), (16*resources.displayMetrics.density).toInt(), (10*resources.displayMetrics.density).toInt())
                if (t == 2) { background = resources.getDrawable(if (scopedHub) R.drawable.bg_scoped_hub_card else R.drawable.bg_card, null); (layoutParams as RecyclerView.LayoutParams).topMargin = (10*resources.displayMetrics.density).toInt(); isClickable = true; elevation = 2 * resources.displayMetrics.density }
            }
            val tv = TextView(ctx).apply { setLineSpacing(0f, if (t == 4) 1.6f else 1.15f) }
            val sub = TextView(ctx).apply { textSize = 12f; setTextColor(resources.getColor(if (scopedHub) R.color.scoped_secondary_on_surface else R.color.muted, null)) }
            box.addView(tv); box.addView(sub)
            return object : RecyclerView.ViewHolder(box) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, p: Int) {
            val r = rows[p]
            if (r.kind == 5) return
            val box = h.itemView as LinearLayout
            val tv = box.getChildAt(0) as TextView
            val res = resources
            // ٢٤ ديسمبر ٢٠٢٦ — **الأرقام الهندية الجاية من المحتوى.** نص الصفوف بييجي
            // من الكتب والفتاوى، وفيه «الآية ١١٩» و«حديث ٥٤٧١». القاعدة 1234 بس،
            // والتحويل هنا (نقطة عرض واحدة) مش في كل شاشة. المصحف والهجري مستثنيين
            // جوه `U.latin` نفسها.
            val shownText = com.daftari.app.U.latin(r.text)
            val shownSub = com.daftari.app.U.latin(r.sub)
            when (r.kind) {
                1 -> { tv.textSize = 11f; tv.setTextColor(res.getColor(if (scopedHub) R.color.scoped_secondary_on_surface else R.color.muted, null)) }
                2 -> { tv.textSize = 16f; tv.setTextColor(res.getColor(if (scopedHub) R.color.scoped_ink_on_surface else R.color.heading, null)); tv.setTypeface(tv.typeface, android.graphics.Typeface.BOLD) }
                3 -> { tv.textSize = bodySize + 2f; tv.setTextColor(res.getColor(R.color.accent_text, null)); try { tv.typeface = res.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
                else -> { tv.textSize = bodySize; tv.setTextColor(res.getColor(R.color.ink, null)); try { tv.typeface = res.getFont(R.font.amiri) } catch (e: Throwable) {}; tv.setTextIsSelectable(true) }
            }
            if (r.kind == 4 && ReaderMark.hasMarks(shownText)) {
                tv.text = bodySpanned(shownText, res.getColor(R.color.accent_text, null))
            } else if (r.color != null && shownText.length > 2) {
                val ss = android.text.SpannableString(shownText); ss.setSpan(android.text.style.ForegroundColorSpan(r.color), 0, 2, 0)
                ss.setSpan(android.text.style.ForegroundColorSpan(res.getColor(R.color.accent_text, null)), 2, shownText.length, 0); tv.text = ss
            } else tv.text = com.daftari.app.U.bidi(shownText)
            val sub = box.getChildAt(1) as TextView
            sub.text = com.daftari.app.U.bidi(shownSub); sub.visibility = if (r.sub.isBlank()) View.GONE else View.VISIBLE
            box.setOnClickListener(if (r.onClick != null) View.OnClickListener { try { r.onClick.invoke() } catch (e: Throwable) { CrashGuard.log(e) } } else null)
            box.isClickable = r.onClick != null
        }
    }
}

