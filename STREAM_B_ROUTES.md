# STREAM_B_ROUTES — اللي محتاج سطر برّه ملفاتي

كل حاجة هنا **مش في نطاقي** (ملفات مشتركة أو شاشات مسار تاني). مكتوبة عشان تتوصل من
غير ما حد يعدّل ملف حد.

## ١) بوابة الفحص في البناء (محتاج سطرين في `app/build.gradle`)

`tools/verify/stream_b_quran_gate.py` شغالة لوحدها:

```
python3 tools/verify/stream_b_quran_gate.py --base origin/main
```

عشان تبقى جزء من البناء زي باقي البوابات، محتاج في `app/build.gradle` نداء
`verifyRun("stream_b_quran_gate.py", [...])` مع باقي `verifyRun`. مش عملته لأن
`app/build.gradle` ملف مشترك.

## ٢) ITM-0437 «ضبط التكرار» → محرّك الصوت

الخطة الكاملة محسوبة ومربوطة بجدول في شاشتها:

```kotlin
val cfg = Qa437Plan.Cfg(rep = ..., silence = ..., seg = ..., ladder = ...)
val steps = Qa437Plan.plan(from, to, cfg)   // PLAY/SILENCE بالترتيب
```

عشان التشغيل يمشي عليها فعلًا، محرّك التلاوة (`quran/PlayerFragment.kt`) يحتاج يقرا
`Qa437.cfg(requireContext())` ويعمل `Qa437Plan.plan(...)` بدل تكراره حلقة واحدة.
مش عدّلت `PlayerFragment.kt` — مسار التلاوة مش ملفي.

## ٣) ITM-0482 «محرر توقيت الآيات» → مشغّل التلاوة

المحرر بقى بيكتب ويقرا صيغة `daftari-timing/1`:

```kotlin
Qa482Timing.export(file, marks)   // نص الملف
Qa482Timing.parse(text)           // null = مش بصيغتنا
Qa482Timing.spans(marks, totalMs) // مدة كل آية
```

عشان المشغّل ينط للآية اللي المستخدم وقّت لها، محتاج في `PlayerFragment.kt`:
`Qa482.marksOf(ctx, fileName)` ثم `Qa482Timing.spans(...)` واستخدام `fromMs` في
`seekTo`. مش عملته لنفس السبب.

## ٤) ITM-0580 «تابع من حيث توقفت» → الرئيسية (اختياري)

الشاشة بقت بتفتح قارئ السورة على الآية فعلًا (`SuraReaderFragment.new(sura, ayah)`).
اللي ناقص: **صف في الرئيسية** يستخدم نفس النداء عشان المستخدم يشوفه أول ما يفتح
التطبيق. الرئيسية ملف مشترك — لو عايزه، السطر جاهز:

```kotlin
val p = Prefs(ctx)
val t = Qa580Nav.target(p.lastReadSura, p.lastReadAyah) { s -> QuranDb.SURA_AYAH_COUNTS.getOrNull(s - 1) ?: 0 }
if (t != null) open(SuraReaderFragment.new(t.sura, t.ayah))
```

## ٥) المسارات

البنود التلاتة مسجّلة في `Routes.kt` من قبل ومش محتاجة تعديل:
`QItm0580` · `QItm0482` · `QItm0437`. البوابة B6 بتتأكد إنهم لسه موجودين.
