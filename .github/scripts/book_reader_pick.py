#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يختار ٣ كتب من ٣ تصنيفات مختلفة، بشرط إن **ملف المتن بتاعهم موجود في الحزمة**.

المصدر هو الحزمة نفسها: `catalog.json` اللي جوّه الـAPK + قايمة ملفات
`assets/library/books/` اللي طلّعها `unzip -l`. مفيش معرّف ولا اسم مكتوب في السكربت —
لو المحتوى اتغيّر، الفحص بيتغيّر معاه.

    book_reader_pick.py <outdir>      # يقرا <outdir>/catalog.json و <outdir>/files.txt
                                      # ويكتب <outdir>/picks.txt: التصنيف|المعرّف|الملف|العنوان
"""
import json
import os
import sys


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else '.'
    cat_path = os.path.join(out, 'catalog.json')
    files_path = os.path.join(out, 'files.txt')
    picks_path = os.path.join(out, 'picks.txt')

    try:
        cat = json.load(open(cat_path, encoding='utf-8'))
    except Exception as e:
        print('PICK_FAIL catalog:', e)
        open(picks_path, 'w').close()
        return 1
    files = set()
    try:
        for line in open(files_path, encoding='utf-8'):
            t = line.strip()
            if t:
                files.add(t)
    except Exception as e:
        print('PICK_FAIL files:', e)
        open(picks_path, 'w').close()
        return 1

    books = cat.get('books') or {}
    cats = cat.get('categories') or []
    picks = []
    used = set()

    # ١) من الكتالوج: تصنيف مختلف لكل كتاب، والملف موجود فعلًا في الحزمة.
    for c in cats:
        if len(picks) >= 3:
            break
        name = c.get('name') or ('تصنيف ' + str(c.get('n')))
        for bid in (c.get('books') or []):
            if bid in used:
                continue
            b = books.get(bid)
            if not b:
                continue
            f = (b.get('file') or b.get('_file') or '').strip()
            if f and f in files:
                picks.append((name, bid, f, (b.get('title') or bid).strip()))
                used.add(bid)
                break

    # ٢) الاحتياطي: ملفات الحزمة نفسها، لو الكتالوج ما كفاش.
    if len(picks) < 3:
        for f in sorted(files):
            if len(picks) >= 3:
                break
            bid = f.split('.')[0]
            if bid in used:
                continue
            picks.append(('(من ملفات الحزمة)', bid, f, bid))
            used.add(bid)

    with open(picks_path, 'w', encoding='utf-8') as fh:
        for name, bid, f, title in picks:
            fh.write('|'.join([name, bid, f, title]) + '\n')

    print('PICKS=%d' % len(picks))
    for name, bid, f, title in picks:
        print('PICK category=%s id=%s file=%s title=%s' % (name, bid, f, title))
    return 0 if picks else 1


if __name__ == '__main__':
    sys.exit(main())
