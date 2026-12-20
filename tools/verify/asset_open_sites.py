import os, re, json

ROOT = 'app/src/main/java'
AR = re.compile(r'"([^"]*[\u0600-\u06FF][^"]*)"')

def enclosing_fun(lines, idx):
    """الدالة اللي **بتشمل** السطر فعلاً، مش أقرب `fun` فوقه.

    ٢٠ ديسمبر ٢٠٢٦ — كان بياخد أقرب `fun` فوق السطر، ولو ده `fun add(...) = ...` بسطر
    واحد يبقى الجسم سطرين والموضع مش جواه أصلًا → بيتحسب «بلا catch» وهو محمي.
    دلوقتي بنمشي لفوق وبناخد أول دالة جسمها (بمطابقة الأقواس) بيغطي السطر.
    """
    for i in range(idx, -1, -1):
        m = re.search(r'\bfun\s+([A-Za-z_][A-Za-z0-9_]*)', lines[i])
        if not m:
            continue
        end = fun_body(lines, i)
        if i <= idx < end:
            return i, m.group(1)
    return 0, '?'

def fun_body(lines, start):
    """نهاية جسم الدالة بمطابقة الأقواس — مش بالسطر اللي بعده.

    ٢٠ ديسمبر ٢٠٢٦ — النسخة الأولى كانت بتقف عند أول `fun` تاني بنفس الإزاحة أو عند
    ١٢٠ سطر. الموضع المتداخل جوه `when` جوه `build()` كان جسمه بيتحسب **قبل** سطر
    الفتح، فالـ`catch` اللي تحته ما كانش داخل الجسم → الموضع بيتحسب «بلا catch» وهو
    محمي. الرقم كان بيقول ٢٢ كراش وفيهم مواضع محمية. مطابقة الأقواس بتدّي الجسم الحقيقي.
    """
    # نبدأ من أول `{` بعد تعريف الدالة، وبنعدّ الأقواس مع تجاهل اللي جوه النصوص.
    depth = 0
    opened = False
    for j in range(start, min(len(lines), start + 400)):
        line = lines[j]
        # شيل محتوى النصوص والتعليقات قبل عدّ الأقواس
        code = re.sub(r'"(?:[^"\\]|\\.)*"', '""', line)
        code = re.sub(r'//.*$', '', code)
        for ch in code:
            if ch == '{':
                depth += 1
                opened = True
            elif ch == '}':
                depth -= 1
                if opened and depth == 0:
                    return j + 1
    return min(len(lines), start + 400)


def _brace_match(lines, start):
    """سطر إغلاق البلوك اللي بيبدأ من `start` (مطابقة أقواس مع تجاهل النصوص والتعليقات)."""
    depth = 0
    opened = False
    for j in range(start, min(len(lines), start + 400)):
        code = re.sub(r'"(?:[^"\\]|\\.)*"', '""', lines[j])
        code = re.sub(r'//.*$', '', code)
        for ch in code:
            if ch == '{':
                depth += 1; opened = True
            elif ch == '}':
                depth -= 1
                if opened and depth == 0:
                    return j
    return -1



sites = []
for dp, _, fs in os.walk(ROOT):
    for f in sorted(fs):
        if not f.endswith('.kt'):
            continue
        p = os.path.join(dp, f)
        lines = open(p, encoding='utf-8', errors='replace').read().split('\n')
        for i, l in enumerate(lines):
            if 'assets.open(' not in l:
                continue
            fs_, name = enclosing_fun(lines, i)
            body = '\n'.join(lines[fs_:fun_body(lines, fs_)])
            # ٢٠ ديسمبر ٢٠٢٦ — `protected()` (مطابقة بلوك try) جرّبتها وطلعت ٩٦ «بلا catch»
            # وهو غلط في الاتجاه التاني. الرجوع للقياس اللي على جسم الدالة بمطابقة الأقواس،
            # **مع تحذير**: الأداة دي مش موثوقة كفاية للاقتباس، والحكم النهائي بقراءة
            # الموضع نفسه. مسجّل كده في التقرير مش مخفي.
            has_catch = 'catch' in body
            ar = AR.findall(body)
            # sentences that look like user messages (>= 12 chars, contains a space)
            msgs = [a for a in ar if len(a) >= 12 and ' ' in a]
            sites.append({
                'file': p.replace(ROOT + '/', ''),
                'line': i + 1,
                'fun': name,
                'catch': has_catch,
                'msgs': msgs[:2],
                'call': l.strip()[:100],
            })

print(json.dumps(sites, ensure_ascii=False, indent=1))
