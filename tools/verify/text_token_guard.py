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

# ٢٤ ديسمبر ٢٠٢٦ — **الحكم على موضع التوكن نفسه، مش على الجملة اللي فيها.**
# النسخة الأولى كانت بتجمّع السطور لما تقويسة تفضل مفتوحة، فبلوك `addView(LinearLayout(ctx).apply {`
# كامل بقى «جملة واحدة»: توكن نص جوّاه (زي `tv(ctx, "‹", 18f, GOLD_INK)`) اتقرا تعبئة،
# والعكس خطر: بلوك فيه `setTextColor(GOLD_INK)` **و**`background = GOLD_INK` كان هيعدّي.
# دلوقتي كل توكن بيتحاكم بالحاوية اللي هو جوّاها: نداء دالة، ولا إسناد خاصية.
TEXT_SINKS = {
    'text', 'tv', 't', 'setTextColor', 'rowTitle', 'subTitle', 'caption',
    'B2.t', 'Sys.text',
    # ٢٥ ديسمبر ٢٠٢٦ — `setHintTextColor` لون **نص** (نص الإرشاد)، مش تعبئة.
    # الحارس كان بيقراه تعبئة فرفض إصلاح تباين `CorrectionsScreen` (٢٫١٧:١ ⇒ `GOLD_INK`).
    'setHintTextColor',
}
TEXT_PROPS = ('textColor', 'titleColor', 'hintTextColor', 'tintText')


INK_CHOOSERS = {'goldOn', 'subOn', 'inkOn'}


def _enclosing(text, pos):
    """اسم النداء اللي التوكن جوّاه (آخر '(' مفتوحة قبل الموضع)، أو None."""
    depth = 0
    i = pos - 1
    while i >= 0:
        ch = text[i]
        if ch == ')':
            depth += 1
        elif ch == '(':
            if depth == 0:
                j = i - 1
                while j >= 0 and text[j] in ' \t\n':
                    j -= 1
                k = j
                while k >= 0 and (text[k].isalnum() or text[k] in '._'):
                    k -= 1
                return text[k + 1:j + 1] or None
            depth -= 1
        elif ch in '{;}' and depth == 0:
            # بنطلع من بلوك لامدا: النداء اللي جوّاه مش حاوية للتوكن
            return None
        i -= 1
    return None


def _assign_target(text, pos):
    """لو التوكن على يمين '='، بيرجّع اسم الخاصية/المتغيّر الشمال."""
    line_start = text.rfind('\n', 0, pos) + 1
    seg = text[line_start:pos]
    m = None
    for m2 in re.finditer(r'([A-Za-z_][A-Za-z0-9_.]*)\s*=(?!=)', seg):
        m = m2
    return m.group(1).split('.')[-1] if m else None


def scan(root=SRC):
    bad = []
    for f in glob.glob(os.path.join(root, '**', '*.kt'), recursive=True):
        try:
            text = open(f, encoding='utf-8').read()
        except Exception:
            continue
        # الكومنتات بتتشال قبل الفحص: سطر بيشرح «ممنوع GOLD_INK كخلفية» مش مخالفة.
        text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
        text = re.sub(r'(?m)^\s*//.*$', '', text)
        for tok in TEXT_TOKENS:
            for m in re.finditer(r'\b' + tok + r'\b', text):
                pos = m.start()
                line_no = text.count('\n', 0, pos) + 1
                line = text[text.rfind('\n', 0, pos) + 1: text.find('\n', pos) if text.find('\n', pos) != -1 else len(text)]
                # تعريف التوكن/الاسم المستعار و`import` مش استخدام: مابيرسموش حاجة.
                if line.strip().startswith('import '):
                    continue
                if re.search(r'^\s*(@\w+(\([^)]*\))?\s+)*(const\s+)?(val|var)\s+[A-Z][A-Z0-9_]*\b', line):
                    continue
                call = _enclosing(text, pos)
                if call:
                    base = call.split('.')[-1]
                    if call in TEXT_SINKS or base in TEXT_SINKS:
                        continue
                    # ٢٥ ديسمبر ٢٠٢٦ — **دوال اختيار الحبر مش تعبئة.** `goldOn(surface)` و
                    # `subOn` و`inkOn` بتاخد التوكن وترجّعه حبر للسطح اللي هيتكتب عليه
                    # (قرار الوالد بعد `full3`). الحارس كان بيقرا التوكن جوّه نداء مش نداء نص
                    # ويقول «تعبئة» — إنذار كاذب على الكود السليم اللي عايزينه.
                    if base in INK_CHOOSERS:
                        continue
                    # ٢٥ ديسمبر ٢٠٢٦ — **`titleColor =` جوّه باني صف مش تعبئة.**
                    # `B2.row(..., titleColor = if (st=="missed") B2.GOLD_INK else B2.INK)`
                    # الحارس كان بيشوف التوكن جوّه نداء `B2.row` (مش نداء نص) ويقول
                    # «تعبئة» — إنذار كاذب على كود سليم، وهو نفس عيلة `INK_CHOOSERS`.
                    # القاعدة: **اسم الخاصية بيحكم قبل اسم الحاوية**.
                    prop = _assign_target(text, pos)
                    if prop and any(prop.endswith(t) for t in TEXT_PROPS):
                        continue
                    bad.append((os.path.relpath(f, root), line_no, line.strip()[:110], call))
                    continue
                prop = _assign_target(text, pos)
                if prop and any(prop.endswith(t) for t in TEXT_PROPS):
                    continue
                bad.append((os.path.relpath(f, root), line_no, line.strip()[:110], prop or '-'))
    return bad


