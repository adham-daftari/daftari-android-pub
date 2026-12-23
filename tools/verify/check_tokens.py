#!/usr/bin/env python3
"""حارس: الأربعة (كحلي · كريمي · ذهبي · لازوردي) متعرّفين في أكتر من ملف، ولازم يتطابقوا.

٢٣ ديسمبر ٢٠٢٦ — الحالة اللي اتقاست: `design_tokens.xml` · `DesignTokens.kt` · `Tokens.kt` ·
`colors.xml` كلهم بيعرّفوا نفس الألوان، و`Tokens.CREAM` كان `#FAF7F1` بينما التلاتة التانية
`#F8F1E0`. أربع مصادر لقيمة واحدة = لونين مختلفين على شاشتين جنب بعض، ومحدش بياخد باله.

القاعدة: `design_tokens.xml` هو **المصدر**، والباقي لازم يطابقه بالحرف. أي انحراف = فشل.
"""
import re
import sys
import tempfile
import os

XML = 'app/src/main/res/values/design_tokens.xml'
DT = 'app/src/main/java/com/daftari/app/ui/design/DesignTokens.kt'
TK = 'app/src/main/java/com/daftari/app/ui/design/Tokens.kt'

# الاسم في XML -> (اسم الحقل في DesignTokens.kt، اسم الحقل في Tokens.kt أو None)
PAIRS = {
    'c_bg':     ('BG',    'NAVY'),
    'c_card':   ('CARD',  'CREAM'),
    'c_gold':   ('GOLD',  'GOLD'),
    'c_ink':    ('INK',   None),
    'c_ink2':   ('INK2',  None),
    'c_lapis':  ('LAPIS', None),
    'c_cream2': ('CREAM2', None),
    'c_emerald': ('EMERALD', 'EMERALD'),
    'c_accent': ('ACCENT', None),
}


def xml_colors(path=XML):
    s = open(path, encoding='utf-8').read()
    return {m.group(1): m.group(2).upper().lstrip('#')
            for m in re.finditer(r'<color name="([^"]+)">#([0-9A-Fa-f]{6,8})</color>', s)}


def kt_colors(path, names):
    s = open(path, encoding='utf-8').read()
    out = {}
    for n in names:
        if n is None:
            continue
        m = re.search(r'val\s+' + n + r'\s*=\s*0x([0-9A-Fa-f]{8})\.toInt\(\)', s)
        if m:
            v = m.group(1).upper()
            out[n] = v[2:] if v.startswith('FF') else v  # ألفا كاملة = نفس الستة
    return out


def check(xml_path=XML, dt_path=DT, tk_path=TK):
    x = xml_colors(xml_path)
    dt = kt_colors(dt_path, [p[0] for p in PAIRS.values()])
    tk = kt_colors(tk_path, [p[1] for p in PAIRS.values()])
    bad = []
    for xname, (dtname, tkname) in PAIRS.items():
        want = x.get(xname)
        if want is None:
            bad.append('%s: مش موجود في %s' % (xname, xml_path))
            continue
        if dtname not in dt:
            bad.append('%s: مش موجود في DesignTokens.kt' % dtname)
        elif dt[dtname] != want:
            bad.append('%s: DesignTokens.%s=#%s والمصدر #%s' % (xname, dtname, dt[dtname], want))
        if tkname is not None:
            if tkname not in tk:
                bad.append('%s: مش موجود في Tokens.kt' % tkname)
            elif tk[tkname] != want:
                bad.append('%s: Tokens.%s=#%s والمصدر #%s' % (xname, tkname, tk[tkname], want))
    return bad


def selftest():
    """يثبت إن الحارس أحمر فعلًا: يعدّل نسخة من ملف واحد في كل حالة ويشوف الفشل."""
    ok = True
    x = open(XML, encoding='utf-8').read()
    dt = open(DT, encoding='utf-8').read()
    tk = open(TK, encoding='utf-8').read()
    d = tempfile.mkdtemp()
    # (اسم الحالة، الملف اللي هيتعدّل، النص المعدّل)
    cases = [
        ('DesignTokens يخالف المصدر', 'dt', dt.replace('0xFFF8F1E0', '0xFFFAF7F1', 1)),
        ('Tokens يخالف المصدر', 'tk', tk.replace('0xFFF8F1E0', '0xFFFAF7F1', 1)),
        ('المصدر اتغيّر لوحده', 'xml', x.replace('#F8F1E0', '#FFFFFF', 1)),
    ]
    for name, which, mutated in cases:
        xp = os.path.join(d, 'design_tokens.xml')
        dtp = os.path.join(d, 'DesignTokens.kt')
        tkp = os.path.join(d, 'Tokens.kt')
        open(xp, 'w', encoding='utf-8').write(mutated if which == 'xml' else x)
        open(dtp, 'w', encoding='utf-8').write(mutated if which == 'dt' else dt)
        open(tkp, 'w', encoding='utf-8').write(mutated if which == 'tk' else tk)
        bad = check(xp, dtp, tkp)
        if not bad:
            print('SELFTEST FAIL — %s: الحارس عدّى وهو المفروض يفشل' % name)
            ok = False
        else:
            print('SELFTEST OK — %s: %s' % (name, bad[0]))
    if ok:
        print('TOKENS_SELFTEST=OK (٣ حالات، كل حالة بتعدّل ملف واحد وبتفشل)')
    return ok


if __name__ == '__main__':
    if '--selftest' in sys.argv:
        sys.exit(0 if selftest() else 1)
    bad = check()
    if bad:
        for b in bad:
            print('TOKENS_MISMATCH ' + b)
        print('TOKENS_GATE=FAILED — الأربعة مش متطابقين بين الملفات')
        sys.exit(1)
    print('TOKENS_GATE=OK — design_tokens.xml هو المصدر، وDesignTokens وTokens مطابقين')
