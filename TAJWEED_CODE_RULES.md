# قواعد التجويد في الكود — الاسم واللون والمصدر

مولّد من الشجرة نفسها (`TajweedStore.kt` · `AppColors.kt` · `BookReaderFragment.kt`) — مش مكتوب بالإيد.

## الحكم الأول: مفيش «١٦» في الكود

**فيه مجموعتين منفصلتين، ومش بيتقاطعوا:**

| المجموعة | العدد | فين | مين بيستخدمها |
|---|---|---|---|
| قواعد التجويد | **١٧ قاعدة** على **٩ ألوان** | `TajweedStore.RULES` (TajweedStore.kt:18) | شاشة المصحف |
| أنواع النص في قارئ الكتب | **٣ أنواع** | `TextKinds.Kind` (TextKinds.kt:22) | قارئ الكتب |

**يعني «تلوين التجويد في قارئ الكتب» مش ١٦ قاعدة — هو ٣ أنواع** (`AYAH` · `HADITH` · `MATN`):

| النوع | اللون | المصدر |
|---|---|---|
| `AYAH` | `#0B5D3B` | colors.xml:38 · BookReaderFragment.kt:510 |
| `HADITH` | `#1B3A6B` | colors.xml:39 · BookReaderFragment.kt:511 |
| `MATN` | `ink` | BookReaderFragment.kt:512 |
| `reader_prophet` | `#7A4B00` | colors.xml:40 — معرّف ومش مستخدم في القارئ |

## الـ١٧ قاعدة (شاشة المصحف)

| # | المفتاح | الاسم في الكود | الثابت | اللون | المصدر |
|---|---|---|---|---|---|
| 1 | `h` | همزة الوصل | `c_tj_silent` | `#5E6573` | TajweedStore.kt:19 · AppColors.kt:23 |
| 2 | `s` | حرف ساكن (لا ينطق) | `c_tj_silent` | `#5E6573` | TajweedStore.kt:20 · AppColors.kt:23 |
| 3 | `l` | اللام الشمسية | `c_tj_silent` | `#5E6573` | TajweedStore.kt:21 · AppColors.kt:23 |
| 4 | `n` | مد طبيعي (حركتان) | `c_tj_madd` | `#3A5FD9` | TajweedStore.kt:22 · AppColors.kt:15 |
| 5 | `p` | مد جائز (2/4/6) | `c_tj_madd` | `#3A5FD9` | TajweedStore.kt:23 · AppColors.kt:15 |
| 6 | `m` | مد لازم (6 حركات) | `c_tj_madd` | `#3A5FD9` | TajweedStore.kt:24 · AppColors.kt:15 |
| 7 | `q` | قلقلة | `c_tj_qalaqah` | `#C11C13` | TajweedStore.kt:25 · AppColors.kt:16 |
| 8 | `o` | مد واجب (4-5) | `c_tj_madd` | `#3A5FD9` | TajweedStore.kt:26 · AppColors.kt:15 |
| 9 | `c` | إخفاء شفوي | `c_tj_ikhafaSh` | `#0E6E5C` | TajweedStore.kt:27 · AppColors.kt:18 |
| 10 | `f` | إخفاء | `c_tj_ikhafa` | `#B00097` | TajweedStore.kt:28 · AppColors.kt:17 |
| 11 | `w` | إدغام شفوي | `c_tj_idgham` | `#387200` | TajweedStore.kt:29 · AppColors.kt:19 |
| 12 | `i` | إقلاب | `c_tj_iqlab` | `#0A6E8F` | TajweedStore.kt:30 · AppColors.kt:21 |
| 13 | `a` | إدغام بغنة | `c_tj_idgham` | `#387200` | TajweedStore.kt:31 · AppColors.kt:19 |
| 14 | `u` | إدغام بغير غنة | `c_tj_idgham` | `#387200` | TajweedStore.kt:32 · AppColors.kt:19 |
| 15 | `d` | إدغام متجانسين | `c_tj_idghamMut` | `#6A3FA0` | TajweedStore.kt:33 · AppColors.kt:20 |
| 16 | `b` | إدغام متقاربين | `c_tj_idghamMut` | `#6A3FA0` | TajweedStore.kt:34 · AppColors.kt:20 |
| 17 | `g` | غنة (حركتان) | `c_tj_ghunnah` | `#A85000` | TajweedStore.kt:35 · AppColors.kt:22 |

**٩ ألوان بس:** المدّ الأربعة (`n` `p` `m` `o`) لون واحد `#3A5FD9` · الإدغام الثلاثة (`w` `a` `u`) لون واحد `#387200` · المتجانسين/المتقاربين `#6A3FA0` · همزة الوصل والساكن واللام الشمسية `#5E6573`.

## الفرق اللي سألت عنه

**١) تفخيم/ترقيق مش موجود خالص.** مفيش قاعدة ولا لون للتفخيم ولا للراء ولا للام الجلالة. **١٦٦٣٥ فونيم تفخيم + ٩٦٢٢ راء + ٤٦٩٤ لام جلالة** مالهمش أي مقابل في الكود — مش حكم نادر، ده أكبر جزء من المصحف مالوش لون.

**٢) الغنة لون واحد (`g` = `#A85000`) ومفيش تفريق مشددة/مخفاة.** الفهرس عنده ٦٠٧٢ غنة مشددة لوحدها.

**٣) المد ٤ مفاتيح في الكود وبلون واحد.** الفهرس بيفرّق ٦ أنواع (طبيعي ٤٤٤٨٣ · عارض ٤٥٣٥ · منفصل ٣٢١٧ · متصل ١٩٤٣ · لازم ٢٦٥ · لين ١٦).

**٤) الـ٩ ألوان مش مسجّلة في حارس اللوحة.** `tools/verify/palette_guard.py:88` ⇒ `EXCEPTIONS = {}` — فاضي. الـ٩ ألوان بتعدّي من غير رقابة.

**٥) مفتاح الشاشة مش متولّد من الثوابت** — بيقول «آية أزرق» واللون الحقيقي `#0B5D3B`. القايمة فوق **من الثوابت**، فهي المرجع.
