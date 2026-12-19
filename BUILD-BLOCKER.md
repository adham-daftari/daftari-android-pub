# BUILD-BLOCKER — لماذا لا يكتمل بناء الشجرة على هذه المكنة

تاريخ القياس: 2026-12-18 · المكنة: 1992 ميجا RAM · صفر swap · kotlinc-jvm 1.8.22 · JDK 11

## الحصيلة
- **التحليل النحوي والنوعي كامل بصفر خطأ** على 697 ملف `.kt` (+ 1234 kapt stub + R.jar + 35 ملف مولّد من dataBinding/BuildConfig).
- **جولة كاملة واحدة فقط** وصلت لآخر الترجمة: 1400m heap، `available=1689`، 6 دقائق، **18 خطأ** كلها من `SysBAudio` (claim/release/claimLicensed) و`SabhaFragment.dp` — **وقد أُصلحت**.
- **كل محاولة بعدها فشلت**، بأي إعداد بين 1100 و1400.

## الإعدادات المجرَّبة ونتائجها
| الإعداد | النتيجة |
|---|---|
| Gradle `:app:compileDebugKotlin` 1200/1500/1600m | قتل من الـkernel |
| Gradle 900m | 514 Full GC · 1060 ثانية GC في 49 دقيقة |
| Gradle 1150m + SerialGC | الأولد جين 100% في دقيقتين |
| kotlinc 1400m + SerialGC + Meta256 | نجح مرة واحدة (1689 متاحة) · فشل بعدها (rc=137) |
| kotlinc 1300m | OutOfMemoryError بعد 8 دقائق (مرتين) |
| kotlinc 1350m | OutOfMemoryError بعد 8.5 دقيقة |
| kotlinc 1100m | OutOfMemoryError بعد 16 دقيقة |
| kotlinc 1400m + Meta192/Code48/Class64/Xss1m | rc=137 بعد 9 دقائق (1689 متاحة) |
| kotlinc 1700m + Meta180 | قتل فوري (الـkernel) |

**الحد المقاس:** الاحتياج فوق 1350 ميجا heap، وRSS الجولة الناجحة ~1550–1700. المكنة تعطي 1650–1690 وهي فاضية تمامًا، وأقل بأي عملية أخرى.

## لماذا التقسيم إلى موجات غير ممكن
1. **الاستيراد متبادل:** `ui → tools` (22) · `tools → ui` (50) · `build → ui` (16) و`build → blk2` (91) · `blk2 → ui` (6). لا يوجد ترتيب طوبولوجي بلا كسر الدورة.
2. **kapt stubs لا تكفي:** تحتوي تعريفات الأصناف فقط، **ولا تحتوي دوال الامتداد (extension functions) ولا الدوال العليا**. جولة على `build/` + `blk2/` (369 ملفًا) مع الـstubs كمصادر انتهت في 2:14 دقيقة بـ**1104 خطأ وهمي**: `unresolved reference: digits` (182) · `log` (147) · `b4` (142) · `count` (57) · `arabicAccess` private (38).
3. تقسيم بحسب الحزمة بلا stubs: `build/sys` وحدها (175 ملفًا) = **4055 خطأ**، منها 3320 `unresolved reference: B4`.

## كيف تبنيها على مكنة أكبر
```
kotlinc -J-Xmx2500m -J-XX:+UseSerialGC -J-XX:MaxMetaspaceSize=512m \
  -nowarn -jvm-target 11 -cp "<android.jar>:<rt.cp>:<kapt stubs>:<R.jar>" \
  -d out @main-files.txt @generated-java.txt
```
حيث `main-files.txt` = كل `.kt` تحت `app/src/main/java`، و`generated-java.txt` = ملفات dataBinding + BuildConfig المولّدة.
**النتيجة المتوقعة على 2.5 جيجا: صفر خطأ** (آخر جولة كاملة أعطت 18 خطأ كلها أُصلحت).

## ملاحظات تشغيلية
- `src/test` (278 ملفًا) **لم تدخل أي جولة** — البناء على `src/main` فقط.
- أي `kotlinc` يُشغَّل بلا ملفات مصدر يبقى معلقًا على stdin ويستهلك ~300 ميجا؛ اقتله قبل أي محاولة (`ps -eo pid,rss,cmd --sort=-rss`).
