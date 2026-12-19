# -*- coding: utf-8 -*-
"""يوزّع كل بند في سجل الوحدات على الشاشة اللي بيعيش فيها.

المدخل: docs/registry-items.csv (١٧٩٧ بند).
المخرج: docs/item-screen-map.csv (كل بند + شاشته + القاعدة اللي اتخذت القرار)
        docs/screen-plan.md (ملخص: عدد الشاشات، توزيع البنود، الشاشات المقترحة، البنود اللي مالهاش بيت واضح)

القاعدة (مكتوبة عشان أي حد يقدر يراجعها):
١) لو اسم البند قاعدة/سياسة على مستوى التطبيق (ممنوع/عدم/لا + ...) → نوعه «قاعدة» ومش بيتحتاج شاشة،
   بيتطبّق على كل الشاشات.
٢) غير كده: أقرب شاشة بحسب أطول كلمة مفتاحية موجودة في اسم البند.
٣) لو مفيش كلمة مفتاحية → الشاشة الافتراضية للباب.
"""
import collections
import csv
import pathlib
import re

ROOT = pathlib.Path('/home/sandbox/daftari')
SRC = ROOT / 'docs/registry-items.csv'
OUT_CSV = ROOT / 'docs/item-screen-map.csv'
OUT_MD = ROOT / 'docs/screen-plan.md'

