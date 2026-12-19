# -*- coding: utf-8 -*-
"""جرد إعدادات التطبيقين المرجعيين بندًا بندًا: إيه هو، بناخده ولا لأ، ولو بناخده فين.

المدخل: docs/settings-anamuslim.csv · docs/settings-abdoquran.csv
المرجع عندنا: شاشات إعداداتنا الثمانية (SettingsScreen, MoreFragment, PrayerPlusFragment,
NotificationsScreen, AdhanSettingsFragment, AdhkarSettingsScreen, TasbihSettingsScreen, LocationScreen)
+ Screens2.kt (إعدادات الأدوات) + Prefs.kt (المفاتيح).

المخرج: docs/settings-apps-detail.md — جدول لكل بند: النص · المصدر بالسطر · عندنا؟ (بملف:سطر) · القرار · مكانه.
"""
import csv
import pathlib
import re

ROOT = pathlib.Path('/home/sandbox/daftari')
OURS = [
    'app/src/main/java/com/daftari/app/ui/misc/SettingsScreen.kt',
    'app/src/main/java/com/daftari/app/ui/misc/MoreFragment.kt',
    'app/src/main/java/com/daftari/app/ui/misc/AdhkarSettingsScreen.kt',
    'app/src/main/java/com/daftari/app/ui/misc/TasbihSettingsScreen.kt',
    'app/src/main/java/com/daftari/app/prayer/PrayerPlusFragment.kt',
    'app/src/main/java/com/daftari/app/prayer/AdhanSettingsFragment.kt',
    'app/src/main/java/com/daftari/app/prayer/LocationScreen.kt',
    'app/src/main/java/com/daftari/app/tools/Screens2.kt',
    'app/src/main/java/com/daftari/app/tools/NotificationsScreen.kt',
    'app/src/main/java/com/daftari/app/data/Prefs.kt',
]

# ترجمة إنجليزي → عربي للمفاتيح الشائعة في مصحف عبد الباسط (تطبيق إنجليزي أولًا)
EN_AR = {
    'primary app color': 'لون التطبيق الأساسي',
    'secondary app color': 'لون التطبيق الثانوي',
    'theme': 'الثيم',
    'select quran print': 'اختيار طبعة المصحف',
    'default quran view': 'طريقة عرض المصحف',
    'select screen orientation': 'اتجاه الشاشة',
    'swipe pages vertically': 'تقليب الصفحات رأسيًا',
    'dual page mode': 'وضع الصفحتين',
    'last auto bookmark count': 'حفظ آخر موضع تلقائيًا',
    'screen always on': 'الشاشة دائمًا مضاءة',
    'night mode': 'الوضع الليلي',
    'font size': 'حجم الخط',
    'tafseer': 'التفسير',
    'reciter': 'القارئ',
    'download': 'التنزيلات',
    'sync': 'المزامنة',
}

# كلمات بتدل على إن البند مش منقول بالقصد
SKIP = ('purchase', 'buy', 'ads', 'subscribe', 'premium', 'billing', 'share app', 'rate')


def ours_index():
    idx = {}
    for rel in OURS:
        p = ROOT / rel
        if not p.exists():
            continue
        for i, line in enumerate(p.read_text(encoding='utf-8').splitlines(), 1):
            for w in re.findall(r'[ء-ي]{3,}', line):
                idx.setdefault(w, []).append('%s:%d' % (p.name, i))
    return idx


GENERIC = {'إعدادات', 'الإعدادات', 'تفعيل', 'تشغيل', 'الوضع', 'إلغاء', 'حفظ', 'فتح', 'موافق', 'تم',
           'لاحقا', 'لاحقًا', 'جاري', 'توجد', 'متاحة', 'حاليا', 'حاليًا', 'ضبط', 'اختيار', 'تحديد',
           'البحث', 'يدويا', 'يدويًا', 'تلقائي', 'الموقع', 'الصوت', 'الأدوات', 'عامة', 'العامة',
           'التنبيهات', 'التنبيه', 'صيغة', 'الوقت', 'الساعة', 'التاريخ', 'الشاشة', 'الخط'}
