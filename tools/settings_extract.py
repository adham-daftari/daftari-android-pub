# -*- coding: utf-8 -*-
"""جرد إعدادات التطبيقات المرجعية بندًا بندًا — نفس طريقة جرد إعدادات المصلي.

لكل تطبيق:
  ١) ملفات PreferenceScreen في res/xml/pref_*.xml  (عنوان + مفتاح + نوع + القيمة الافتراضية)
  ٢) تخطيطات الإعدادات في res/layout (اسمها فيه setting/pref/config/general) → كل TextView/CheckBox/Switch بنصه
المخرج: docs/settings-<app>.csv  (app, source, screen, title, key, kind, default, evidence)
"""
import csv
import pathlib
import re
import xml.etree.ElementTree as ET

APPS = [
    ('anamuslim', '/downloads/anaslim-decoded', 'أنا مسلم'),
    ('abdoquran', '/downloads/quran-decoded', 'مصحف عبد الباسط'),
]
AND = '{http://schemas.android.com/apk/res/android}'
OUTDIR = pathlib.Path('/home/sandbox/daftari/docs')


def load_strings(base: pathlib.Path):
    d = {}
    for p in sorted(base.glob('res/values*/strings.xml')):
        try:
            root = ET.parse(p).getroot()
        except Exception:
            continue
        for s in root.findall('string'):
            n = s.get('name')
            if not n or n in d:
                continue
            t = ''.join(s.itertext()).strip()
            if t:
                d[n] = t
    return d


def ar(s, strings):
    if not s:
        return ''
    if s.startswith('@string/'):
        return strings.get(s[8:], s[8:])
    return s


def main():
    for app_id, path, app_name in APPS:
        base = pathlib.Path(path)
        strings = load_strings(base)
        rows = []
        # ١) PreferenceScreen
        for f in sorted((base / 'res/xml').glob('pref_*.xml')):
            try:
                root = ET.parse(f).getroot()
            except Exception:
                continue
            for node in root.iter():
                tag = node.tag.split('}')[-1]
                if tag in ('PreferenceScreen', 'PreferenceCategory'):
                    continue
                title = ar(node.get(AND + 'title'), strings)
                if not title:
                    continue
                rows.append({
                    'app': app_name,
                    'source': 'res/xml/%s' % f.name,
                    'screen': f.stem,
                    'title': title,
                    'key': node.get(AND + 'key') or '',
                    'kind': tag,
                    'default': node.get(AND + 'defaultValue') or '',
                    'summary': ar(node.get(AND + 'summary'), strings),
                })
        # ٢) تخطيطات الإعدادات
        for lay in sorted((base / 'res/layout').glob('*.xml')):
            stem = lay.stem
            if not re.search(r'(setting|pref|config|general|option)', stem, re.I):
                continue
            try:
                txt = lay.read_text(encoding='utf-8', errors='ignore')
            except Exception:
                continue
            for m in re.finditer(r'android:(text|title|summary)="@string/([A-Za-z0-9_]+)"', txt):
                v = strings.get(m.group(2), '')
                if not v or not re.search(r'[\u0600-\u06FF]', v) or len(v) > 80:
                    continue
                rows.append({
                    'app': app_name,
                    'source': 'res/layout/%s.xml' % stem,
                    'screen': stem,
                    'title': v,
                    'key': '',
                    'kind': 'layout-label',
                    'default': '',
                    'summary': '',
                })
        # شيل التكرار (نفس النص + نفس المصدر)
        seen = set()
        uniq = []
        for r in rows:
            k = (r['source'], r['title'])
            if k in seen:
                continue
            seen.add(k)
            uniq.append(r)
        out = OUTDIR / ('settings-%s.csv' % app_id)
        with open(out, 'w', encoding='utf-8', newline='') as fh:
            w = csv.DictWriter(fh, fieldnames=['app', 'source', 'screen', 'title', 'key', 'kind', 'default', 'summary'])
            w.writeheader()
            w.writerows(uniq)
        print(app_id, 'rows', len(uniq), 'from pref files',
              len([r for r in uniq if r['source'].startswith('res/xml')]))


if __name__ == '__main__':
    main()
