# tools/verify — فحص وحدة المزامنة بدون جرّادِل

```
./tools/verify/run-sync.sh                 # يشغّل كل مجموعة الشجرة دي تقدر تشغّلها
./tools/verify/run-sync.sh --regen-table   # يجدّد expected-sync-table.md من SyncPolicy
```

بيترجم حزمة `com.daftari.sync` النقية بـ`kotlinc` ويشغّلها على JVM عادي. مفيش Gradle، مفيش
Android، مفيش جهاز، مفيش أي نداء شبكة. **مفيش أي ملف من بره الشجرة:** كل مصدر بيتاخد من
`app/src/main/java/com/daftari/sync/`، ومفيش مجلد `pending/`.

## الخرج

```
GROUP merge-rule pass=38 fail=0
GROUP sync-table pass=19 fail=0
...
GROUP ui-strings SKIP (not in this tree: SyncUi.kt)
RESULT pass=N fail=M skip=K
```

`RESULT` الأخير بيجمع كل المجموعات. الخروج بكود غير صفري لو `fail` أكبر من صفر. الـ`SKIP`
مش فشل: معناه إن المجموعة محتاجة ملف مش موجود في الشجرة دي، وبيتكتب اسمها واسم الملف الناقص.

## المجموعات

| المجموعة | ملف التست | محتاجة من الشجرة (غير النواة) | بتغطي |
| --- | --- | --- | --- |
| `merge-rule` | `sync/MergeRuleTest.kt` | — | قاعدة التعارض: دمج على مستوى الحقل، ساعة منطقية مركّبة، الحذف بيكسب التعديل غير المرئي، عدّادات لكل جهاز بتتجمع، استقلال الترتيب، التكرار بلا أثر |
| `sync-table` | `sync/SyncTableTest.kt` | — | إيه اللي بيتزامن / محلي / مش بيتزامن، مطابقة الجدول المنشور للكود، ومنع الأرقام الهندية المكتوبة بالإيد |
| `import-legacy` | `sync/ImportLegacyTest.kt` | — | استيراد ملف نسخة احتياطية (دمج مش استبدال)، ترقية v1، الخريطة المحلية، الحمولة المشفّرة، حالة الدخول |
| `first-sync-restore` | `sync/FirstSyncRestoreTest.kt` | `RemoteWrite.kt` | أول مزامنة لحساب جديد، والاسترجاع بعد اختفاء ملف |
| `remote-write` | `sync/RemoteWriteTest.kt` | `RemoteWrite.kt` | معنى كل رد HTTP، وإمتى يُسمح بإعادة الإنشاء |
| `ui-strings` | `sync/UiStringsTest.kt` | `SyncUi.kt` `Trash.kt` `Compactor.kt` | نصوص شاشة المزامنة: الأرقام عبر فورماتور التطبيق، وكل فشل ليه نص عربي |
| `trash-compaction` | `sync/TrashCompactionTest.kt` | `Trash.kt` `Compactor.kt` `Restore.kt` `SyncUi.kt` | المهملات المحلية (مش مهملات Drive) وضغط سجل العمليات |

`sync/Harness.kt` فيه العدّاد والدوال المشتركة. `sync/FakeRemote.kt` بعيد مزيّف للمجموعتين اللي
بيحتاجوه. كل مجموعة ليها `main` لوحدها، فمجموعة بتفشل ما بتوقفش الباقي.

## النواة النقية (بتترجم مرة واحدة وبتتشارك)

`Hlc.kt` · `HlcClock.kt` · `Op.kt` · `SyncWriter.kt` · `MergeEngine.kt` · `Snapshot.kt` ·
`Json.kt` · `SyncPolicy.kt` · `ImportMerge.kt` · `LegacyV1.kt` · `LocalMapping.kt` ·
`Auth.kt` · `Payload.kt`

## مستبعد بالاسم

- `TableGen.kt` — ليه `main` بتاعه، بيتستخدم في `--regen-table` بس.
- `sync/android/*.kt` (DriveClient · TokenStore · OAuthBrowser · OAuthRedirectActivity ·
  SyncConfig · SyncFacade · SyncScheduler · SyncStore · OpStore · Http) — كلها محتاجة أندرويد.
- `SyncUi.kt` **لو نسخة الشجرة بتشاور على `com.daftari.app`** — دي شاشة، وطبيعي تحتاج أندرويد.
  السكربت بيعمل فحص واحد لكلاسّات الباتش قبل ما يشغّل أي مجموعة، وأي كلاس مش نقي JVM بيتسمّى
  والمجموعة اللي بتستخدمه بتتخطى: `GROUP ui-strings SKIP (needs a class that is not pure JVM: SyncUi.kt)`.
  **الـ`fail` بيبقى للحاجة اللي المفروض تشتغل وفشلت بس.**

## الجدول المنشور

`expected-sync-table.md` **مش بيتشحن مع الهارنس**: بيتولّد من `SyncPolicy` بتاعة الشجرة نفسها:

```
./tools/verify/run-sync.sh --regen-table
```

الفحص بيقارن `docs/02-what-syncs.md` لو موجود في الشجرة، وإلا `expected-sync-table.md`، وإلا
بيتخطى بسطر `SKIP`. **الجولدن لازم يتولّد من الشجرة اللي بتشتغل عليها** — مفيش نسخة جاهزة
من شجرة تانية، لأن الجداول بتختلف. ولما يتعمل `docs/02-what-syncs.md`، يتولّد من نفس الأمر
مش يتكتب بإيد، وإلا يبقى عندنا مصدرين للحقيقة.

## متغيرات

`KC=/path/to/kotlinc` لتحديد المترجم (افتراضي: `kotlinc` من الـPATH، وإلا نسخة 1.8.22 المعروفة).
`OUT=/tmp/...` لمكان البناء.