# مصطلحات إعدادات محددة: لو لقيناها في شاشة إعدادات عندنا يبقى البند له مقابل حقيقي
DISTINCT = {'الأذان', 'المؤذن', 'الإقامة', 'الجماعة', 'التوقيت', 'الصيفي', 'الهجري', 'النسخ',
            'الاحتياطي', 'الاستعادة', 'الثيم', 'الليلي', 'التباين', 'الحركة', 'الاهتزاز', 'التسبيح',
            'الأذكار', 'الختمة', 'الورد', 'القبلة', 'المواقيت', 'الحساب', 'المذهب', 'العصر',
            'الإشعارات', 'الهدوء', 'الصيام', 'الجمعة', 'الخط', 'الحجم', 'الأرقام', 'اللغة',
            'التنزيلات', 'المزامنة', 'الطبعة', 'التفسير', 'القارئ', 'الاتجاه', 'الصفحتين',
            'الموقع', 'المدينة', 'المنطقة', 'الزمنية', 'القطبية', 'البطارية', 'اللمسات', 'الإمالة'}


def probe(title, idx):
    words = [w for w in re.findall(r'[ء-ي]{3,}', title) if w not in GENERIC and w in DISTINCT]
    for w in words:
        if w in idx:
            return idx[w][0]
    return ''


# مراجعة يدوية لبنود مصحف عبد الباسط (٢٤ بندًا) — بالمفتاح، مش بالكلمة
ABDO_MANUAL = {
    'primary_color': ('لون التطبيق الأساسي', 'منقول', 'استوديو الألوان + الثيم'),
    'accent_color': ('لون التطبيق الثانوي', 'منقول', 'استوديو الألوان'),
    'app_theme': ('الثيم', 'منقول', 'SettingsScreen ← المظهر (نهاري/ليلي/النظام)'),
    'night_view': ('الوضع الليلي', 'منقول', 'نفس الثيم الليلي'),
    'auto_last_bookmark': ('حفظ آخر موضع قراءة تلقائيًا', 'جزئي', 'عندنا «تابع من حيث توقفت» — محتاج يتأكد إنه بنفس السلوك'),
    'quran_text_talkback_mode': ('نص مصحف يقرأه قارئ الشاشة', 'جزئي', 'الإتاحة عندنا عامة؛ نص المصحف نفسه محتاج وضع خاص'),
    'select_mushaf_print': ('اختيار طبعة المصحف', 'يُضاف', 'إعدادات المصحف'),
    'quran_display_view': ('طريقة عرض المصحف (صورة/نص)', 'يُضاف', 'إعدادات المصحف'),
    'display_oriantation': ('اتجاه الشاشة', 'يُضاف', 'إعدادات المصحف'),
    'vertical_scroll': ('تقليب الصفحات رأسيًا', 'يُضاف', 'إعدادات المصحف'),
    'double_pages': ('وضع الصفحتين', 'يُضاف', 'إعدادات المصحف'),
    'screen_on': ('الشاشة دائمًا مضاءة', 'يُضاف', 'إعدادات المصحف'),
    'hizb_toast': ('علامات الجزء والحزب', 'يُضاف', 'إعدادات المصحف'),
    'select_aya_while_play': ('اختيار الآيات أثناء التشغيل', 'يُضاف', 'التلاوة والاستماع'),
    'switch_with_sound_buttons': ('التنقل بأزرار الصوت', 'يُضاف', 'الإتاحة'),
    'show_page_data': ('إظهار بيانات الصفحة', 'يُضاف', 'إعدادات المصحف'),
    'draw_under_cutout': ('ملء الشاشة الحقيقي', 'يُضاف', 'إعدادات المصحف'),
    'record_sound': ('حفظ التسجيلات الصوتية', 'يُضاف', 'الأذكار ← تسجيل صوت الوالد'),
    'intro_sound': ('صوت عند بدء التشغيل', 'يُضاف', 'الإعدادات ← الصوت'),
    'setting_download_sounds': ('تنزيل الأصوات', 'لا يُنقل الآن', 'تطبيقنا بيستمع بالبث؛ التنزيل يحتاج مساحة وإدارة ملفات'),
    'setting_download_images': ('تنزيل صور المصحف', 'لا يُنقل الآن', 'المصحف عندنا نصي من quran.db'),
    'setting_download_tafsir': ('تنزيل التفسير', 'يُضاف لاحقًا', 'بعد ما شاشة التفسير تتعمل'),
    'setting_file_location': ('مجلد التنزيلات', 'لا يُنقل', 'مفيش تنزيلات'),
    'drive_sync_enable': ('المزامنة مع Google Drive', 'لا يُنقل', 'قرار المستخدم: بلا سحابة وبلا حسابات'),
}


