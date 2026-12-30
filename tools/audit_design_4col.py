#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""تدقيق التصميم بالخانات الأربعة.

قرار Main (٣٠ ديسمبر ١:١٠ص): لكل شاشة قارنها بتصميمها المعتمد على أربع حاجات:
  **بلوك العنوان · الإطار الذهبي · الكروت وعمقها · العدادات والمسافات**
والناتج أربع خانات بس:
  ١ مطابق (الأربعة موجودين) · ٢ شكل عام بس (عنوان وإطار، الكروت قديمة) ·
  ٣ قديم (مفيش حاجة) · ٤ مستثنى بسبب (السبب في كلمة).
الرقم اللي بيتقال للمستخدم = **خانة ١ لوحدها**.

الطريقة (كمّية، مش بالعين): كِت التصميم في `build/blk4/B4Kit.kt` هو الحكم —
الشاشة اللي بتستدعي الكِت بنداءاته المعتمدة بتاخد العلامة، واللي بتعمل كل حاجة
بإيديها من غير الكِت بتخسرها. القياس على **جسم الشاشة نفسه** (الدالة/الكلاس)،
مش على الملف: ملف واحد فيه عشر شاشات.

الاستخدام:
    python3 tools/audit_design_4col.py --placement placement.json --out audit.csv