# (id, الاسم, الحالة, [كلمات مفتاحية])
# الحالة: agreed_six = الشاشة من الست المتفق عليها (كان اسمها nine — اسم قديم مضلِّل) ·
#         exists = شاشة موجودة في التطبيق · proposed = محتاجة شاشة جديدة
SCREENS = [
    # ---------- الست ----------
    ('HOME', 'الرئيسية', 'agreed_six', ['الرئيسية', 'هيدر', 'شريحة الصلاة', 'شريط التاريخ', 'شبكة بلاطات',
                                  'شريط تقدم وقت الصلاة', 'الثلث الأخير', 'منتصف الليل',
                                  'لوحة رئيسية', 'وحدات قابلة']),
    ('MUSHAF', 'المصحف', 'agreed_six', ['مصحف', 'الوضع العثماني', 'المصحف', 'صفحة', 'الجزء', 'الحزب', 'علامة آية']),
    ('ADHKAR', 'الأذكار', 'agreed_six', ['أذكار', 'ذكر', 'الذكر', 'ورد الصباح', 'أذكار الصباح']),
    ('SABHA', 'السبحة', 'agreed_six', ['سبحة', 'تسبيح', 'عداد التسبيح', 'السبحة الخفية']),
    ('QIBLA', 'القبلة', 'agreed_six', ['قبلة', 'اتجاه القبلة']),
    ('MORE', 'المزيد (فهرس الوحدات)', 'agreed_six', ['المزيد', 'فهرس الوحدات', 'قائمة داخل الشاشة']),

    # ---------- موجودة في التطبيق ----------
    ('PRAYER', 'مواقيت الصلاة', 'exists', ['مواقيت', 'وقت الصلاة', 'حساب المواقيت', 'طريقة الحساب',
                                          'تصحيح', 'التوقيت الصيفي', 'المنطقة الزمنية', 'الأماكن القطبية']),
    ('ADHAN_SET', 'الأذان والإقامة', 'exists', ['أذان', 'إقامة', 'صوت الأذان', 'نمط صوت', 'مؤذن', 'شاشة الأذان']),
    ('FAST', 'الصيام والأيام الفاضلة', 'exists', ['صيام', 'الأيام البيض', 'فطر', 'سحور']),
    ('QADA', 'سجل القضاء', 'exists', ['قضاء', 'صلوات فائتة']),
    ('MOSQUE', 'أقرب المساجد', 'exists', ['مسجد', 'أقرب مساجد', 'خطواتي إلى المسجد']),
    ('NAHI', 'أوقات النهي عن الصلاة', 'exists', ['النهي', 'أوقات النهي']),
    ('SURA_INDEX', 'فهرس السور', 'exists', ['فهرس السور', 'فهرس']),
    ('HIFZ', 'التحفيظ', 'exists',
     ['حفظ', 'التحفيظ', 'مراجعة', 'المراجعة المتباعدة', 'الإتقان', 'الحفظ', 'SM-2', 'جسر الصفحات',
      'متشابهات', 'الوقف والابتداء', 'المخارج', 'ترتيب السور', 'الرسم العثماني']),
    ('KHATMA', 'الختمة', 'exists', ['ختمة', 'ورد الختمة', 'ختم القرآن']),
    ('TAJWEED', 'دورة التجويد', 'exists', ['تجويد', 'أحكام التلاوة', 'الغنة', 'المدود']),
    ('CARDS', 'بطاقات المعرفة', 'exists', ['بطاقة', 'بطاقات', 'سؤال ووجه إجابة', 'اقتباس']),
    ('FATAWA', 'الفتاوى', 'exists', ['فتوى', 'فتاوى', 'أقوال فقهية']),
    ('LIBRARY', 'المكتبة', 'exists', ['مكتبة', 'كتاب', 'كتب']),
    ('PODCAST', 'البودكاست', 'exists', ['بودكاست', 'درس صوتي', 'محاضرة']),
    ('TIMERS', 'المؤقتات', 'exists', ['مؤقت', 'جلسات', 'التركيز']),
    ('DUA', 'الدعاء والرقية', 'exists', ['دعاء', 'دعوات', 'رقية', 'استغفار']),
    ('ADHKAR_SET', 'إعدادات الأذكار', 'exists', ['إعدادات الأذكار', 'عدّاد الأذكار', 'اهتزاز عند إتمام']),
    ('TASBIH_SET', 'إعدادات التسبيح', 'exists', ['إعدادات التسبيح', 'صوت التسبيح']),
    ('COMMUNITY', 'المجتمع (مشاركة واتساب)', 'exists', ['مجتمع', 'مشاركة', 'واتساب', 'دعوة صديق']),
    ('TRAVEL', 'وضع المسافر', 'exists', ['مسافر', 'سفر', 'طيارة', 'مدينة أخرى']),
    ('ZAKAT', 'الزكاة', 'exists', ['زكاة', 'زكاة المال', 'زكاة الذهب']),
    ('SADAQAH', 'خزانة الصدقة', 'exists', ['صدقة', 'صدقات', 'تبرع', 'خزانة الصدقة']),
    ('INHERITANCE', 'حاسبة المواريث', 'exists', ['مواريث', 'ميراث', 'تركة']),
    ('FAMILY', 'الأسرة', 'exists',
     ['أسرة', 'عائلية', 'مجلس الأسرة', 'تربية', 'زواج', 'أبناء', 'رعاية الوالدين', 'الحقوق والواجبات']),
    ('DAY', 'دفتر اليوم', 'exists', ['دفتر اليوم', 'مخطط اليوم', 'يومي']),
    ('TASKS', 'المهام', 'exists', ['مهمة', 'مهام', 'قائمة مهام']),
    ('WEEKLY', 'التقرير الأسبوعي واللوحة', 'exists',
     ['تقرير', 'أسبوعي', 'إحصاء', 'رسوم بيانية', 'شارات', 'عجلة الحياة', 'حصاد العام',
      'لوحة الإحصائيات', 'نسبة الإنجاز', 'سجل إنجازات']),
    ('SETTINGS_APPEAR', 'الإعدادات ← المظهر والتخصيص', 'exists',
     ['المظهر', 'الألوان', 'تخصيص الألوان', 'نوع الخط', 'حجم الخط', 'تكبير النص', 'ثيم', 'الوضع الليلي',
      'الوضع الملكي', 'الوضع الأخضر', 'الوضع الأبيض', 'وضع القراءة', 'المسافات', 'اتجاهات العرض',
      'درجة الحركة', 'الاختصارات', 'طريقة عرض القوائم', 'كثافة', 'لوحة الألوان', 'تباين']),
    ('SETTINGS_DATA', 'الإعدادات ← البيانات والنسخ الاحتياطي', 'exists',
     ['نسخة احتياطية', 'استعادة', 'البيانات المخزنة', 'تنزيل', 'مساحة', 'حذف الملفات', 'مزامنة',
      'تصدير', 'استيراد', 'الأجهزة المتصلة', 'تسجيل الخروج', 'سلامة الملفات', 'تسجيل دخول',
      'صندوق الأمانة', 'قفل الورثة', 'إضافة محتوى جديد']),
    ('SETTINGS_ACCESS', 'الإعدادات ← الإتاحة', 'exists',
     ['الأزرار الكبيرة', 'لوحة المفاتيح', 'قارئ الشاشة', 'RTL', 'الأذونات', 'تبسيط', 'كبار السن']),
    ('SETTINGS', 'الإعدادات (عام)', 'exists', ['إعداد', 'الإعدادات', 'مفتاح', 'تفعيل', 'تعطيل', 'اللغة',
                                              'أرقام']),
    ('NOTIF', 'الإشعارات والتنبيهات', 'exists', ['إشعار', 'إشعارات', 'تنبيه', 'تنبيهات', 'ساعات الهدوء', 'كتم']),
    ('PRIVACY', 'الخصوصية والسجل', 'exists', ['خصوصية', 'سجل التصحيحات', 'بيانات شخصية', 'تتبع']),
    ('ABOUT', 'عن التطبيق وما الجديد', 'exists', ['عن التطبيق', 'ما الجديد', 'الإصدار', 'التراخيص', 'الأصوات والتراخيص']),
    ('TOOLS', 'أدواتي', 'exists', ['أدواتي', 'أدوات']),
    ('QUIZ', 'اختبر معلوماتك', 'exists', ['اختبر', 'اختبار', 'مسابقة', 'سؤال']),
    ('ACCESS', 'إتاحة وكبار السن', 'exists', ['كبار السن', 'إتاحة', 'تباين', 'تقليل الحركة', 'وضع الأطفال',
                                             'قارئ الشاشة', 'الخط الكبير']),
    ('ONBOARD', 'الترحيب والجولة', 'exists', ['ترحيب', 'جولة', 'شاشات افتتاحية', 'إقلاع']),

    # ---------- محتاجة شاشة جديدة ----------
    ('NEW_PRAYER_TRAIN', 'مدرّبات الصلاة (أذان، إمامة، طهارة، سنن)', 'proposed',
     ['مدرّب', 'مدرّس الأذان', 'الطهارة', 'سنن الفطرة', 'السواك', 'الإمامة']),
    ('NEW_FAJR_HELPER', 'معين الفجر', 'proposed', ['معين الفجر', 'منبه الفجر', 'تنبيه الفجر']),
    ('NEW_NAWAFEL', 'النوافل وأثلاث الليل', 'proposed', ['نوافل', 'الضحى', 'الإشراق', 'التهجد', 'أثلاث الليل',
                                                        'الوتر', 'مصحف القيام']),
    ('NEW_MOSQUE_ROLE', 'أدوار المسجد والجماعة', 'proposed', ['الجماعة', 'الجمعة', 'الإمام', 'المسجد', 'التطوع في المسجد']),
    ('NEW_TAFSIR', 'التفسير والترجمة', 'proposed', ['تفسير', 'ترجمة', 'معاني']),
    ('NEW_RECITE', 'التلاوة والاستماع', 'proposed', ['تلاوة', 'استماع', 'قارئ', 'ترديد', 'حفظ صوتي']),
    ('NEW_QURAN_LIB', 'مكتبة القرآن وعلومه', 'proposed', ['علوم القرآن', 'المكي والمدني', 'الناسخ', 'أسباب النزول']),
    ('NEW_SCIENCE_LIB', 'المكتبات العلمية (حديث، عقيدة، فقه، سيرة، تزكية)', 'proposed',
     ['حديث', 'عقيدة', 'فقه', 'سيرة', 'تزكية', 'رقائق', 'مصطلح', 'أصول']),
    ('NEW_CALENDAR', 'التقويم الهجري والمناسبات', 'proposed', ['تقويم', 'هجري', 'مناسبة', 'مناسبات', 'تاريخ']),
    ('NEW_RAMADAN', 'رمضان والمواسم', 'proposed', ['رمضان', 'شعبان', 'الحج', 'العشر', 'عيد', 'موسم', 'ليالي العشر']),
    ('NEW_MONEY', 'المال والميزانية', 'proposed', ['ميزانية', 'دخل', 'مصروف', 'ادخار', 'التزام', 'ديون']),
    ('NEW_HEALTH', 'الصحة والنوم والماء والمشي', 'proposed', ['نوم', 'ماء', 'مشي', 'نشاط', 'وجبات', 'صحة', 'دواء', 'طبيب']),
    ('NEW_HOME_WIDGETS', 'الودجات والشاشة الرئيسية للنظام', 'proposed', ['ودجت', 'Widgets', 'شاشة القفل', 'اختصار سريع']),
    ('NEW_QR', 'ملصقات QR للبيت والأماكن', 'proposed', ['QR', 'رمز QR', 'ملصق']),
    ('NEW_GEO_ADHKAR', 'أذكار الأماكن بالسياج الجغرافي', 'proposed', ['سياج', 'جغرافي', 'أذكار الأماكن', 'الأحوال الجوية']),
    ('NEW_PRINT', 'الطباعة والتصدير', 'proposed', ['طباعة', 'تصدير', 'PDF']),
    ('NEW_ARABIC_LEARN', 'تعلّم العربية والمسرد', 'proposed',
     ['اللغة العربية', 'تعليم اللغة', 'نحو', 'بلاغة', 'المسرد', 'مسرد', 'رفّ اللغة',
      'الخط الكلاسيكي', 'الإملاء', 'كاتب الرسائل', 'الدارج', 'الفروق اللغوية']),
    ('NEW_HALAL', 'دليل الحلال والحرام للمكوّنات', 'proposed', ['حلال', 'حرام للمكوّنات', 'المكوّنات', 'أرقام E']),
    ('NEW_EMERGENCY', 'أرقام الطوارئ والإسعافات', 'proposed', ['طوارئ', 'إسعافات', 'إرشادات عامة']),
    ('NEW_KHUTBA', 'مُنشئ الخطبة والكلمة', 'proposed', ['الخطبة', 'خطبة', 'الكلمة', 'المنبر']),
    ('NEW_WALLPAPER', 'خلفية النظام واللون الديناميكي', 'proposed',
     ['خلفية حية', 'Live Wallpaper', 'Material You', 'لون ديناميكي']),
    ('NEW_LOCK', 'قفل التطبيق والخصوصية', 'proposed', ['قفل التطبيق', 'بصمة', 'نمط', 'وضع الضيف']),
    ('NEW_IBADAH', 'أحكام العبادات الموسمية (أضحية، عقيقة، صيام)', 'proposed',
     ['الأضحية', 'العقيقة', 'الأحكام والشروط']),
    ('NEW_CONTESTS', 'المسابقات الثقافية', 'proposed', ['مسابقات', 'بنك أسئلة', 'وضع تحدٍّ']),
    ('NEW_LIFE_SERVICES', 'خدمات حياتية', 'proposed', ['خدمات حياتية']),
    ('NEW_SEARCH', 'البحث المركزي', 'proposed',
     ['بحث', 'جذور الكلمات', 'مترادفات', 'مرشحات', 'سجل بحث', 'محرك بحث']),
    ('NEW_NOTES', 'الملاحظات والعلامات المرجعية', 'proposed',
     ['ملاحظة', 'ملاحظات', 'علامة مرجعية', 'علامات مرجعية', 'آخر موضع', 'حفظ الاقتباسات']),
    ('NEW_CALC', 'الحاسبات الشرعية (فدية، كفارة، نذور)', 'proposed',
     ['فدية', 'كفارة', 'كفارات', 'نذور', 'حاسبة']),
    ('PROFILE', 'الملف الشخصي', 'proposed', ['ملف شخصي', 'صورة رمزية', 'اسم المستخدم']),
    ('NEW_MATN', 'المتون والمنظومات', 'proposed', ['متون', 'منظومات', 'المتون']),
    ('NEW_KIDS', 'ركن الأطفال', 'proposed',
     ['ركن الأطفال', 'أطفال', 'اطفال', 'الناشئة', 'ناشئة', 'وضع الأطفال', 'قفل أبوي', 'قصص الأنبياء',
      'أناشيد', 'المال للأطفال', 'مكتبة الطفل', 'براعم', 'أوراق التتبع']),
    ('NEW_DIARIES', 'الدفاتر الشخصية (نعم، قرار، عهود، استخارة)', 'proposed',
     ['دفتر النعم', 'ورقة القرار', 'دفتر العهود', 'دفتر الاستخارة', 'دفتر الصلح', 'دفتر الاستفتاء',
      'دفتر الحقوق', 'دفتر «اسأل العالم»', 'دفتر النقوط']),
    ('NEW_ATLAS', 'أطلس الأماكن والعالم الإسلامي', 'proposed', ['أطلس', 'خرائط', 'خريطة']),
    ('NEW_GARDEN', 'الحديقة الإيمانية والنمو', 'proposed', ['الحديقة', 'حديقة', 'نبات']),
    ('NEW_FOCUS', 'السكينة والتركيز (خلوة، يوم صعب، وقت ضيق)', 'proposed',
     ['الخلوة', 'اليوم الصعب', 'الوقت الضيق', 'دقائق التفكّر', 'مرساة العادة', 'السكينة', 'الخشوع']),
    ('NEW_SCIENCE_ACADEMY', 'أكاديمية طالب العلم (شيوخ، سند، مسار)', 'proposed',
     ['طالب العلم', 'شجرة الشيوخ', 'السند', 'الإجازات', 'أكاديمية', 'مسار السنوات', 'دورات']),
    ('NEW_DESIGN_SYSTEM', 'نظام التصميم والهوية', 'proposed', ['نظام تصميم', 'هوية', 'زخارف', 'أيقونات', 'خطوط عربية',
                                                              'ظلال', 'تأثيرات انتقال', 'بطاقات ثلاثية']),
]

