#!/usr/bin/env python3
"""حارس: كل كتاب في `library2/catalog.json` لازم يكون له متن على القرص.

٢٣ ديسمبر ٢٠٢٦ — ستة تصنيفات في المكتبة كانت بتفتح على «قيد التجهيز»، والسبب مكانش
كود: الكتالوج كان بيشاور على ملفات (`usd` · `nasikh` · `tibb` · `tafsir` · `cuyun` ·
`bayan` · `qudsi`) مش موجودة في ريبو المحتوى أصلًا. نفس صنف عيب `_file` بس في الاتجاه
التاني — مرجع لملف مش في الريبو. الحارس ده بيرفض أي كتاب في الكتالوج مالوش ملف متن،
وكمان أي تصنيف من غير كتب، عشان الصنف ده ما يرجعش.

المصدر (مش قيمة من الدماغ):
  - `app/src/main/assets/library2/catalog.json` — الكتالوج اللي التطبيق بيقراه
    (`LibraryCatalog.ASSET`).
  - `app/src/main/assets/library/books/` — مكان المتون اللي القارئ بيفتحه.

الاستخدام:
  python3 tools/verify/check_catalog_files.py [--assets app/src/main/assets]
  python3 tools/verify/check_catalog_files.py --selftest   # أحمر لازم يفشل، أخضر لازم يعدّي
"""
import argparse
import glob
import json
import os
import re
import shutil
import sys
import tempfile

CATALOG = os.path.join('library2', 'catalog.json')
BOOKS = os.path.join('library', 'books')


def _stem(name):
    """`1673_fath-al-bari.001.jsonl` → `1673_fath-al-bari` (الكتاب ممكن يكون أجزاء)."""
    base = os.path.basename(name)
    base = re.sub(r'\.jsonl$', '', base)
    base = re.sub(r'\.json$', '', base)
    base = re.sub(r'\.\d{3}$', '', base)
    return base


def _records(path):
    """عدد السجلات اللي فيها متن حقيقي. أول سطر في كل `.jsonl` رأس ميتاداتا بلا `text`."""
    n = 0
    if path.endswith('.jsonl'):
        with open(path, encoding='utf-8', errors='replace') as fh:
            for line in fh:
                line = line.strip()
                if not line:
                    continue
                try:
                    rec = json.loads(line)
                except Exception:
                    continue
                if isinstance(rec, dict) and str(rec.get('text') or '').strip():
                    n += 1
    elif path.endswith('.json'):
        try:
            data = json.load(open(path, encoding='utf-8'))
        except Exception:
            return 0
        if isinstance(data, dict):
            data = data.get('items') or data.get('records') or data.get('texts') or []
        if isinstance(data, list):
            for rec in data:
                if isinstance(rec, dict) and str(rec.get('text') or '').strip():
                    n += 1
    return n


def check(assets):
    cat_path = os.path.join(assets, CATALOG)
    books_dir = os.path.join(assets, BOOKS)
    if not os.path.isfile(cat_path):
        print(f'CATALOG_GUARD FAIL — مفيش كتالوج على المسار {cat_path}')
        return 1
    catalog = json.load(open(cat_path, encoding='utf-8'))
    books = catalog.get('books') or {}
    cats = catalog.get('categories') or []
    if not books or not cats:
        print(f'CATALOG_GUARD FAIL — كتالوج فاضي: {len(books)} كتاب · {len(cats)} تصنيف')
        return 1

    missing, empty = [], []
    total = 0
    for bid, entry in books.items():
        entry = entry or {}
        name = entry.get('file') or entry.get('_file')
        if not name:
            missing.append((bid, 'مفيش حقل file ولا _file'))
            continue
        parts = sorted(glob.glob(os.path.join(books_dir, _stem(name) + '*.jsonl')))
        parts += sorted(glob.glob(os.path.join(books_dir, _stem(name) + '*.json')))
        if not parts:
            missing.append((bid, name))
            continue
        recs = sum(_records(p) for p in parts)
        if recs == 0:
            empty.append((bid, name, len(parts)))
        total += recs

    catless = []
    for cat in cats:
        ids = cat.get('books') or []
        if not ids:
            catless.append(cat.get('name') or '(بلا اسم)')
            continue
        for bid in ids:
            if bid not in books:
                missing.append((bid, f'التصنيف «{cat.get("name")}» بيشاور على كتاب مش في books'))

    print(f'CATALOG_GUARD categories={len(cats)} books={len(books)} entries={total}')
    for bid, why in missing:
        print(f'MISSING_TEXT book={bid} file={why}')
    for bid, name, n in empty:
        print(f'EMPTY_TEXT book={bid} file={name} parts={n}')
    for name in catless:
        print(f'EMPTY_CATEGORY name={name}')

    # ٢٤ ديسمبر ٢٠٢٦ — **الاتجاه التاني: كتاب في الفهرس مالوش مدخل في الكتالوج.**
    # المقيس على الحزمة المشحونة: ٥٣ كتاب في الكتالوج، ٤٥ منهم بس مربوطين بتصنيف،
    # و٨ متون معرّفها في الفهرس (`mutoon-aqida-tahawiyya`) مش معرّفها في الكتالوج
    # (`aqida-tahawiyya`). الكتاب يتلاقى في البحث وما يتلاقاش في الرفّ.
    # المدخل «كل الكتب» (`BooksListScreen.makeAll`) بيحل الوصول، والحارس ده بيمنع
    # الحالة الأوسخ: كتاب في الفهرس بلا مدخل كتالوج = بلا مؤلف وبلا رخصة وبلا مصدر.
    covered = set()
    for bid, entry in books.items():
        entry = entry or {}
        covered.add(bid)
        for k in ('file', '_file'):
            if entry.get(k):
                covered.add(_stem(entry[k]))
    orphans = []
    for path in sorted(glob.glob(os.path.join(books_dir, '*.jsonl'))):
        st = _stem(path)
        if st not in covered:
            orphans.append(st)
    for st in orphans:
        print(f'INDEX_BOOK_WITHOUT_CATALOG book={st}')

    bad = len(missing) + len(empty) + len(catless) + len(orphans)
    if bad:
        print(f'CATALOG_GUARD FAIL — {bad} عيب: {len(missing)} كتاب بلا ملف · '
              f'{len(empty)} ملف بلا متن · {len(catless)} تصنيف بلا كتب · '
              f'{len(orphans)} كتاب في الفهرس بلا مدخل كتالوج')
        return 1
    print(f'CATALOG_GUARD OK — كل كتاب في الكتالوج له متن، وكل تصنيف له كتب، '
          f'وكل كتاب في الفهرس له مدخل كتالوج ({len(covered)} معرّف مغطّى)')
    return 0


