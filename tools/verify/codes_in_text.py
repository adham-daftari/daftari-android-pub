#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""أكواد بنود وكلمات إنجليزية في النصوص اللي بتترسم.

٢٤ ديسمبر ٢٠٢٦ — المطلوب كان قياس مش رأي: كام عنوان ظاهر فيه كود بند (`SYS-28`)،
وكام نص ظاهر فيه كلمة إنجليزية جوّه جملة عربية (`page`).

**مش بيدوّر بالعين ولا بـgrep على الملف:** بيقرا سطور الكوتلن، **بيشيل التعليقات**
(سطرية وبلوك)، وبيطلّع **نصوص السترنج** بس — يعني اللي ممكن يتعرض، مش أسماء متغيّرات
ولا تعليقات.

كل نتيجة بتتصنّف:
  VISIBLE  — النص على سطر نداء عرض (addView · text = · setText · title( · LibRow( · goldPill …)
  CODE     — النص على سطر مقارنة/مفتاح/لوج (`==` · `startsWith` · `Log.` · `put(` · `key`)
اللي مش واضح بيتحط AMBIGUOUS — ومعاه السطر كامل عشان الحكم يبقى على قراءة.

الاستخدام: codes_in_text.py [--root app/src/main/java] [--json]
"""
import argparse
import io
import json
import os
import re
import sys

FEATURE_CODE = re.compile(r'\b[A-Z][A-Z0-9]{1,7}-\d{1,4}\b')
# ٢٤ ديسمبر ٢٠٢٦ — التصنيف اللي بيفرق بين تلات حاجات مختلفة:
#   CODE      كود بند (SYS-28) — اللي البند بيمنعه في العناوين الظاهرة.
#   ACRONYM   اختصار/اسم علم لاتيني (OFL · JSON · PDF · QR · KFGQPC) — اسم مش كلمة.
#   LATIN     كلمة إنجليزية عادية جوّه جملة عربية (page · book · advanced) — ده العيب.
ASCII_WORD = re.compile(r'[A-Za-z]{2,}')
INTERP = re.compile(r'\$\{[^}]*\}|\$[A-Za-z_][A-Za-z0-9_]*')
ARABIC = re.compile(r'[\u0600-\u06FF]')

# نداءات عرض: لو النص جوه واحد منها، ده نص بيترسم.
SHOW_CALLS = (
    'addView(', 'setText(', '.text =', 'title(', 'Ui.muted(', 'Ui.button(',
    'LibRow(', 'goldPill(', 'note(', 'section(', 'muted(', 'creamText(',
    'Toast', 'setTitle(', 'contentDescription', 'hint =', 'label =',
    'TextView(', 'setContentText(', 'setMessage(',
)
# سياقات كود: النص هنا مفتاح أو مقارنة أو لوج، مش معروض.
CODE_CONTEXT = (
    '==', '!=', 'startsWith(', 'endsWith(', 'contains(', 'Log.', 'TAG',
    'put(', 'optString(', 'getString(', 'key =', 'when (', 'match(', 'regex',
    'route', 'Route', 'id =', 'prefs', 'Prefs', 'extra', 'EXTRA_', 'Intent(',
    'putExtra', 'commit(', 'apply()', 'toLowerCase', 'equals(',
)


def strip_comments(text):
    """يشيل تعليقات الكوتلن ويسيب النصوص زي ما هي، ويحافظ على أرقام السطور."""
    out = []
    i = 0
    n = len(text)
    state = 'code'
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ''
        if state == 'code':
            if c == '/' and nxt == '/':
                state = 'line_comment'
                i += 2
                continue
            if c == '/' and nxt == '*':
                state = 'block_comment'
                i += 2
                continue
            if c == '"':
                if text[i:i + 3] == '"""':
                    state = 'raw'
                    out.append('"""')
                    i += 3
                    continue
                state = 'str'
                out.append('"')
                i += 1
                continue
            out.append(c)
            i += 1
        elif state == 'line_comment':
            if c == '\n':
                state = 'code'
                out.append(c)
            i += 1
        elif state == 'block_comment':
            if c == '*' and nxt == '/':
                state = 'code'
                i += 2
                continue
            if c == '\n':
                out.append(c)
            i += 1
        elif state == 'str':
            out.append(c)
            if c == '\\':
                if i + 1 < n:
                    out.append(text[i + 1])
                i += 2
                continue
            if c == '"':
                state = 'code'
            i += 1
        elif state == 'raw':
            if text[i:i + 3] == '"""':
                state = 'code'
                out.append('"""')
                i += 3
                continue
            out.append(c)
            i += 1
    return ''.join(out)


def literals_with_lines(text):
    """(السطر، النص) لكل سترنج بعد شيل التعليقات."""
    out = []
    i = 0
    n = len(text)
    line = 1
    while i < n:
        c = text[i]
        if c == '\n':
            line += 1
            i += 1
            continue
        if text[i:i + 3] == '"""':
            j = text.find('"""', i + 3)
            if j < 0:
                break
            body = text[i + 3:j]
            out.append((line, body))
            line += body.count('\n')
            i = j + 3
            continue
        if c == '"':
            j = i + 1
            buf = []
            while j < n:
                if text[j] == '\\':
                    buf.append(text[j:j + 2])
                    j += 2
                    continue
                if text[j] == '"':
                    break
                if text[j] == '\n':
                    break
                buf.append(text[j])
                j += 1
            out.append((line, ''.join(buf)))
            i = j + 1
            continue
        i += 1
    return out


def classify(source_line):
    if any(m in source_line for m in CODE_CONTEXT):
        return 'CODE'
    if any(m in source_line for m in SHOW_CALLS):
        return 'VISIBLE'
    return 'AMBIGUOUS'


def scan(root):
    hits = []
    for dirpath, _dirnames, filenames in os.walk(root):
        for fn in sorted(filenames):
            if not fn.endswith('.kt'):
                continue
            path = os.path.join(dirpath, fn)
            raw = io.open(path, encoding='utf-8', errors='replace').read()
            clean = strip_comments(raw)
            raw_lines = raw.split('\n')
            for line_no, lit in literals_with_lines(clean):
                if not lit.strip():
                    continue
                codes = FEATURE_CODE.findall(lit)
                has_ar = bool(ARABIC.search(lit))
                # `$label` مش كلمة إنجليزية معروضة — ده اسم متغيّر بيتحط مكانه قيمته.
                plain = INTERP.sub(' ', lit)
                words = ASCII_WORD.findall(plain) if has_ar else []
                acronyms = [w for w in words if w.isupper() and len(w) >= 2]
                latin = [w for w in words if not (w.isupper() and len(w) >= 2)]
                if not codes and not words:
                    continue
                src = raw_lines[line_no - 1] if 0 <= line_no - 1 < len(raw_lines) else ''
                kind = classify(src)
                hits.append({
                    'file': os.path.relpath(path, root),
                    'line': line_no,
                    'kind': kind,
                    'codes': codes,
                    'english': latin,
                    'acronyms': acronyms,
                    'text': lit.strip()[:120],
                })
    return hits


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default='app/src/main/java')
    ap.add_argument('--json', action='store_true')
    a = ap.parse_args(argv)
    hits = scan(a.root)
    visible = [h for h in hits if h['kind'] == 'VISIBLE']
    ambiguous = [h for h in hits if h['kind'] == 'AMBIGUOUS']
    code = [h for h in hits if h['kind'] == 'CODE']
    codes_vis = [h for h in visible if h['codes']]
    eng_vis = [h for h in visible if h['english']]
    acr_vis = [h for h in visible if h['acronyms']]
    print('CODES_IN_TEXT root=%s files_scanned' % a.root)
    print('CODES_IN_TEXT visible=%d · بكود بند=%d · بكلمة إنجليزية=%d · باختصار لاتيني=%d '
          '· ambiguous=%d · code=%d'
          % (len(visible), len(codes_vis), len(eng_vis), len(acr_vis), len(ambiguous), len(code)))
    for label, group in (('CODE-VIS', codes_vis), ('LATIN-VIS', eng_vis), ('ACRONYM-VIS', acr_vis)):
        for h in group:
            if label == 'CODE-VIS':
                tag = 'code=' + ','.join(h['codes'])
            elif label == 'LATIN-VIS':
                tag = 'en=' + ','.join(h['english'])
            else:
                tag = 'acr=' + ','.join(h['acronyms'])
            print('  %-11s %s:%d  %s  «%s»' % (label, h['file'], h['line'], tag, h['text']))
    if a.json:
        print(json.dumps(hits, ensure_ascii=False, indent=1))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
