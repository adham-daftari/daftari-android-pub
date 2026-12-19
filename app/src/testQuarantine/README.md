# حجر صحي لاختبارات الوحدة — ١٩ ديسمبر ٢٠٢٦

## ليه

`app:compileDebugUnitTestKotlin` كان بيفشل بـ **124 خطأ** في **21 ملف**، وده معناه إن **مفيش اختبار وحدة واحد اشتغل في الـCI قبل كده**. الملفات دي بتستدعي دوال وأصناف مش موجودة أصلًا، فمجموعة الاختبارات مابتترجمش مع الكود الحالي.

الملفات دي ات**نقلت** مش اتمسحت ومش اتصلحت. الحجر بيخلي `testDebugUnitTest` يترجم ويشتغل فعلًا، وبيمنع إحساس تغطية مش موجودة.

**الصلاح بعد ٢٦ ديسمبر ٢٠٢٦.**

## الملفات وأسبابها

| الملف | أول أخطاء |
|---|---|
| `sysb/SysBStatesTest.kt` | نسخة مكررة بالاسم من `build/sys/SysBStatesTest.kt` — `Redeclaration: SysBStatesTest` |
| `AdhkarStoreTest.kt` | `Unresolved reference: repeatOf` (سطر 58) |
| `AlarmGuardTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 39) |
| `ArabicGuardTest.kt` | `Unresolved reference: text` (سطر 3) · `Unresolved reference: ArabicGuard` (سطر 22) |
| `BackupStagingTest.kt` | `Unresolved reference: verifyStaged` (سطر 44) |
| `BackupZipTest.kt` | `Unresolved reference: recordingsDir` (سطر 51) · `Overload resolution ambiguity:` (سطر 53) |
| `BundledSoundsTest.kt` | `Unresolved reference: OPENDUA` (سطر 41) |
| `CardsShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `ColorsShot331Test.kt` | `Unresolved reference: nav_more` (سطر 27) |
| `Data35Test.kt` | `Unresolved reference: OPENDUA` (سطر 27) · `Unresolved reference: CREDIT_LINE` (سطر 57) |
| `Data36Test.kt` | `Only safe (?.) or non-null asserted (!!.) calls are allowed on a nullable receiver of type WhatNow.Out?` (سطر 166) · `Unresolved reference: put` (سطر 195) |
| `DigitsGuardTest.kt` | `Unresolved reference: assertFalse` (سطر 107) |
| `IllusShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `ItemsBatch14Test.kt` | `Unresolved reference: text` (سطر 8) · `Unresolved reference: ArabicGuard` (سطر 92) |
| `ItemsBatch6Test.kt` | `Unresolved reference: text` (سطر 72) · `Unresolved reference: it` (سطر 72) |
| `MedReminderTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 54) |
| `MoneyTotalsTest.kt` | `Unresolved reference: yearlyFactor` (سطر 3) · `Unresolved reference: thirdsOf` (سطر 4) |
| `MoreShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `PageMapHeaderTest.kt` | `Unresolved reference: headerJuz` (سطر 29) |
| `SeasonsTest.kt` | `Unresolved reference: accent` (سطر 32) · `Overload resolution ambiguity:` (سطر 37) |
| `ToolsSchedulerRemindersTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 35) |
| `VerseTrackerTest.kt` | `Unresolved reference: VerseTracker` (سطر 6) · `Unresolved reference: it` (سطر 80) |

## إزاي ترجّع ملف

`git mv app/src/testQuarantine/java/com/daftari/app/<file>.kt app/src/test/java/com/daftari/app/<file>.kt` بعد ما تتأكد إنه بيترجم، وشيل سطره من الجدول.