def _tree(root, catalog, files):
    os.makedirs(os.path.join(root, 'library2'), exist_ok=True)
    os.makedirs(os.path.join(root, BOOKS), exist_ok=True)
    json.dump(catalog, open(os.path.join(root, 'library2', 'catalog.json'), 'w', encoding='utf-8'),
              ensure_ascii=False)
    for name, lines in files.items():
        with open(os.path.join(root, BOOKS, name), 'w', encoding='utf-8') as fh:
            for line in lines:
                fh.write(json.dumps(line, ensure_ascii=False) + '\n')


def selftest():
    ok_cat = {'categories': [{'name': 'تصنيف', 'books': ['b1']}],
              'books': {'b1': {'title': 'كتاب', 'file': 'b1.001.jsonl'}}}
    red_cat = {'categories': [{'name': 'تصنيف', 'books': ['b1']}],
               'books': {'b1': {'title': 'كتاب', 'file': 'b1.001.jsonl'}}}
    empty_cat = {'categories': [{'name': 'تصنيف فاضي', 'books': []}], 'books': {'b1': {'file': 'b1.001.jsonl'}}}
    good_file = {'b1.001.jsonl': [{'book': 'رأس'}, {'text': 'بسم الله الرحمن الرحيم'}]}
    head_only = {'b1.001.jsonl': [{'book': 'رأس بلا متن'}]}

    cases = [
        ('أخضر: ملف موجود وفيه متن', ok_cat, good_file, 0),
        ('أحمر: الكتالوج بيشاور على ملف مش موجود', red_cat, {}, 1),
        ('أحمر: الملف موجود بس كله رأس بلا متن', red_cat, head_only, 1),
        ('أحمر: تصنيف بلا كتب', empty_cat, good_file, 1),
        # ٢٤ ديسمبر ٢٠٢٦ — الحالة اللي الحارس ده اتضاف عشانها: كتاب في الفهرس
        # (ملف jsonl) مالوش مدخل في الكتالوج، فبيتلاقى في البحث وما يتلاقاش في الرفّ.
        ('أحمر: كتاب في الفهرس بلا مدخل كتالوج', ok_cat,
         {'b1.001.jsonl': [{'book': 'رأس'}, {'text': 'بسم الله'}],
          'orphan.001.jsonl': [{'book': 'رأس'}, {'text': 'بسم الله'}]}, 1),
    ]
    bad = 0
    for label, cat, files, want in cases:
        root = tempfile.mkdtemp(prefix='catalog-guard-')
        try:
            _tree(root, cat, files)
            rc = check(root)
        finally:
            shutil.rmtree(root, ignore_errors=True)
        got = 0 if rc == 0 else 1
        mark = 'OK' if got == want else 'WRONG'
        print(f'SELFTEST {mark} — {label} (متوقع {"أخضر" if want == 0 else "أحمر"} · طلع {"أخضر" if got == 0 else "أحمر"})')
        if got != want:
            bad += 1
    if bad:
        print(f'SELFTEST FAIL — {bad} حالة من {len(cases)}')
        return 1
    print(f'SELFTEST OK — {len(cases)} حالة، الحارس بيمسك الحمرا وبيسيب الأخضر')
    return 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--assets', default='app/src/main/assets')
    ap.add_argument('--selftest', action='store_true')
    args = ap.parse_args()
    if args.selftest:
        return selftest()
    return check(args.assets)


if __name__ == '__main__':
    sys.exit(main())
