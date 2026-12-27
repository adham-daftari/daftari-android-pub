#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: الذهبي ممنوع يكون **لون نص** — النص الذهبي على الورق ٢٫١٥:١.

٢٥ ديسمبر ٢٠٢٦ — العيب ده اتصلح في `CourseFragment` وبعده ظهر تاني في ديالوج
«عن الطبعة» في `mushaf-selector` (`#C9A227` على `#F8F1E0` = ٢٫١٥:١). **اتصلح في
شاشة واتساب في التانية**، والسبب إن التلاتة اللي كانوا موجودين مش بيمسكوه:

  · `palette_guard.py` — قايمة ألوان مسموحة، و`C9A227` لون هوية فبيعدّي.
  · `check_color_names.py` — اسم المورد يطابق قيمته، ومش شايف الخلفية.
  · `text_token_guard.py` — بيمنع **العكس** (توكن نص يتحوّل تعبئة).

**القاعدة:** أي `setTextColor(` · `setHintTextColor(` · `textColor =` · `titleColor =` ·
`hintTextColor =` **الوسيط بتاعه** ذهبي خام (`C9A227`) أو ذهبي-باهت (`8D6A18`، ٤٫٤٣
على الورق — تحت ٤٫٥) = مخالفة.

**الحكم على وسيط النداء مش على السطر.** `setTextColor(INK); background = GOLD`
سطر سليم — الذهبي فيه خلفية مش نص. الحارس الأول اللي بيبص على السطر كله بيفشل عليه،
وحارس بيفشل على كود سليم بيتشال بعد أسبوع.

**الاستثناء بيتكتب على السطر نفسه:** `// gold-on-dark: <السبب>` — يعني النص ده على
كحلي (٧٫٧٢:١) مش على ورق. الاستثناء لازم يكون **مكتوب ومقروء**، مش صمت.

الاستخدام: python3 tools/verify/gold_text_guard.py [--selftest]
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app/src/main/java')

# ذهبي خام أو باهت: مش مناسب نصًا على ورق.
BAD = re.compile(r'(#?C9A227|c_c9a227|8D6A18|c_gold_dim|'
                 r'(?<![A-Za-z_0-9])(GOLD|GOLD2|GOLD_DIM|BADGE)(?![A-Za-z_0-9])|'
                 r'R\.color\.c_gold\b|R\.color\.gold\b)', re.I)
# النسخ المخصّصة للنص: مسموحة.
GOOD = re.compile(r'(GOLD_INK|c_gold_ink|6E5410)', re.I)
# ٢٧ ديسمبر ٢٠٢٦ — استثناء «الذهب على كحلي» اتشال بقرار المستخدم: الذهب مش بيكتب على أي
# خلفية. اللي باقي استثناء واحد **معدود ومكتوب**: `// gold-ok: <السبب>` — وبيتطبّع عدده
# في آخر كل تشغيل عشان الاستثناءات ما تبقاش صامتة.
ALLOW = re.compile(r'gold-ok\s*:\s*\S', re.I)

CALLS = ('setTextColor(', 'setHintTextColor(')
PROPS = ('textColor =', 'titleColor =', 'hintTextColor =')

# ٢٧ ديسمبر ٢٠٢٦ — **العيب اللي الحارس كان بيقوله OK عليه وهو موجود على الشاشة.**
# `tv(ctx, "عنوان", 14f, GOLD)` · `txt(name, 14f, R.color.gold, true)` ·
# `cardHeader(..., titleGold = true)` · `ChevronLeft(ctx, getColor(R.color.gold), 16)`
# كلهم ذهبي بيترسم على الشاشة، ومفيش ولا واحد فيهم `setTextColor`. الحارس كان
# بيعدّي الشاشة خضرا واللقطة فيها ٢٢٧ بكسل ذهبي في الهيدر. القاعدة: أي دالة بتبني
# نص أو سهم وبتاخد اللون كوسيط = نداء نص، ويتقاس بنفس المسطرة.
TEXT_CALLS = ('tv(', 'txt(', 'label(', 'section(', 'rowTitle(', 'rowSub(',
              'cardHeader(', 'Ico.view(', 'ChevronLeft(', 'ChevronRight(')
# الاسم المتغيّر اللي بيحمل الذهبي في وسيط دالة نص.
TITLE_GOLD = re.compile(r'titleGold\s*=\s*true')


def arg_of(text, at):
    """الوسيط الأول للنداء اللي بيبدأ عند `at` — بتوازن الأقواس، مش لآخر السطر."""
    i = text.index('(', at) + 1
    depth = 1
    start = i
    while i < len(text) and depth:
        c = text[i]
        if c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                break
        i += 1
    return text[start:i]


def line_of(text, at):
    return text.count('\n', 0, at) + 1