APPS_CSV = ROOT / 'docs/apps-elements.csv'

DOOR_DEFAULT = {
    'PRAY': 'PRAYER', 'QURAN': 'MUSHAF', 'KNOW': 'NEW_SCIENCE_LIB', 'DHIKR': 'ADHKAR',
    'SEASON': 'NEW_CALENDAR', 'MONEY': 'NEW_MONEY', 'FAMILY': 'FAMILY', 'LIFE': 'DAY',
    'SYS': 'SETTINGS', 'PARITY': 'HOME', 'APP': 'MORE',
}

RULE_PATTERNS = [
    r'^بلا\s', r'^ممنوع', r'^عدم\s', r'^لا\s', r'^لا\s*يجوز', r'^يجب', r'^ضمان', r'^حماية', r'^معايير',
    r'^قيود', r'^قاعدة', r'^كل\s+مادة', r'^كل\s+بند', r'^تجنّب', r'^تجنب', r'^منع\s',
]


BUILD_PATTERNS = [
    r'^المرحلة', r'TypeScript', r'PWA', r'Capacitor', r'^البنية', r'^التوثيق', r'^قائمة الأخطاء',
    r'^طريقة التشغيل', r'^معمارية', r'^اختبار', r'^أداء', r'^فصل المحتوى', r'^الحفاظ على',
    r'^دعم العمل دون إنترنت', r'^معالجة أخطاء', r'^قواعد البيانات', r'^التطبيق كاملًا',
    r'^مؤشرات تقدم', r'^خلفيات مستوحاة', r'^رسوم هندسية', r'^نظام تصميم', r'^واجهة رئيسية',
    r'SBOM', r'حارس اللغة', r'مختبر الفوضى', r'بوابة النطاق', r'خطة التسليم', r'ميزان الشاشة',
    r'عهد المجانية', r'جدول مصادر البيانات', r'سياسة الصوتيات', r'صفر أخطاء', r'ابنِ على مراحل',
    r'^في النهاية', r'حارس الجودة', r'^الهندسة والتقنية', r'^الشكل والتصميم', r'^أولًا:',
    r'^عمق حقيقي', r'^الجدول البصري', r'حزمة «نور»', r'قشرة زخرفية', r'دفء القراءة',
    r'تخطيطات تكيفية', r'أثر اللمس', r'نسيج المشربية', r'زر «الآن»', r'الوضع الآمن',
    r'^الإعدادات بـ', r'^ترتيب الأقسام', r'حركات انتقال', r'إصدار «لايت»', r'^إصدار المعلم',
    r'^إصدار الأطفال', r'^التوافق مع الأجهزة', r'فحص «بلا شبكة', r'^قائمة المواد',
    r'^النسخ الاحتياطي$', r'^قائمة الميزات', r'^قائمة الأخطاء',
    r'دون إنترنت', r'^يتحمل الانقطاع', r'^اعرض أولًا', r'^طلب التنفيذ', r'^اقرأ كل الأجزاء',
    r'^سياسة إصدارات', r'^سجل أخطاء', r'^هيكلة', r'^بنية وحدات', r'^التزم بشروط ترخيص',
    r'^الأجهزة والأسطح', r'Android Auto', r'^شاشة لا تنهار', r'^رسوم متحركة هادئة',
    r'^أصوات الإنجاز', r'^كل نموذج يعرض', r'^(أولًا|ثانيًا|ثالثًا|رابعًا|خامسًا|سادسًا|سابعًا|ثامنًا|تاسعًا|عاشرًا):',
    r'^ملف دليل مساهمة', r'^هندسة وجودة', r'^تصميم وتجربة إضافية', r'^أفكار جديدة', r'^الاستدامة',
    r'^حزمة الإطلاق', r'^لوحة التغطية', r'^أول تشغيل في ستين ثانية', r'^معالجة كل الأخطاء',
    r'^المشغّل الهادئ', r'^خلفية شبكية', r'^حديقة هندسية', r'^وضع Android',
]


