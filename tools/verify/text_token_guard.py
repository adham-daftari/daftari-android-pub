#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «توكن النص مش تعبئة».

٢٤ ديسمبر ٢٠٢٦ — المراجع البصري قال إن `PrayFidya` خدت خلفية `#6E5410`. `GOLD_INK`
اتعرّف **توكن نص** (ذهببي مغمّق للقراءة على الورق)، فاستخدامه خلفيةً أو تعبئةً بيعكس
الدور: النص اللي فوقه بيبقى هو اللي بيقع.

حارس البكسل بيمسك الأثر **بعد** ما يحصل. الحارس ده بيمنعه: أي توكن معرَّف كنص ممنوع
يظهر في موضع مش موضع لون نص.

المواضع المسموحة: `B2.t(` · `Sys.text(` · `text(` · `setTextColor(` · `textColor =`
· `titleColor =` · `hintTextColor`.
أي موضع تاني (background · setBackgroundColor · tint · Paint.color · fill) = مخالفة.

    python3 tools/verify/text_token_guard.py            # فحص الشجرة
    python3 tools/verify/text_token_guard.py --selftest # إثبات إن الحارس أحمر فعلًا
"""
import glob
import os
import re
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app', 'src', 'main', 'java')

# توكنات معرَّفة **كنص**. أي إضافة هنا لازم يكون سببها مكتوب.
TEXT_TOKENS = [
    'GOLD_INK',   # ذهبي-نص على الورق
    'GOLD_TXT',   # نفس الدور، الاسم القديم في Sys
]

TEXT_POSITION = (
    'B2.t(', 'Sys.text(', 'text(ctx', 'setTextColor(', 'textColor =',
    'titleColor =', 'hintTextColor', 'tintText',
)


def _statements(lines):
    """بيجمّع السطور اللي بتعمل جملة واحدة (الأقواس لسه مفتوحة) — وإلا موضع النص
    اللي على سطر والتوكن على اللي بعده بيتقرا غلط."""
    buf, depth, start = [], 0, 0
    for i, line in enumerate(lines, 1):
        if not buf:
            start = i
        buf.append(line)
        depth += line.count('(') - line.count(')')
        if depth <= 0:
            yield start, ' '.join(x.strip() for x in buf)
            buf, depth = [], 0
    if buf:
        yield start, ' '.join(x.strip() for x in buf)


def scan(root=SRC):
    bad = []
    for f in glob.glob(os.path.join(root, '**', '*.kt'), recursive=True):
        try:
            text = open(f, encoding='utf-8').read()
        except Exception:
            continue
        # الكومنتات بتتشال قبل الفحص: سطر بيشرح «ممنوع GOLD_INK كخلفية» مش مخالفة.
        text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
        lines = [l for l in text.split('\n') if not l.strip().startswith('//')]
        for i, stmt in _statements(lines):
            for tok in TEXT_TOKENS:
                if not re.search(r'\b' + tok + r'\b', stmt):
                    continue
                if re.search(r'\b(val|var)\s+[A-Z][A-Z0-9_]*\s*=', stmt):
                    continue
                if not any(p in stmt for p in TEXT_POSITION):
                    bad.append((os.path.relpath(f, root), i, stmt[:110]))
    return bad


def main(argv):
    if '--selftest' in argv:
        d = tempfile.mkdtemp()
        os.makedirs(os.path.join(d, 'x'))
        open(os.path.join(d, 'x', 'Bad.kt'), 'w', encoding='utf-8').write(
            'fun f() {\n'
            '  card.background = round(ctx, B2.GOLD_INK, 8)\n'
            '  v.setBackgroundColor(DesignTokens.GOLD_TXT)\n'
            '  v.addView(B2.t(ctx, "x", 12f, B2.GOLD_INK))\n'
            '  // background = GOLD_INK في كومنت مش مخالفة\n'
            '}\n')
        bad = scan(d)
        ok = len(bad) == 2 and all('Bad.kt' in b[0] for b in bad)
        print('TEXT_TOKEN_SELFTEST=%s (التقط %d مخالفة من ٢ مزروعة)' % ('OK' if ok else 'FAIL', len(bad)))
        return 0 if ok else 1
    bad = scan()
    print('TEXT_TOKEN_USES bad=%d' % len(bad))
    for f, i, s in bad[:20]:
        print('  TEXT_TOKEN_AS_FILL %s:%d %s' % (f, i, s))
    if bad:
        print('TEXT_TOKEN_GATE=FAILED — توكن نص مستخدم تعبئة/خلفية (%d)' % len(bad))
        return 1
    print('TEXT_TOKEN_GATE=OK — كل توكنات النص في مواضع نص')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
