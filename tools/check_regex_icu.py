#!/usr/bin/env python3
"""بوابة ١٩: أنماط Regex في كود كوتلن لازم تكون مقبولة عند ICU (محرّك أندرويد)، مش عند JVM بس.

الحالة اللي وقعت فعلًا: `Regex("\\{\\{[^}]*}}")` — آخر `}}` بره أي character class،
و`}` مش متعمولها escape ومش قافلة كوانتتيفر → ICU بيرمي U_REGEX_RULE_SYNTAX
→ <clinit> بيفشل → الكلاس كله يموت → تاب الأذكار وتاب السبحة يقفلوا في صمت.

اللي بيتفحص (بعد فك escapes الكوتلن، يعني النمط اللي بيوصل للمحرّك فعلًا):
  • `}` أو `{` بره character class ومش جزء من كوانتتيفر {n,m} ومش `\\p{...}` → مخالفة.
  • `}` جوّه character class مش مخالفة: ICU بيقبلها، وده مُثبت في اختبار المستخدم
    (`\\{\\{[^}]*\\}\\}` رجّع U_REGEX_NO_ERROR).

الاستخدام: check_regex_icu.py <source-root> [...]
كود الخروج 1 لو فيه مخالفة.
"""
import os
import re
import sys

QUANT = re.compile(r'\{\d+(,\d*)?\}')
PROP = re.compile(r'\\[pPx]\{')


def kt_files(root):
    for dirpath, _, files in os.walk(root):
        for fn in files:
            if fn.endswith('.kt'):
                yield os.path.join(dirpath, fn)


def regex_literals(src):
    """(offset, النص الحرفي كما في السورس) لكل Regex("...") بنص حرفي."""
    out = []
    i = 0
    needle = 'Regex("'
    while True:
        i = src.find(needle, i)
        if i < 0:
            return out
        start = i + len(needle)
        j = start
        buf = []
        while j < len(src):
            c = src[j]
            if c == '\\' and j + 1 < len(src):
                buf.append(src[j:j + 2])
                j += 2
                continue
            if c == '"' or c == '\n':
                break
            buf.append(c)
            j += 1
        if j < len(src) and src[j] == '"':
            out.append((start, ''.join(buf)))
        i = start


def decode_kt(raw):
    """يفك escapes الكوتلن: \\\\ -> \\ ، \\" -> " ، \\uXXXX -> حرف ، \\n -> سطر جديد."""
    out = []
    i = 0
    while i < len(raw):
        c = raw[i]
        if c == '\\' and i + 1 < len(raw):
            n = raw[i + 1]
            if n == '\\':
                out.append('\\'); i += 2; continue
            if n == '"':
                out.append('"'); i += 2; continue
            if n == 'n':
                out.append('\n'); i += 2; continue
            if n == 't':
                out.append('\t'); i += 2; continue
            if n == 'r':
                out.append('\r'); i += 2; continue
            if n == '$':
                out.append('$'); i += 2; continue
            if n == 'u' and i + 6 <= len(raw):
                try:
                    out.append(chr(int(raw[i + 2:i + 6], 16)))
                    i += 6
                    continue
                except ValueError:
                    pass
            out.append(c); i += 1; continue
        out.append(c)
        i += 1
    return ''.join(out)


def violations(pat):
    """يرجّع قائمة (offset, char) لأقواس غير متهرّبة بره character class."""
    bad = []
    depth = 0
    i = 0
    n = len(pat)
    while i < n:
        c = pat[i]
        if c == '\\':
            m = PROP.match(pat, i)
            if m:
                close = pat.find('}', m.end())
                i = (close + 1) if close > 0 else m.end()
                continue
            i += 2
            continue
        if depth == 0 and c == '{':
            m = QUANT.match(pat, i)
            if m:
                i = m.end()
                continue
            bad.append((i, c))
            i += 1
            continue
        if depth == 0 and c == '}':
            bad.append((i, c))
            i += 1
            continue
        if c == '[':
            depth += 1
            i += 1
            if i < n and pat[i] == '^':
                i += 1
            if i < n and pat[i] == ']':
                i += 1
            continue
        if c == ']' and depth > 0:
            depth -= 1
        i += 1
    return bad


def main(argv):
    roots = argv[1:] or ['.']
    hits = 0
    files = 0
    pats = 0
    for root in roots:
        for path in sorted(kt_files(root)):
            files += 1
            try:
                src = open(path, encoding='utf-8', errors='replace').read()
            except OSError as e:
                print('FAIL قراءة %s: %s' % (path, e))
                hits += 1
                continue
            for off, raw in regex_literals(src):
                pats += 1
                pat = decode_kt(raw)
                bad = violations(pat)
                if bad:
                    line = src.count('\n', 0, off) + 1
                    hits += 1
                    print('FAIL %s:%d  Regex("%s")  →  %d قوس غير متهرّب خارج class'
                          % (path, line, raw, len(bad)))
    print('SCANNED_FILES=%d  REGEX_LITERALS=%d  VIOLATIONS=%d' % (files, pats, hits))
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