"""
import argparse
import csv
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'app/src/main/java')

DECL_CLASS = r'\b(?:class|object)\s+%s\b'
DECL_FUN = r'\bfun\s+%s\s*\('

# علامات الأربع خانات — كلها من كِت التصميم
TITLE = [r'\bB4\.screen\s*\(', r'\bB4\.header\s*\(']
GOLD = [r'goldBorder\s*=\s*true', r'goldBorder\s*=\s*1\b', r'B4\.goldFill\s*\(',
        r'stroke\s*=\s*[^\n]*gold', r'0xFFC9A227', r'0xFFC9A328']
CARDS = [r'\bB4\.card\s*\(']
COUNTERS = [r'\bB4\.valueBox\s*\(', r'\bB4\.circle\s*\(', r'\bB4\.bar\s*\(',
            r'\bB4\.stepper\s*\(', r'\bU\.digits\s*\(', r'\bB4\.dp\s*\(']

# أي حاجة بتقول إن دي شاشة بترسم فعلًا
IS_UI = [r'\bTextView\b', r'\bLinearLayout\b', r'\bScrollView\b', r'\bRecyclerView\b',
         r'\bsetContentView\b', r'\bonCreateView\b', r'@Composable', r'\bB4\.']

EXCLUDE = [
    (r'(?:Store|Repo|Registry|Seeder|Factory|Index|Cache|Helper|Util|Model|Dao|Db|Table)$',
     'بيانات'),
    (r'(?:Test|Probe|Audit|Diag)$', 'أداة'),
]


def kt_files():
    out = {}
    for dp, _dn, fn in os.walk(SRC):
        for f in fn:
            if f.endswith('.kt'):
                p = os.path.join(dp, f)
                try:
                    out[p] = open(p, encoding='utf-8', errors='ignore').read()
                except OSError:
                    pass
    return out


def body_after(text, start):
    """من موضع البداية لحد القوس اللي بيقفل الكتلة — بميزان أقواس مع احترام النصوص."""
    i = text.find('{', start)
    if i < 0:
        # دالة بتعبير واحد (بلا أقواس) — ناخد لحد آخر السطر
        j = text.find('\n', start)
        return text[start:j if j > 0 else len(text)]
    depth = 0
    k = i
    n = len(text)
    while k < n:
        c = text[k]
        if c == '"':
            k += 1
            while k < n and text[k] != '"':
                if text[k] == '\\':
                    k += 1
                k += 1
        elif c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                return text[i:k + 1]
        k += 1
    return text[i:]


DECL_ANY = re.compile(r'\b(?:class|object|fun)\s+([A-Za-z_][A-Za-z0-9_]*)')


def build_index(files):
    """اسم التعريف ← (ملف، موضعه) — مسحة واحدة على الشجرة كلها."""
    idx = {}
    for p, t in files.items():
        for m in DECL_ANY.finditer(t):
            idx.setdefault(m.group(1), (p, m.start()))
    return idx


def find_decl(files, idx, sid):
    """(ملف، جسم) لأول تعريف للشاشة — كلاس أو دالة."""
    hit = idx.get(sid)
    if not hit:
        return None, None
    p, pos = hit
    return p, body_after(files[p], pos)


def has_any(body, pats):
    return any(re.search(p, body) for p in pats)


def follow_calls(files, path, body, depth=1):
    """شاشة بتنادي دالة بناء في نفس الملف — نضم جسمها (مستوى واحد)."""
    if depth <= 0:
        return body
    extra = []
    for m in re.finditer(r'\b([A-Za-z_][A-Za-z0-9_]*)\s*\(', body):
        name = m.group(1)
        if name in ('if', 'for', 'while', 'when', 'return', 'fun', 'setOnClickListener'):
            continue
        pat = re.compile(r'\bfun\s+' + re.escape(name) + r'\s*\(')
        mm = pat.search(files.get(path, ''))
        if mm:
            extra.append(body_after(files[path], mm.start()))
    return body + '\n' + '\n'.join(extra)


def classify(sid, files, idx, follow=True):
    path, body = find_decl(files, idx, sid)
    if body is None:
        return dict(screen=sid, file='', title=0, gold=0, cards=0, counters=0,
                    col=4, reason='مالهاش كود')
    if follow:
        body = follow_calls(files, path, body, 1)
    t = has_any(body, TITLE)
    g = has_any(body, GOLD)
    c = has_any(body, CARDS)
    k = has_any(body, COUNTERS)
    ui = has_any(body, IS_UI)
    reason = ''
    for pat, why in EXCLUDE:
        if re.search(pat, sid):
            reason = why
            break
    if not ui:
        return dict(screen=sid, file=path, title=+t, gold=+g, cards=+c, counters=+k,
                    col=4, reason=reason or 'بلا واجهة')
    if t and g and c and k:
        col = 1
    elif t or c:
        col = 2
    else:
        col = 3
    if reason:
        col = 4
    return dict(screen=sid, file=os.path.relpath(path, ROOT), title=+t, gold=+g,
                cards=+c, counters=+k, col=col, reason=reason)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--placement', default='/downloads/taj6/route-corpus/placement.json')
    ap.add_argument('--out', default='')
    args = ap.parse_args()
    screens = json.load(open(args.placement, encoding='utf-8'))['screens']
    files = kt_files()
    idx = build_index(files)
    rows = []
    for s in screens:
        r = classify(s['id'], files, idx)
        r['door'] = s.get('door', '')
        r['level'] = s.get('level', '')
        rows.append(r)
    from collections import Counter
    cnt = Counter(r['col'] for r in rows)
    for r in rows:
        print('%-4d %-42s %s%s%s%s  %s' % (r['col'], r['screen'], 'T' if r['title'] else '-',
              'G' if r['gold'] else '-', 'C' if r['cards'] else '-',
              'K' if r['counters'] else '-', r['reason']))
    print()
    print('المطابق(١)=%d  شكل عام(٢)=%d  قديم(٣)=%d  مستثنى(٤)=%d  الإجمالي=%d'
          % (cnt[1], cnt[2], cnt[3], cnt[4], len(rows)))
    if args.out:
        with open(args.out, 'w', encoding='utf-8', newline='') as f:
            w = csv.writer(f)
            w.writerow(['screen', 'door', 'level', 'title', 'gold', 'cards', 'counters',
                        'column', 'reason', 'file'])
            for r in rows:
                w.writerow([r['screen'], r['door'], r['level'], r['title'], r['gold'],
                            r['cards'], r['counters'], r['col'], r['reason'], r['file']])
        print('CSV: ' + args.out)


if __name__ == '__main__':
    sys.exit(main())
