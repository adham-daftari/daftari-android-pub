# -*- coding: utf-8 -*-
"""يستخرج عناصر المنتج من التطبيقات اللي المستخدم بعتها (غير المصلي) ويضيفها للسجل.

المدخل: /downloads/<app>-decoded (res/layout + res/values-ar/strings.xml + AndroidManifest.xml)
المخرج: docs/apps-elements.csv  (app, element_id, element, kind, evidence)

الطريقة: لكل تخطيط شاشة (fragment_/activity_/screen_/dialog_/sheet_/popup_) بنقرأ النصوص العربية
اللي فيه من strings.xml ونسمّي العنصر بأول نص عربي معنوي. مفيش تخمين لأسماء غير موجودة:
لو التخطيط مفيهوش ولا نص عربي، العنصر بيتسجل باسم التخطيط نفسه ومكتوب في `evidence` إنه بلا نص.
"""
import csv
import pathlib
import re
import xml.etree.ElementTree as ET

APPS = [
    ('anamuslim', '/downloads/anaslim-decoded', 'أنا مسلم'),
    ('abdoquran', '/downloads/quran-decoded', 'مصحف عبد الباسط'),
]
OUT = pathlib.Path('/home/sandbox/daftari/docs/apps-elements.csv')

SCREEN_HINT = re.compile(r'^(fragment|activity|screen|dialog|sheet|popup|page|layout)_', re.I)
DROP = re.compile(r'(item|row|cell|adapter|holder|_child|_small|_mini|_shimmer|_skeleton|_empty|_error|_loading)', re.I)


def load_strings(base: pathlib.Path):
    d = {}
    for p in sorted(base.glob('res/values*/strings.xml')):
        try:
            root = ET.parse(p).getroot()
        except Exception:
            continue
        for s in root.findall('string'):
            name = s.get('name')
            if not name:
                continue
            txt = ''.join(s.itertext()).strip()
            if txt and name not in d:
                d[name] = txt
    return d


def arabic(t: str) -> bool:
    return bool(re.search(r'[\u0600-\u06FF]', t))


def load_nav_screens(base: pathlib.Path, strings):
    """شاشات التطبيق من رسوم التنقّل (navigation) + الـmanifest، بأسمائها العربية."""
    screens = []
    navdir = base / 'res/navigation'
    if navdir.exists():
        for f in sorted(navdir.glob('*.xml')):
            try:
                root = ET.parse(f).getroot()
            except Exception:
                continue
            for fr in root.iter():
                tag = fr.tag.split('}')[-1]
                if tag not in ('fragment', 'activity', 'dialog'):
                    continue
                name = fr.get('{http://schemas.android.com/apk/res/android}name') or ''
                label = fr.get('{http://schemas.android.com/apk/res/android}label') or ''
                key = label[8:] if label.startswith('@string/') else label
                ar = strings.get(key, '')
                if not ar or not arabic(ar):
                    ar = strings.get(key.replace('_', ''), '')
                screens.append({
                    'class': name,
                    'label': ar if ar and arabic(ar) else label,
                    'from': 'navigation/%s' % f.name,
                })
    man = base / 'AndroidManifest.xml'
    if man.exists():
        txt = man.read_text(encoding='utf-8', errors='ignore')
        for m in re.finditer(r'<activity[^>]*android:name="([^"]+)"[^>]*?(?:android:label="([^"]*)")?[^>]*>', txt):
            cls, lab = m.group(1), m.group(2) or ''
            key = lab[8:] if lab.startswith('@string/') else lab
            ar = strings.get(key, '')
            screens.append({
                'class': cls,
                'label': ar if ar and arabic(ar) else (lab or cls.split('.')[-1]),
                'from': 'AndroidManifest.xml',
            })
    return screens


def camel(text: str):
    t = re.sub(r'(Fragment|Activity|Dialog|Screen|View)$', '', text or '')
    parts = re.findall(r'[A-Z]?[a-z0-9]+', t) + re.findall(r'[A-Z]{2,}', t)
    return [x.lower() for x in parts if len(x) > 2]


def tokens(text: str):
    t = re.sub(r'[\u064B-\u0652]', '', text or '')
    t = t.replace('_', ' ')
    words = re.findall(r'[\u0621-\u064A]{3,}', t)
    latin = re.findall(r'[A-Za-z]{4,}', t)
    out = set()
    for w in words:
        out.add(w)
        if w.startswith('ال') and len(w) > 4:
            out.add(w[2:])
    for w in latin:
        out.add(w.lower())
    return out


def main():
    rows = []
    for app_id, path, app_name in APPS:
        base = pathlib.Path(path)
        strings = load_strings(base)
        screens = load_nav_screens(base, strings)
        for sc in screens:
            simple = sc['class'].split('.')[-1]
            sc['tokens'] = tokens(sc['label']) | set(camel(simple)) | tokens(simple)
        layouts = sorted((base / 'res/layout').glob('*.xml'))
        seen = set()
        for lay in layouts:
            stem = lay.stem
            if not SCREEN_HINT.match(stem) or DROP.search(stem):
                continue
            try:
                txt = lay.read_text(encoding='utf-8', errors='ignore')
            except Exception:
                continue
            refs = re.findall(r'@string/([A-Za-z0-9_]+)', txt)
            prio = [r for r in refs if re.search(r'(title|header|label|tab|screen|name)', r, re.I)]
            ordered = prio + [r for r in refs if r not in prio]
            title = ''
            for r in ordered:
                v = strings.get(r, '')
                if v and arabic(v) and 3 <= len(v) <= 60:
                    title = v
                    break
            if not title:
                title = stem.replace('_', ' ')
            key = (app_id, title)
            if key in seen:
                continue
            seen.add(key)
            pay = re.search(r'(ad_|ads|reward|buy|subscribe|premium|price|rate_|donate_|iap|purchase|shop)',
                            stem + ' ' + ' '.join(refs), re.I)
            # الشاشة الأم: عائلة الموارد المشتركة (اسم الحوار + أسماء النصوص) مع اسم الشاشة
            el_tokens = tokens(stem) | tokens(' '.join(refs))
            best, best_score = None, 0
            for sc in screens:
                sc_score = len(el_tokens & sc['tokens'])
                if sc_score > best_score:
                    best, best_score = sc, sc_score
            if best and best_score >= 1:
                parent = best['label']
                parent_evidence = 'عائلة موارد مشتركة: %s · %d كلمة' % (best['from'], best_score)
            else:
                parent = ''
                parent_evidence = 'مفيش شاشة أم — محتاج شاشة مقترحة'
            rows.append({
                'parent_screen': parent,
                'parent_evidence': parent_evidence,
                'kind': 'إعلان أو دفع — لا يُنقل' if pay else 'عنصر',
                'app': app_name,
                'app_id': app_id,
                'element_id': '%s:%s' % (app_id, stem),
                'element': title,
                'layout': stem,
                'strings_refs': len(refs),
                'evidence': 'res/layout/%s.xml · %d @string · %s' % (
                    stem, len(refs), 'نص من strings.xml' if title != stem.replace('_', ' ') else 'بلا نص عربي — الاسم من التخطيط'),
            })
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT, 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, fieldnames=['app', 'app_id', 'element_id', 'element', 'kind', 'layout',
                                          'parent_screen', 'parent_evidence', 'strings_refs', 'evidence'])
        w.writeheader()
        w.writerows(rows)
    per = {}
    for r in rows:
        per[r['app']] = per.get(r['app'], 0) + 1
    print('elements', len(rows), per)


if __name__ == '__main__':
    main()
