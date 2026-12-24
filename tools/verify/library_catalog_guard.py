#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «كل ملف كتاب له سجل في الكتالوج».

٢٤ ديسمبر ٢٠٢٦ — الجرد طلّع إن الكتالوج بيسجّل **ملف واحد لكل كتاب**، والكتب الكبيرة
مقسّمة أجزاء: فتح الباري ٤ أجزاء، المغني والبداية والمجموع جزئين. النتيجة: **٦ ملفات
(٦٩ ميجا) موجودة في الحزمة وما حدش يقدر يوصلها**، والقارئ بيفتح `library/books/<file>`
من الكتالوج — يعني فتح الباري بيتفتح منه جزء من أربعة.

الحارس بيقيس الحقيقة على القرص: أي `library/books/*.jsonl` مالهوش سجل كتالوج = فشل.
وكمان: أي كتاب `kind=matn_sharh` وفيه سجل بلا `sharh` = فشل (قاعدة «مفيش متن بلا شرحه»).

    python3 tools/verify/library_catalog_guard.py --content /tmp/daftari-data
    python3 tools/verify/library_catalog_guard.py --selftest
"""
import glob
import json
import os
import sys
import tempfile


# ٢٤ ديسمبر ٢٠٢٦ — **دَين مكتوب، مش صفر.** الـ٦ دول أجزاء تانية لكتب الكتالوج بيسجّل
# جزءها الأول بس؛ القارئ لسه بيفتح `file` واحد. مسجّلين هنا عشان الحارس يمنع **جديد**
# ويحسب القديم، لحد ما القارئ يتعلّم `parts[]` (بند بعد التسميع).
BASELINE_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'library_parts_baseline.txt')


def load_baseline():
    try:
        return set(l.strip() for l in open(BASELINE_FILE, encoding='utf-8') if l.strip() and not l.startswith('#'))
    except Exception:
        return set()


def scan(content):
    books_dir = os.path.join(content, 'library', 'books')
    cat_path = os.path.join(content, 'library2', 'catalog.json')
    if not os.path.isdir(books_dir) or not os.path.isfile(cat_path):
        return None, ['CONTENT_MISSING %s' % content]
    cat = json.load(open(cat_path, encoding='utf-8'))
    known = set()
    for _k, v in (cat.get('books') or {}).items():
        f = v.get('file') or v.get('_file') or ''
        if f:
            known.add(os.path.basename(f))
    files = sorted(os.path.basename(p) for p in glob.glob(os.path.join(books_dir, '*.jsonl')))
    base = load_baseline()
    bad, debt = [], []
    for f in files:
        if f in known:
            continue
        (debt if f in base else bad).append('NO_CATALOG_ENTRY %s' % f)
    # قاعدة المتن/الشرح
    for bid, v in (cat.get('books') or {}).items():
        if v.get('kind') != 'matn_sharh':
            continue
        f = v.get('file') or v.get('_file') or ''
        p = os.path.join(books_dir, os.path.basename(f))
        if not os.path.isfile(p):
            bad.append('MATN_SHARH_FILE_MISSING %s (%s)' % (bid, f))
            continue
        n = empty = 0
        with open(p, encoding='utf-8') as fh:
            for i, line in enumerate(fh):
                if not line.strip():
                    continue
                if i == 0:
                    continue          # الترويسة
                o = json.loads(line)
                n += 1
                if not (o.get('sharh') or '').strip():
                    empty += 1
        if empty:
            bad.append('MATN_WITHOUT_SHARH %s records=%d empty=%d' % (bid, n, empty))
    return {'files': len(files), 'catalog': len(known), 'books': len(cat.get('books') or {}), 'debt': debt}, bad


def main(argv):
    if '--selftest' in argv:
        d = tempfile.mkdtemp()
        os.makedirs(os.path.join(d, 'library', 'books'))
        os.makedirs(os.path.join(d, 'library2'))
        open(os.path.join(d, 'library', 'books', 'a.001.jsonl'), 'w', encoding='utf-8').write('{"book":"a"}\n{"text":"x","sharh":"y"}\n')
        open(os.path.join(d, 'library', 'books', 'orphan.001.jsonl'), 'w', encoding='utf-8').write('{"book":"o"}\n{"text":"x"}\n')
        json.dump({'books': {'a': {'file': 'a.001.jsonl', 'kind': 'matn_sharh'},
                             'm': {'file': 'a.001.jsonl', 'kind': 'matn_sharh'}}},
                  open(os.path.join(d, 'library2', 'catalog.json'), 'w', encoding='utf-8'), ensure_ascii=False)
        stats, bad = scan(d)
        has_orphan = any('orphan.001.jsonl' in b for b in bad)
        print('LIBRARY_CATALOG_SELFTEST=%s (التقط %d: %s)'
              % ('OK' if has_orphan else 'FAIL', len(bad), ' · '.join(bad[:3])))
        return 0 if has_orphan else 1
    content = None
    if '--content' in argv:
        content = argv[argv.index('--content') + 1]
    if not content:
        # الافتراضي في الـCI: المحتوى بيتنسخ جوّه `app/src/main/assets` قبل الحوارس.
        here = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
        content = os.path.join(here, 'app', 'src', 'main', 'assets')
        if not os.path.isdir(os.path.join(content, 'library', 'books')):
            print('LIBRARY_CATALOG_SKIP: المحتوى مش موجود في %s (بيتنسخ في جوب البناء)' % content)
            return 0
    stats, bad = scan(content)
    if stats is None:
        print('LIBRARY_CATALOG_FAIL %s' % (bad[0] if bad else '?'))
        return 1
    print('LIBRARY_CATALOG files=%d catalog_files=%d books=%d violations=%d known_debt=%d'
          % (stats['files'], stats['catalog'], stats['books'], len(bad), len(stats.get('debt') or [])))
    for d in (stats.get('debt') or [])[:10]:
        print('  LIBRARY_CATALOG_DEBT %s (مسجّل في البيسلاين)' % d)
    for b in bad[:30]:
        print('  LIBRARY_CATALOG_BAD %s' % b)
    if bad:
        print('LIBRARY_CATALOG_GATE=FAILED')
        return 1
    print('LIBRARY_CATALOG_GATE=OK')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
