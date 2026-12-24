#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «الحقول المقروءة» — كل حقل في السجل لازم قارئ يقراه، أو قرار مسجَّل.

٢٤ ديسمبر ٢٠٢٦ — **نمط متكرّر، مش حادثة.** في يوم واحد:
  • `sharh` كان بيتقرا من السجل وميتعرضش.
  • `if (tD.isEmpty()) continue` كان بيرمي ٧٢٦ كتلة شرح لوحدها.
  • `sharh_status` كان مكتوب `sharh_missing` بالحرف وهو غلط.
  • صف الصلاة كان بيختفي بـ`?: return`.
كلهم حاجة واحدة: **بيانات موجودة في السجل، والكود بيسيبها في سكوت.**

السؤال اللي بيمسكهم كلهم مرة واحدة: **إيه أسماء الحقول اللي القارئ بيقراها، وإيه
أسماء الحقول اللي في الملف؟** الحقل الموجود ومش مقروء = **أحمر**، إلا لو مسجَّل في
`tools/verify/reader-fields-baseline.txt` بقرار مكتوب (زي حقل داخلي مش للعرض).

    python3 tools/verify/reader_fields.py --books app/src/main/assets/library/books
    python3 tools/verify/reader_fields.py --selftest
"""
import argparse
import glob
import json
import os
import re
import sys

# ٢٤ ديسمبر ٢٠٢٦ — القُرّاء اللي بيفكّوا سجلات JSONL من الملفات.
READER_GLOBS = (
    'app/src/main/java/com/daftari/app/library/*.kt',
    'app/src/main/java/com/daftari/app/build/**/*.kt',
)
# مفاتيح بتتقرا بالكود من غير نص حرفي — دي مش حقول بيانات.
FIELD_RE = re.compile(r'(?:optString|getString|optInt|getInt|optBoolean|optJSONObject|optJSONArray|has)\("([A-Za-z_][A-Za-z0-9_]*)"\)')
BASELINE = 'tools/verify/reader-fields-baseline.txt'


def read_fields(globs=READER_GLOBS):
    """أسماء الحقول اللي القارئ بيقراها فعلاً من السجلات."""
    got = set()
    for pat in globs:
        for f in glob.glob(pat, recursive=True):
            try:
                src = open(f, encoding='utf-8').read()
            except Exception:
                continue
            got.update(FIELD_RE.findall(src))
    return got


def file_fields(path):
    """اتحاد مفاتيح أول ٣ سجلات + الترويسة في ملف jsonl."""
    keys = set()
    try:
        with open(path, encoding='utf-8') as fh:
            for i, line in enumerate(fh):
                if i > 3:
                    break
                line = line.strip()
                if not line:
                    continue
                try:
                    keys.update(json.loads(line).keys())
                except Exception:
                    continue
    except Exception:
        return None
    return keys


def baseline(path=BASELINE):
    out = {}
    if not os.path.isfile(path):
        return out
    for line in open(path, encoding='utf-8'):
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        field, _, why = line.partition('|')
        out[field.strip()] = why.strip()
    return out


def scan(books_dir, read=None, base=None):
    read = read if read is not None else read_fields()
    base = base if base is not None else baseline()
    files = sorted(glob.glob(os.path.join(books_dir, '*.jsonl')))
    problems = {}
    for f in files:
        keys = file_fields(f)
        if not keys:
            continue
        for k in sorted(keys):
            if k in read or k in base:
                continue
            problems.setdefault(k, []).append(os.path.basename(f))
    return len(files), problems


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    books = os.path.join(d, 'books')
    os.makedirs(books)
    open(os.path.join(books, 'b.jsonl'), 'w', encoding='utf-8').write(
        '{"book":"x","kind":"matn"}\n{"text":"م","sharh":"ش"}\n')
    read = {'book', 'kind', 'text'}
    n, p = scan(books, read=read, base={})
    ok = (list(p) == ['sharh'])
    # وبقرار مسجَّل بيعدّي
    n2, p2 = scan(books, read=read, base={'sharh': 'بيتعرض في شاشة تانية'})
    ok = ok and not p2
    print('READER_FIELDS_SELFTEST=%s (حقل غير مقروء = %s · بقرار مسجَّل = %s)'
          % ('OK' if ok else 'FAIL', list(p) or 'مفيش', list(p2) or 'مفيش'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--books', default='app/src/main/assets/library/books')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    if not os.path.isdir(a.books):
        print('READER_FIELDS SKIP — مفيش ملفات كتب على المسار %s (بتتنسخ في البناء)' % a.books)
        return 0
    read = read_fields()
    base = baseline()
    n, problems = scan(a.books, read=read, base=base)
    print('READER_FIELDS books=%d read_fields=%d baseline=%d unread=%d'
          % (n, len(read), len(base), len(problems)))
    for k, fs in sorted(problems.items()):
        print('  READER_FIELD_UNREAD %-18s في %d ملف (مثال %s)' % (k, len(fs), fs[0]))
    if problems:
        print('  سجّل القرار في %s بصيغة: الحقل|السبب' % BASELINE)
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