def scan(src):
    """يرجّع [(سطر, الوسيط)] للمخالفات في نص ملف كوتلن."""
    bad = []
    for call in CALLS:
        for m in re.finditer(re.escape(call), src):
            arg = arg_of(src, m.start())
            if BAD.search(arg) and not GOOD.search(arg):
                bad.append((line_of(src, m.start()), arg.strip()))
    for call in TEXT_CALLS:
        for m in re.finditer(re.escape(call), src):
            arg = arg_of(src, m.start())
            if BAD.search(arg) and not GOOD.search(arg):
                bad.append((line_of(src, m.start()), arg.strip()))
    for m in TITLE_GOLD.finditer(src):
        bad.append((line_of(src, m.start()), m.group(0)))
    for prop in PROPS:
        for m in re.finditer(re.escape(prop), src):
            end = src.find('\n', m.start())
            arg = src[m.end():end if end > 0 else len(src)]
            # إسناد خاصية: الوسيط لآخر السطر (بلا تعليق). **ما ينفعش نقصّ عند أول
            # قوس** — `if (x) 0xFFC9A227` كان بيتقصّ عند `if (x` والذهبي يعدّي.
            arg = arg.split('//')[0]
            if BAD.search(arg) and not GOOD.search(arg):
                bad.append((line_of(src, m.start()), arg.strip()))
    return bad


# ٢٥ ديسمبر ٢٠٢٦ — **المخالفات اللي موجودة النهاردة، بالاسم وبتاريخ.**
# الحارس بيحمر على أي مخالفة **جديدة**، والسته دول مسجّلين عشان يتراجعوا واحد واحد.
# التاريخ جزء من الإقرار: إقرار بلا مدة بيبقى تخطّي بعد أسبوع.
KNOWN = {}


def _expired(until, today=None):
    import datetime
    t = today or datetime.date.today().isoformat()
    return str(until) < str(t)


def check():
    hits = []
    for dirpath, _, files in os.walk(SRC):
        for f in files:
            if not f.endswith('.kt'):
                continue
            p = os.path.join(dirpath, f)
            src = open(p, encoding='utf-8').read()
            if ALLOW.search(src) and not scan(src):
                continue
            lines = src.split('\n')
            for line, arg in scan(src):
                # الاستثناء ينفع على السطر نفسه أو السطر اللي قبله — تعليق طويل جوه
                # نداء كوتلن بيقفل باقي السطر، فالكتابة الآمنة فوقه.
                window = '\n'.join(lines[max(0, line - 2):line])
                if ALLOW.search(window):
                    continue
                rel = os.path.relpath(p, ROOT)
                key = '%s:%d' % (rel, line)
                if key in KNOWN:
                    if _expired(KNOWN[key][0]):
                        hits.append('%s  %s — الإقرار المؤقت خلص (%s)' % (key, arg[:60], KNOWN[key][0]))
                    continue
                hits.append('%s  %s' % (key, arg[:70]))
    try:
        _n = 0
        for dirpath, _, files in os.walk(SRC):
            for f in files:
                if f.endswith('.kt'):
                    _n += len(ALLOW.findall(open(os.path.join(dirpath, f), encoding='utf-8').read()))
        print('GOLD_OK_EXCEPTIONS=%d' % _n)
    except Exception:
        pass
    return hits


def selftest():
    ok = True
    cases = [
        ('bad_raw', 'v.setTextColor(Color.parseColor("#C9A227"))', True),
        ('bad_token', 'v.setTextColor(DesignTokens.GOLD)', True),
        ('bad_dim', 'v.setTextColor(0xFF8D6A18.toInt())', True),
        ('bad_prop', 'titleColor = if (x) 0xFFC9A227.toInt() else INK', True),
        ('good_ink', 'v.setTextColor(GOLD_INK)', False),
        ('good_bg', 'setTextColor(INK); background = GradientDrawable().apply { setColor(GOLD) }', False),
        ('good_other', 'v.setTextColor(resources.getColor(R.color.ink, null))', False),
    ]
    for name, code, expect in cases:
        got = bool(scan(code))
        if got != expect:
            print('GOLD_TEXT_SELFTEST FAIL %s — متوقع %s وطلع %s' % (name, expect, got))
            ok = False
        else:
            print('GOLD_TEXT_SELFTEST OK %s' % name)
    # الاستثناء المكتوب لازم يعدّي.
    src = '// gold-ok: البسملة\nv.setTextColor(GOLD)\n'
    line = src.split('\n')[1]
    if not ALLOW.search(line) and not ALLOW.search(src.split('\n')[0]):
        print('GOLD_TEXT_SELFTEST FAIL allow — الاستثناء المكتوب مش بيتقرا')
        ok = False
    else:
        print('GOLD_TEXT_SELFTEST OK allow')
    print('GOLD_TEXT_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main():
    if '--selftest' in sys.argv:
        return selftest()
    hits = check()
    print('GOLD_TEXT hits=%d known=%d' % (len(hits), len(KNOWN)))
    for h in hits:
        print('FAIL GOLD_TEXT %s — ذهبي كنص: ٢٫١٥:١ على الورق (٨D6A18: ٤٫٤٣، تحت ٤٫٥). استخدم GOLD_INK أو اكتب // gold-on-dark: السبب' % h)
    print('GOLD_TEXT_RESULT=%s' % ('FAIL' if hits else 'OK'))
    return 2 if hits else 0


if __name__ == '__main__':
    sys.exit(main())