def main():
    idx = ours_index()
    L = []
    L.append('# إعدادات «أنا مسلم» و«مصحف عبد الباسط» — بند بند\n')
    L.append('> من عند المساعد — ليست من المستخدم. التاريخ: ٢٠٢٦-١٢-١٢. '
             'المصدر: تخطيطات وملفات `PreferenceScreen` في التطبيقين، والمرجع عندنا شاشات إعداداتنا التسعة.\n')
    for app_id, app_name in (('anamuslim', 'أنا مسلم'), ('abdoquran', 'مصحف عبد الباسط')):
        f = ROOT / ('docs/settings-%s.csv' % app_id)
        rows = list(csv.DictReader(open(f, encoding='utf-8')))
        carry, new, skip = [], [], []
        for r in rows:
            t = r['title'].strip()
            en = t.lower()
            if app_id == 'abdoquran' and r.get('key') in ABDO_MANUAL:
                ar_m, verdict, home = ABDO_MANUAL[r['key']]
                carry.append((ar_m, r, 'يدوي: ' + home)) if verdict == 'منقول' else (
                    skip.append((ar_m, r, verdict + ' — ' + home)) if verdict.startswith('لا') else
                    new.append((ar_m, r, verdict + ' — ' + home)))
                continue
            ar = EN_AR.get(en, t)
            if any(k in en for k in SKIP):
                skip.append((ar, r, 'إعلان/دفع أو مشاركة — لا يُنقل'))
                continue
            hit = probe(ar, idx) if re.search(r'[ء-ي]', ar) else ''
            if hit:
                carry.append((ar, r, hit))
            else:
                new.append((ar, r, ''))
        L.append('## %s — %d بندًا في %d شاشة\n' % (app_name, len(rows), len({r['screen'] for r in rows})))
        L.append('> **تنبيه أمانة:** «منقول» هنا معناه إن في شاشة إعدادات عندنا بند بالمصطلح ده، '
                 'بس المطابقة **بالكلمة** مش بمراجعة يدوية سطر بسطر زي جرد المصلي. '
                 'البنود اللي مش لاقطة مصطلح واضح محتاجة مراجعة يدوية قبل ما تتقفل.\n')
        L.append('| # | البند | المصدر | عندنا؟ | القرار |')
        L.append('|---|---|---|---|---|')
        i = 0
        for ar, r, hit in carry:
            i += 1
            L.append('| %d | %s | `%s` | نعم — `%s` | **منقول** |' % (i, ar, r['source'], hit))
        for ar, r, note in new:
            i += 1
            verdict = note.split(' — ')[0] if note else 'يُضاف'
            where = note.split(' — ')[-1] if note else r['screen']
            L.append('| %d | %s | `%s` | لا | **%s** — %s |' % (i, ar, r['source'], verdict, where))
        for ar, r, why in skip:
            i += 1
            L.append('| %d | %s | `%s` | — | **لا يُنقل** (%s) |' % (i, ar, r['source'], why))
        L.append('')
        L.append('**الخلاصة:** منقول %d · يُضاف %d · لا يُنقل %d.\n' % (len(carry), len(new), len(skip)))
    (ROOT / 'docs/settings-apps-detail.md').write_text('\n'.join(L) + '\n', encoding='utf-8')
    print('written')


if __name__ == '__main__':
    main()
