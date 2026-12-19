# حزم الأصوات (sound packs)

١٩ ديسمبر ٢٠٢٦ — الفهرس اللي التطبيق بيقراه ليعرف إيه الأصوات المتاحة للتنزيل.
المسار اللي التطبيق بيقراه: `https://raw.githubusercontent.com/adham-daftari/daftari-android-pub/main/sound-packs/index.json`
(الثابت في `SoundPacks.INDEX_URL`، و`tools/verify/sound_packs_check.py` بيتأكد إن الاتنين ما اختلفوش).

## ليه هنا ومش في `daftari-data`

الريبو ده عام، والـraw بيخدم من غير توكن. `daftari-data` خاص، والتطبيق مش شايل توكن ومش هشيل.
و`app/src/main/assets` ممنوع: البناء بيمسحه ويحط محتوى ريبو البيانات مكانه.

## شكل الحزمة

```json
{
  "id": "adhan-makkah-1",
  "name": "أذان — اسم مختصر",
  "reciter": "اسم المؤذن أو الرافع",
  "category": "adhan | iqama | adhkar | jumuah | fast | salawat",
  "bytes": 1234567,
  "sha256": "64 hex chars",
  "url": "https://github.com/adham-daftari/daftari-android-pub/releases/download/<tag>/<file>",
  "audio": "audio.m4a",
  "licence": "CC BY 4.0",
  "licenceUrl": "https://...",
  "source": "https://..."
}
```

قواعد إجبارية (الفهرس كله بيترفض لو واحدة اختلّت):

- `licence` و`source` مش فاضيين. تسجيل مجهول الترخيص **مايتنشرش**.
- `sha256` ٦٤ خانة سداسية، و`bytes` مطابق للملف الفعلي.
- `url` بيبدأ بـ`https://`، والحجم تحت ٤٠ ميجا.

## التثبيت عند المستخدم

تنزيل لـ`.part` ← مطابقة `sha256` ← نقل ← ملف `.ok` فيه البصمة والحجم.
ملف بلا `.ok` بيتعامل معاه كأنه مش موجود، والتشغيل بيرجع للخطوة اللي بعدها في السلسلة
(ملف المستخدم ← حزمة النوع ← المضمّن ← صوت الإشعار) ويسجّل السبب في `DAFTARI_SOUNDPACK`.

## الفحص

```bash
python3 tools/verify/sound_packs_check.py --root .
```

بيتحقق من شكل الفهرس، ومن إن كل حزمة مذكورة لها ملف محلي في `sound-packs/files/<id>/<audio>`
بصمة مطابقة، ومن إن `INDEX_URL` في الكود بيشاور على نفس المسار ده.
