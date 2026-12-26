#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حكم واحد على كتاب مفتوح: هل النص اللي على الشاشة هو **نص الكتاب نفسه**؟

الطريقة (اتغيّرت بعد جولة `51923433378`): بناخد نصوص الشجرة الظاهرة، وبنطابقها على
**أول ٦٠ سجل في ملف الكتاب** — أول ٢٥ حرف بعد التطبيع. الطريقة القديمة كانت بتختار
«أطول سجل» كماركر، والسجل ده ممكن يكون تحت الشاشة (uiautomator بيطلّع الظاهر بس)،
فالفحص يقول فشل والقارئ شغال. المطابقة دي مش بتعتمد على أي سجل معيّن.

    book_reader_check.py <outdir> <n> <file>

بيطبع: `CHECK n=.. matched=.. blocks=.. chars=.. rendered=.. visible=.. verdict=PASS|FAIL`
"""
import json
import os
import re
import sys
import zipfile
import xml.etree.ElementTree as ET

DIGITS = re.compile(r'[\u0660-\u0669\u06f0-\u06f9]')
TASHKEEL = re.compile(r'[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed]')
SPACES = re.compile(r'\s+')
LATIN = {ord('٠') + i: ord('0') + i for i in range(10)}
LATIN.update({ord('۰') + i: ord('0') + i for i in range(10)})


def norm(s):
    s = s.translate(LATIN)
    s = TASHKEEL.sub('', s)
    return SPACES.sub(' ', s).strip()


def records_from_apk(apk, book_file, limit=60):
    try:
        with zipfile.ZipFile(apk) as z:
            raw = z.read('assets/library/books/' + book_file)
    except Exception as e:
        return [], 'read:%s' % e
    out = []
    for i, line in enumerate(raw.decode('utf-8', 'replace').split('\n')):
        if i == 0 or not line.strip():
            continue
        try:
            t = (json.loads(line).get('text') or '').strip()
        except Exception:
            continue
        if len(t) >= 20:
            out.append(norm(t))
        if len(out) >= limit:
            break
    return out, ''


def tree_texts(path):
    out = []
    try:
        root = ET.parse(path).getroot()
    except Exception as e:
        return out, 'parse:%s' % e
    for x in root.iter('node'):
        t = (x.get('text') or '').strip()
        if t:
            out.append(t)
    return out, ''


def main():
    out = sys.argv[1]
    n = sys.argv[2]
    book_file = sys.argv[3]
    apk = os.path.join('apk', 'app-debug.apk')

    recs, rerr = records_from_apk(apk, book_file)
    texts, terr = tree_texts(os.path.join(out, 'book%s.xml' % n))

    rendered = visible = -1
    try:
        for line in open(os.path.join(out, 'book%s.log' % n), encoding='utf-8'):
            if 'READER_LINES' in line:
                m1 = re.search(r'rendered=(\d+)', line)
                m2 = re.search(r'visible=(\d+)', line)
                if m1:
                    rendered = int(m1.group(1))
                if m2:
                    visible = int(m2.group(1))
    except Exception:
        pass

    # كل نص في الشجرة أطول من ٢٥ حرف بيتطابق على أي سجل من أول ٦٠ سجل.
    matched = 0
    for t in texts:
        nt = norm(t)
        if len(nt) < 25:
            continue
        head = nt[:25]
        for r in recs:
            if r.startswith(head) or head in r[:120]:
                matched += 1
                break

    blocks = [t for t in texts if len(t) >= 30]
    chars = sum(len(t) for t in blocks)
    ok = matched >= 1 and rendered > 0 and len(blocks) >= 1
    print('CHECK n=%s records=%d matched=%d blocks=%d chars=%d rendered=%d visible=%d rec_err=%s tree_err=%s verdict=%s'
          % (n, len(recs), matched, len(blocks), chars, rendered, visible,
             (rerr or '-'), (terr or '-'), 'PASS' if ok else 'FAIL'))
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