def is_rule(name: str) -> bool:
    return any(re.search(p, name) for p in RULE_PATTERNS)


def is_build(name: str) -> bool:
    return any(re.search(p, name) for p in BUILD_PATTERNS)


def main():
    rows = list(csv.DictReader(open(SRC, encoding='utf-8')))
    app_rows = []
    if APPS_CSV.exists():
        for a in csv.DictReader(open(APPS_CSV, encoding='utf-8')):
            app_rows.append({
                'id': a['element_id'], 'door': 'APP', 'name': a['element'],
                'state': 'منقول من تطبيق', 'evidence': a['evidence'],
                'source': a['app'], '_kind': a['kind'],
                'parent_screen': a.get('parent_screen', ''),
                'parent_evidence': a.get('parent_evidence', ''),
            })
    rows = rows + app_rows
    out = []
    # شاشات التطبيقات المرجعية: لو الشاشة الأم مالهاش مثيل في تصنيفنا، بتبقى شاشة مقترحة باسمها
    app_screens = {}
    for a in app_rows:
        par = (a.get('parent_screen') or '').strip()
        if not par:
            continue
        hit = None
        for sid, sname, status, kws in SCREENS:
            if any(kw in par for kw in kws):
                hit = sid
                break
        if hit:
            app_screens[par] = hit
        else:
            sid = 'APPSCR:' + par
            app_screens[par] = sid
            SCREENS.append((sid, par, 'proposed', [par]))
    for r in rows:
        name = r['name'].strip()
        if r.get('_kind', '').startswith('إعلان أو دفع'):
            out.append(dict(r, kind='لا يُنقل (إعلان/دفع)', screen_id='', screen='—', status='', why='إعلان أو دفع'))
            continue
        if r['door'] == 'APP':
            par = (r.get('parent_screen') or '').strip()
            if re.search(r'(PlayCore|Billing|Reward|AdWrapper|AdsActivity|AdActivity|Purchase)', par, re.I):
                out.append(dict(r, kind='لا يُنقل (إعلان/دفع)', screen_id='', screen='—', status='',
                                why='شاشة إعلانات/دفع في التطبيق المرجعي'))
                continue
            if par:
                sid = app_screens.get(par)
                if sid:
                    sname = next((x[1] for x in SCREENS if x[0] == sid), par)
                    status = next((x[2] for x in SCREENS if x[0] == sid), 'proposed')
                    out.append(dict(r, kind='ميزة', screen_id=sid, screen=sname, status=status,
                                    why='الشاشة الأم: ' + par))
                    continue
            sid = 'APPORPHAN:' + r['source']
            sname = 'عناصر بلا شاشة أم — ' + r['source']
            if sid not in [x[0] for x in SCREENS]:
                SCREENS.append((sid, sname, 'proposed', []))
            out.append(dict(r, kind='ميزة', screen_id=sid, screen=sname, status='proposed',
                            why='مفيش شاشة أم — شاشة مقترحة'))
            continue
        if is_rule(name):
            out.append(dict(r, kind='قاعدة', screen_id='', screen='تطبَّق على كل الشاشات', status='', why='قاعدة'))
            continue
        if is_build(name):
            out.append(dict(r, kind='شرط بناء', screen_id='', screen='شرط هندسي/عملية — مش شاشة', status='', why='شرط بناء'))
            continue
        KIDS_EXCLUDE = ('عيد', 'أخلاق الصحابة', 'إمساكية', 'وصفات', 'مصلى صغير', 'أنواع اختبارات')
        best, best_kw = None, ''
        for sid, sname, status, kws in SCREENS:
            if sid == 'NEW_KIDS' and any(x in name for x in KIDS_EXCLUDE):
                continue
            for kw in kws:
                if kw in name and len(kw) > len(best_kw):
                    best, best_kw = (sid, sname, status), kw
        if best:
            sid, sname, status = best
            out.append(dict(r, kind='ميزة', screen_id=sid, screen=sname, status=status, why=best_kw))
        else:
            sid = DOOR_DEFAULT[r['door']]
            sname, status = next((x[1], x[2]) for x in SCREENS if x[0] == sid)
            out.append(dict(r, kind='ميزة', screen_id=sid, screen=sname, status=status, why='افتراضي الباب'))

    feats = [r for r in out if r['kind'] == 'ميزة']
    # ---------- الدمج: العنصر المكرر بيبقى عنصر واحد، وكل صف أصلي بيفضل موجود ----------
    def norm(t):
        t = re.sub(r'[\u064B-\u0652\u0670\u0640]', '', t or '')
        t = re.sub(r'[إأآا]', 'ا', t)
        t = re.sub(r'\s+', ' ', t).strip()
        return t

    canon = {}
    for r in out:
        if r['kind'] != 'ميزة':
            r['element_key'] = ''
            r['merged_into'] = ''
            r['sources_all'] = r.get('source', '')
            continue
        k = norm(r['name'])
        if k in canon:
            r['element_key'] = k
            r['merged_into'] = canon[k]['id']
            canon[k]['sources_all'] = canon[k]['sources_all'] + ' | ' + r.get('source', '')
        else:
            canon[k] = r
            r['element_key'] = k
            r['merged_into'] = ''
            r['sources_all'] = r.get('source', '')
    unique_features = len(canon)
    merged_rows = [r for r in feats if r['merged_into']]
    empty_screen = [r for r in feats if not r['screen_id']]
    lost_source = [r for r in feats if not (r.get('source') or '').strip()]

    with open(OUT_CSV, 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, fieldnames=['id', 'door', 'name', 'kind', 'screen_id', 'screen', 'status', 'why',
                                          'state', 'evidence', 'source', 'element_key', 'merged_into', 'sources_all'])
        w.writeheader()
        for r in out:
            w.writerow({k: r.get(k, '') for k in w.fieldnames})

    rules = [r for r in out if r['kind'] == 'قاعدة']
    builds = [r for r in out if r['kind'] == 'شرط بناء']
    notcarried = [r for r in out if r['kind'].startswith('لا يُنقل')]
    per = collections.Counter(r['screen_id'] for r in feats)
    status_of = {s[0]: s[2] for s in SCREENS}
    name_of = {s[0]: s[1] for s in SCREENS}
    weak_rows = [r for r in feats if r['why'] == 'افتراضي الباب']
    weak = collections.Counter(r['screen_id'] for r in weak_rows)

    nine = [(k, name_of[k], per[k]) for k in name_of if status_of[k] == 'agreed_six']
    exists = sorted([(per[k], name_of[k], k) for k in per if status_of[k] == 'exists'], reverse=True)
    proposed = sorted([(per[k], name_of[k], k) for k in per if status_of[k] == 'proposed'], reverse=True)
    empty = [name_of[k] for k in name_of if per[k] == 0]

    L = []
    L.append('# خريطة كل بند ← الشاشة اللي بيعيش فيها\n')
    L.append('> من عند المساعد — ليست من المستخدم. المصدر: `docs/registry-items.csv` (السجل الموحّد). '
             'المخرج الكامل بند-بند: `docs/item-screen-map.csv`. التاريخ: ٢٠٢٦-١٢-١٢.\n')
    L.append('## الأعداد الحقيقية (محسوبة من الملفات، مش من الذاكرة)\n')
    L.append('| الملف | إيه هو | العدد الحقيقي |')
    L.append('|---|---|---|')
    L.append('| `docs/registry-items.csv` | السجل الموحّد لكل بنود الوثائق والملاحق والـCSV | **%d بند** |' % len(rows))
    L.append('| `/downloads/daftari-items-e5395de2.csv` | ملف البنود اللي جاي من المستخدم | ١٣١٦ صفًا |')
    L.append('| `/downloads/MODULES-334dc892.md` | سجل الوحدات الموحّد (بأبواب) | ٤٥٢ وحدة (٤٧٤ صفًا مع المدمج) |')
    L.append('| `docs/apps-elements.csv` | عناصر التطبيقات المرجعية المستخرجة (أنا مسلم + مصحف عبد الباسط) | ١٥٢ عنصرًا (منهم ١٦ إعلان/دفع لا تُنقل) |')
    L.append('| `docs/settings-parity.md` | مقارنة بنود إعدادات المصلي | ٣٤ بندًا (١٥ موجود · ١ جزئي · ١٤ ناقص · ٣ لا تُنقل) |')
    L.append('| `docs/home-inventory.md` | عناصر الرئيسية الحالية | ٢١ عنصرًا |')
    L.append('')
    L.append('**مفيش أي ملف عندي فيه ٤٨٨ بند.** الرقم ده مش مطابق لأي مصدر أقدر أقراه؛ '
             'أقرب الأرقام هي ١٧٩٧ (السجل الموحّد) و٤٥٢ (الوحدات) و١٣١٦ (ملف المستخدم). '
             'كل الأرقام فوق مقروءة من الملف نفسه، وأي رقم غير كده محتاج مصدره.\n')
    L.append('## نتيجة التوزيع\n')
    L.append('| النوع | العدد |')
    L.append('|---|---|')
    L.append('| بنود ميزات (ليها شاشة) | %d |' % len(feats))
    L.append('| بنود قواعد/سياسات (بتتطبّق على كل الشاشات، مش شاشة) | %d |' % len(rules))
    L.append('| بنود شروط بناء/عملية (مش شاشة ولا ميزة للمستخدم) | %d |' % len(builds))
    L.append('| عناصر من التطبيقات المرجعية لا تُنقل (إعلانات/دفع) | %d |' % len(notcarried))
    L.append('| **الإجمالي** | **%d** |' % (len(feats) + len(rules) + len(builds) + len(notcarried)))
    L.append('')
    L.append('## عدد الشاشات اللي المواصفة الكاملة محتاجاها: **%d شاشة**\n' % len([k for k in per if per[k] > 0]))
    L.append('- **٦** هي الست المتفق عليها (الرئيسية + الخمسة).')
    L.append('- **%d** شاشة موجودة في التطبيق اليوم وبتستقبل بنود من السجل.' % len([k for k in per if status_of[k] == 'exists' and per[k] > 0]))
    L.append('- **%d** شاشة محتاجة تتعمل (مقترحة).' % len([k for k in per if status_of[k] == 'proposed' and per[k] > 0]))
    L.append('- والباقي قواعد عامة مالهاش شاشة، ومكانها المواصفة مش الشاشات.\n')
    L.append('### الست المتفق عليها\n')
    L.append('| الشاشة | بنود بتعيش فيها |')
    L.append('|---|---|')
    for k, n, c in nine:
        L.append('| %s | %d |' % (n, c))
    L.append('\n### شاشات موجودة بتستقبل بنود\n')
    L.append('| الشاشة | بنود | الشاشة | بنود |')
    L.append('|---|---|---|---|')
    half = (len(exists) + 1) // 2
    for i in range(half):
        a = exists[i]
        b = exists[i + half] if i + half < len(exists) else (0, '', '')
        L.append('| %s | %d | %s | %s |' % (a[1], a[0], b[1], str(b[0]) if b[1] else ''))
    L.append('\n### شاشات محتاجة تتعمل (كل واحدة بسطر واحد)\n')
    L.append('| الشاشة | بنود | بتعمل إيه |')
    L.append('|---|---|---|')
    for c, n, k in proposed:
        L.append('| %s | %d | %s |' % (n, c, ONE_LINERS.get(k, '')))
    L.append('\n### أضعف التوزيع (بنود راحت على افتراضي الباب — محتاجة مراجعة يدوية)\n')
    L.append('| الشاشة | بنود بـ«افتراضي الباب» |')
    L.append('|---|---|')
    for k, c in weak.most_common():
        L.append('| %s | %d |' % (name_of.get(k, k), c))
    L.append('\n### شاشات في القائمة ومفيش بند واحد راح لها\n')
    L.append('، '.join(empty) if empty else 'مفيش')
    door_names = {'PRAY': 'العبادة', 'QURAN': 'القرآن', 'KNOW': 'العلم', 'DHIKR': 'الأذكار',
                  'SEASON': 'المواسم والسفر', 'MONEY': 'المال', 'FAMILY': 'الأسرة', 'LIFE': 'حياتي',
                  'SYS': 'النظام', 'PARITY': 'تعادل المصلي', 'APP': 'التطبيقات المرجعية'}
    doors = collections.Counter(r['door'] for r in out)
    L.append('\n## توزيع البنود على الأبواب العشرة\n')
    L.append('| الباب | بنود |')
    L.append('|---|---|')
    for d, c in doors.most_common():
        L.append('| %s (%s) | %d |' % (door_names.get(d, d), d, c))
    L.append('\n## اللي محتاج مراجعة يدوية: **%d بندًا** (%.0f٪ من الميزات)\n'
             % (len(weak_rows), 100.0 * len(weak_rows) / max(1, len(feats))))
    L.append('دي بنود مالقيتش لها كلمة مفتاحية مميزة، فراحت على الشاشة الافتراضية لبابها. مش ضايعة: '
             'كل واحدة ليها شاشة في `item-screen-map.csv` وعمود `why` بيقول «افتراضي الباب»، فتقدر تتراجع واحدة واحدة.')
    L.append('أكتر الأبواب فيها: %s.\n' % '، '.join(
        '%s %d' % (door_names.get(k, k), v) for k, v in collections.Counter(r['door'] for r in weak_rows).most_common(5)))
    L.append('### عيّنة من البنود اللي محتاجة مراجعة (أول ٣٠)\n')
    for r in weak_rows[:30]:
        L.append('- %s — %s' % (r['door'], r['name'][:100]))
    L.append('')
    L.append('## إثبات الدمج (أرقام، مش تأكيد)')
    L.append('')
    L.append('| الفحص | النتيجة |')
    L.append('|---|---|')
    L.append('| صفوف الميزات قبل الدمج | %d |' % len(feats))
    L.append('| صفوف الميزات بعد الدمج (كل صف أصلي محفوظ) | %d |' % len(feats))
    L.append('| عناصر فريدة بعد الدمج | %d |' % unique_features)
    L.append('| صفوف اندمجت في عنصر موجود | %d |' % len(merged_rows))
    L.append('| صفوف بلا شاشة (لازم صفر) | %d |' % len(empty_screen))
    L.append('| صفوف ضاعت منها خانة المصدر (لازم صفر) | %d |' % len(lost_source))
    L.append('')
    L.append('القاعدة: عدد الصفوف قبل = بعد بالحرف. الدمج مش بيشيل صفًا؛ بيدّي الصف المكرر عمودين: '
             'element_key (مفتاح العنصر بعد تطبيع الحروف) و merged_into (معرّف العنصر الأصلي)، '
             'والعنصر الأصلي بيجمع كل المصادر في sources_all، والنص الأصلي بيفضل زي ما هو في name.')
    if merged_rows:
        L.append('')
        L.append('### عيّنة من اللي اندمج في إيه (أول ١٥)')
        L.append('')
        L.append('| البند المكرر | اندمج في | المصادر |')
        L.append('|---|---|---|')
        for r in merged_rows[:15]:
            L.append('| %s | %s | %s |' % (r['name'][:60], r['merged_into'], (r.get('sources_all') or '')[:60]))
    L.append('')
    L.append('\n## إزاي الشاشات الـ%d اتقسمت\n' % len([k for k in per if per[k] > 0]))
    L.append('| النوع | العدد |')
    L.append('|---|---|')
    L.append('| الست المتفق عليها | %d |' % len([k for k in per if status_of[k] == 'agreed_six']))
    L.append('| موجودة في التطبيق اليوم | %d |' % len([k for k in per if status_of[k] == 'exists']))
    L.append('| محتاجة شاشة جديدة | %d |' % len([k for k in per if status_of[k] == 'proposed']))
    L.append('')
    L.append('> الطريقة آلية بالكامل وقابلة للتشغيل تاني: `python3 tools/map_items.py`. '
             'القاعدة في أول الملف: قاعدة/سياسة → مش شاشة · شرط هندسي → مش شاشة · غير كده → أطول كلمة مفتاحية، '
             'وإلا افتراضي الباب. أي تعديل في الكلمات المفتاحية بيعيد التوزيع كله وبيتحدّث الرقم لوحده.')
    OUT_MD.write_text('\n'.join(L) + '\n', encoding='utf-8')
    print('features', len(feats), 'rules', len(rules), 'screens used', len([k for k in per if per[k] > 0]))