def main(argv):
    if '--selftest' in argv:
        d = tempfile.mkdtemp()
        os.makedirs(os.path.join(d, 'x'))
        open(os.path.join(d, 'x', 'Bad.kt'), 'w', encoding='utf-8').write(
            'fun f() {\n'
            '  card.background = round(ctx, B2.GOLD_INK, 8)\n'
            '  v.setBackgroundColor(DesignTokens.GOLD_TXT)\n'
            '  addView(LinearLayout(ctx).apply {\n'
            '    background = roundRect(dp(ctx, 14f).toFloat(), GOLD_INK)\n'
            '  })\n'
            '  addView(LinearLayout(ctx).apply {\n'
            '    setTextColor(DesignTokens.GOLD_INK)\n'
            '    background = GOLD_INK\n'
            '  })\n'
            '  // background = GOLD_INK في كومنت مش مخالفة\n'
            '}\n')
        open(os.path.join(d, 'x', 'Good.kt'), 'w', encoding='utf-8').write(
            'fun g() {\n'
            '  v.addView(B2.t(ctx, "x", 12f, B2.GOLD_INK))\n'
            '  v.addView(tv(ctx, "\\u2039", 18f, GOLD_INK))\n'
            '  v.setTextColor(DesignTokens.GOLD_INK)\n'
            '  v.textColor = Sys.GOLD_TXT\n'
            '}\n')
        # الاسم المستعار والتعريف مش استخدام
        open(os.path.join(d, 'x', 'Alias.kt'), 'w', encoding='utf-8').write(
            'import com.daftari.app.blk5.B5.GOLD_INK\n'
            'val GOLD_TXT = DesignTokens.GOLD_INK\n'
            'const val INK_ALIAS = Sys.GOLD_INK\n')
        bad = scan(d)
        planted = [b for b in bad if 'Bad.kt' in b[0]]
        leaked = [b for b in bad if 'Good.kt' in b[0]]
        # ٤ مزرولة: التالتة بلوك فيه موضع نص **وتعبئة** — النسخة القديمة كانت بتعدّيه.
        ok = len(planted) == 4 and not leaked
        print('TEXT_TOKEN_SELFTEST=%s (التقط %d من ٤ مزرولة · %d إنذار غلط على المسموح)'
              % ('OK' if ok else 'FAIL', len(planted), len(leaked)))
        for b in bad:
            print('  selftest hit %s:%d %s' % (b[0], b[1], b[3]))
        return 0 if ok else 1
    bad = scan()
    print('TEXT_TOKEN_USES bad=%d' % len(bad))
    for f, i, stmt, where in bad[:20]:
        print('  TEXT_TOKEN_AS_FILL %s:%d [%s] %s' % (f, i, where, stmt))
    if bad:
        print('TEXT_TOKEN_GATE=FAILED — توكن نص مستخدم تعبئة/خلفية (%d)' % len(bad))
        return 1
    print('TEXT_TOKEN_GATE=OK — كل توكنات النص في مواضع نص')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
