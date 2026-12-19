# Daftari — Android (كود فقط)

**الريبو ده فيه الكود بس.** المحتوى (نص المصحف · التفاسير · كتب الحديث والمكتبة · صور الصفحات · الخطوط)
موجود في ريبو **خاص** اسمه `daftari-data`، والبناء في GitHub Actions بيسحبه في `app/src/main/assets/`
قبل gradle بمفتاح قراءة فقط مخزّن كـsecret.

لو استنسخت الريبو للشغل المحلي، محتاج المحتوى في `app/src/main/assets/` من مصدره الخاص، وإلا التطبيق
هيتبني بأصول ناقصة.

## البناء في CI — على الريبو العام، مش على الخاص

**كل البناء بيشتغل هنا: `adham-daftari/daftari-android-pub` (عام، Actions مجاني وغير محدود).**

الريبو الخاص `adham-daftari/daftari-android` **واقف من ١٩ ديسمبر ٢٠٢٦ ١٥:٣٣Z**: كل رناته `failure`
بـ`steps=0`، ورسالة GitHub عليها:
«The job was not started because recent account payments have failed or your spending limit needs to be increased.»
(دقائق الحساب على الريبو الخاص خلصت).

يعني: لو شفت رن فاشل بـ`steps=0` ورسالة فلوس — انت بتبص على الريبو الغلط. الرن الصح هو اللي هنا،
وبيجلب محتوى `daftari-data` بنفس مفتاح القراءة في الخطوة `Fetch content (private daftari-data)`.

**إثبات الشكل اللي بيفرّق:** الرن الناجح بيقول `steps` أكبر من صفر (٢٣ خطوة في `build` · ١٠ في `smoke`)
و`started_at` فيه وقت حقيقي، وبيطلع أرتيفاكتس بأحجام وتواريخ. الجوب اللي مابدأش مابيطلعش حاجة من دول.
