# QURAN-03 — مواصفة التوصيل (للباني)

**اللي أنا عملته (متوصّل جاهز، متحقق بتست):** `build/quran/StreamBQ003Select.kt` — القرار كله:
إحداثي → كلمة → آية → نص الآية، وتحديد من كلمة لكلمة في أي اتجاه.

```kotlin
Qa003Select.wordAt(x, widths, totalWidth)            // -1 = فراغ
Qa003Select.ayaAt(pageAyahs, line, index)            // null = علامة/زخرفة
Qa003Select.ayaText(pageWords, pageAyahs, aya)       // نص الآية كامل
Qa003Select.selection(pageWords, pageAyahs, from, to)// تحديد بأي اتجاه
Qa003Select.ref(sura, aya)                           // "112:2"
```

**اللي ناقص (في ملفات المصحف — ملفات الباني):**

## أ) `quran/MushafLineView.kt` (~١٥–٢٠ سطر)

تخزين عرض كل كلمة أثناء الرسم، وتعريض `wordAt`:

```kotlin
private var wordWidths: FloatArray = FloatArray(0)
private var lineWidth: Float = 0f

fun wordAt(x: Float): Int = Qa003Select.wordAt(x, wordWidths, lineWidth)

// جوه onDraw، بعد ما drawn و start و gap اتحسبوا وقبل حلقة الرسم:
lineWidth = avail
wordWidths = FloatArray(drawn.size) { paint.measureText(drawn[it]) }
```

مهم: `drawn` هي الكلمات **بعد** الكشيدة/الشد، فالعرض بيتقاس عليها هي، مش على `words` الأصلية.

## ب) `quran/MushafFragment.kt` (~٣٠–٤٠ سطر)

عند بناء السطر في `bindPage` (حيث `lv.setLine(l, ...)`):

```kotlin
lv.setOnLongClickListener { v ->
    val idx = lv.wordAt(v.x)
    val aya = Qa003Select.ayaAt(pageAyahs, lineIndex, idx) ?: return@setOnLongClickListener false
    val text = Qa003Select.ayaText(pageWords, pageAyahs, aya)
    if (text.isBlank()) return@setOnLongClickListener false
    Q3Quote.save(requireContext(), text, sura, aya, "")
    android.widget.Toast.makeText(requireContext(),
        "اتحفظ اقتباس · " + Qa003Select.ref(sura, aya), android.widget.Toast.LENGTH_SHORT).show()
    true
}
```

**اللي محتاجه من الملف نفسه:** `pageWords` و`pageAyahs` كـ`List<List<String>>` و`List<List<Int>>`
لنفس الصفحة، و`sura` (رقم السورة للصفحة). بيانات الأرقام موجودة أصلًا (الرأس بيستخدم
`AyahMarkers.surahOfWord` و`ayahStarts`)، فالمطلوب تمريرها للسطر بدل حسابها جوّه الرسم.

## ج) الخطة ب — `quran/QpcPageScreen.kt` (~١٠–١٥ سطر)

`wordAt(x, y)` جاهزة هناك و`QpcWord(line, index, x0, x1, y0, y1)`. الناقص حقل واحد:
**رقم الآية جوه `QpcWord`** (بيتحسب أصلًا وقت بناء الكلمات). بعدها:

```kotlin
setOnLongClickListener { v ->
    val w = wordAt(v.x, v.y) ?: return@setOnLongClickListener false
    val text = Qa003Select.ayaText(pageWords, pageAyahs, w.aya)
    if (text.isBlank()) return@setOnLongClickListener false
    Q3Quote.save(context, text, sura, w.aya, "")
    true
}
```

## د) التحقق

- **التستات بتاعتي:** ٩ تستات على القرار (`StreamBQuranTest5`)، كلها بتعدّي على الـJVM.
- **سلوك اللمس:** **مش متحقق غير بلقطة**: صفحة مصحف → ضغط مطوّل على كلمة → اقتباس محفوظ
  في «الاقتباسات» (`Quran03`) بنصه ومرجعه. اللقطة دي بتاعة الباني.
- **حالة البند:** «الكود جاهز ومربوط في الشجرة» **مش** «متحقق» لحد ما اللقطة تيجي.