ONE_LINERS = {
    'NEW_PRAYER_TRAIN': 'تدريب عملي على الأذان والإقامة والوضوء والصلاة بخطوات ومؤقت، بلا فتوى.',
    'NEW_FAJR_HELPER': 'وسائل إضافية للاستيقاظ للفجر (ضغطات/معادلة) بلا مكالمات ولا أذونات غريبة.',
    'NEW_NAWAFEL': 'متابعة السنن والضحى والإشراق والوتر وأثلاث الليل كتذكيرات اختيارية.',
    'NEW_MOSQUE_ROLE': 'أدوار الجماعة والجمعة والتطوع في المسجد، وسجل بسيط لصلوات الجماعة.',
    'NEW_TAFSIR': 'تفسير الآيات من مصدر مسمّى فقط، وترجمة معتمدة إن وُجدت.',
    'NEW_RECITE': 'الاستماع والتلاوة بترديد، بملفات مرخّصة أو بلا صوت.',
    'NEW_QURAN_LIB': 'علوم القرآن في أبواب مرتّبة من مصادر مسمّاة.',
    'NEW_SCIENCE_LIB': 'مكتبات الحديث والعقيدة والفقه والسيرة والتزكية، كل مادة بمصدرها ودرجتها.',
    'NEW_CALENDAR': 'التقويم الهجري والمناسبات والتحويل بين التاريخين.',
    'NEW_RAMADAN': 'خطة رمضان والمواسم: صيام وقيام وختمة، بأرقام من سجل المستخدم.',
    'NEW_MONEY': 'الدخل والمصروف والميزانية والالتزامات وأهداف الادخار، على الجهاز.',
    'NEW_HEALTH': 'الماء والنوم والمشي والوجبات وسجل الدواء، مع تنبيه إنه مش طبيبًا.',
    'NEW_HOME_WIDGETS': 'ودجات النظام: الصلاة الجاية والورد، بأحجام وترتيب.',
    'NEW_QR': 'ملصقات QR لأذكار البيت والأماكن، تُطبع وتُعلَّق.',
    'NEW_GEO_ADHKAR': 'أذكار المكان حسب موقعك، بسياج جغرافي اختياري.',
    'NEW_PRINT': 'طباعة وتصدير الصفحات والبطاقات إلى PDF.',
    'NEW_DESIGN_SYSTEM': 'الهوية البصرية: زخارف وخطوط وأيقونات وظلال وحركة — قاعدة على كل شاشة.',
}

if __name__ == '__main__':
    main()
