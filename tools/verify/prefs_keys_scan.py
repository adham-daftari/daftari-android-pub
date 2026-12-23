#!/usr/bin/env python3
"""مفاتيح التخزين اللي بتتقرا ومفيش كاتب ليها — بأسطر القراءة والكتابة.

٢٣ ديسمبر ٢٠٢٦ — النسخة التالتة، وبصراحة عن اللي فشل قبلها:
- النسخة ١: أسماء دوال ثابتة (`getString`/`putString`) → **إيجابيات كاذبة** من
  `JSONObject.getInt("nextDue")`، **ومفاتيح متفوّتة** لأن القراءة بتعدّي على wrapper
  (`SA.list(c, "k")` · `S.prefs(c).getBool("k")`).
- النسخة ٢: «كل نص حرفي مفتاح» → ١١١٣ «مفتاح» و٥٦١ «بلا كاتب» — ضوضاء كاملة،
  لأن نصوص الواجهة والمسارات كانت بتتحسب مفاتيح.

النسخة دي بتقرا **نداءات مخازن التطبيق المعروفة بس** (الاسم نفسه اللي في `SysKit`
و`FStore` و`PStore` و`Prefs`):
قراءة: `getBool` `getInt` `getString` `get` `s` `i` `b` `list`
كتابة: `putBool` `putInt` `putString` `put` `set` `setI` `setB` `save` `saveList`
والوسيط التاني بيتقرا كمان لو الأول كائن (`SA.list(c, "k")`).

التعليقات بتتشال قبل التصنيف. المخرجات: سطر لكل مفتاح بلا كاتب + عدّاد.
"""
import os, re, sys

ROOT = 'app/src/main/java'
READ_NAMES = {'getBool', 'getInt', 'getString', 'get', 's', 'i', 'b', 'list'}
WRITE_NAMES = {'putBool', 'putInt', 'putString', 'put', 'set', 'setI', 'setB', 'save', 'saveList'}

# ٢٣ ديسمبر ٢٠٢٦ — كل نص حرفي بينسب لأقرب نداء قبله على نفس السطر.
# الطريقة القديمة (`NAME(x, "key")` بنمط واحد) كانت بتفوّت `W.put(requireContext(), "k", v)`
# لأن أول وسيط فيه أقواس — وده صنف كامل من الكتابات.
CALLNAME = re.compile(r'\b([A-Za-z_]\w*)\s*\(')
LITERAL = re.compile(r'"([A-Za-z][A-Za-z0-9_.]{1,40})"')


def calls_in(line):
    """(اسم النداء, المفتاح, مبنى بالجمع؟) لكل نص حرفي على السطر، منسوب لأقرب نداء قبله.

    ٢٣ ديسمبر ٢٠٢٦ — **المفتاح المبنى بالجمع** (`DK.setB(c, "nt_on_" + k.key, v)`) كان
    بيتقصّر لبادئته (`nt_on_`)، فالقراءة والكتابة على نفس البادئة بيتبانوا متطابقين
    وأي فرد جوه العيلة (`nt_on_prayer`) بيعدّي من غير ما حد يشوفه. الحقيقة إن العيلة
    دي **مش قابلة للتحقق بالأداة**، فلازم تتطبع كقايمة مستقلة، مش تتسجل مفتاح سليم.
    """
    names = [(m.start(), m.group(1)) for m in CALLNAME.finditer(line)]
    out = []
    for m in LITERAL.finditer(line):
        before = [n for n in names if n[0] < m.start()]
        if not before:
            continue
        after = line[m.end():].lstrip()
        out.append((before[-1][1], m.group(1), after.startswith('+')))
    return out


# ٢٣ ديسمبر ٢٠٢٦ — **فلتر الشكل.** التخزين في التطبيق ده مفاتيحه snake_case أو
# `q`/`s`+رقم (`wudu_steps` · `council_day` · `s581_simple` · `q23`). من غير الفلتر ده
# السكربت بيعدّ نصوص واجهة (`warning` · `worship`) مفاتيح، والقايمة تبقى ضوضاء.
KEY_SHAPE = re.compile(r'^(?:[a-z]{1,5}[0-9]|[a-z0-9]+_[a-z0-9_]+)$')


def is_write(name):
    return name.startswith('put') or name.startswith('set') or name.startswith('save') \
        or name in ('update', 'add', 'remove', 'clear')


def is_read(name):
    return name.startswith('get') or name.startswith('opt') or name.startswith('read') \
        or name in ('s', 'i', 'b', 'list')


def strip_comments(src):
    out, i, n = [], 0, len(src)
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ''
        if c == '"':
            out.append(c); i += 1
            while i < n:
                d = src[i]
                if d == '\\' and i + 1 < n:
                    out.append(d); out.append(src[i + 1]); i += 2; continue
                out.append(d); i += 1
                if d == '"':
                    break
            continue
        if c == '/' and nxt == '/':
            while i < n and src[i] != '\n':
                i += 1
            continue
        if c == '/' and nxt == '*':
            i += 2
            while i + 1 < n and not (src[i] == '*' and src[i + 1] == '/'):
                i += 1
            i += 2
            continue
        out.append(c); i += 1
    return ''.join(out)


def main():
    reads, writes = {}, {}
    partial = {}
    for dirpath, _, files in os.walk(ROOT):
        for fn in files:
            if not fn.endswith('.kt'):
                continue
            p = os.path.join(dirpath, fn)
            for ln, line in enumerate(strip_comments(open(p, encoding='utf-8', errors='replace').read()).splitlines(), 1):
                for name, key, built in calls_in(line):
                    if not KEY_SHAPE.match(key):
                        continue
                    where = '%s:%d' % (os.path.relpath(p, ROOT), ln)
                    if built:
                        partial.setdefault(key, []).append(where)
                        continue
                    if is_write(name):
                        writes.setdefault(key, []).append(where)
                    elif is_read(name):
                        reads.setdefault(key, []).append(where)
    orphans = sorted(k for k in reads if k not in writes)
    for k in orphans:
        print('READ_NO_WRITE %-22s read=%-60s' % (k, reads[k][0]))
    for k in sorted(partial):
        print('PARTIAL_KEY %-22s first=%-60s n=%d' % (k, partial[k][0], len(partial[k])))
    print('KEYS_READ=%d KEYS_WRITTEN=%d READ_NO_WRITE=%d PARTIAL_KEYS=%d'
          % (len(reads), len(writes), len(orphans), len(partial)))

    # ٢٣ ديسمبر ٢٠٢٦ — **حارس مش بيشتغل = مش موجود.** الأداة دي كانت بتطبع ومش مربوطة
    # بـCI، فالثقب اللي كشفته (`nt_on_prayer` ميت جوّه عائلة مبنيّة بالجمع) كان بيعدّي
    # كل بناء. القاعدة اللي بيحميها: **عائلة مفاتيح جديدة = قرار مكتوب**، مش سطر في لوج.
    # زيادة = فشل، نقص = تحذير (العائلة اتشالت — الرقم القديم يتشال ويتقاس تاني).
    if '--enforce' in sys.argv:
        base_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'prefs_partial_baseline.txt')
        base = set()
        if os.path.isfile(base_path):
            for line in open(base_path, encoding='utf-8'):
                line = line.strip()
                if line and not line.startswith('#'):
                    base.add(line)
        new_fams = sorted(set(partial) - base)
        gone = sorted(base - set(partial))
        for k in gone:
            print('PREFS_BASELINE_SHRUNK %s — العائلة مش موجودة تاني؛ شيلها من خط الأساس في نفس كوميت الإصلاح.' % k)
        if new_fams:
            print('PREFS_FAIL: %d عائلة مفاتيح جديدة مبنية بالجمع ومش موثّقة: %s'
                  % (len(new_fams), ' '.join(new_fams)))
            return 1
        print('PREFS_BASELINE_OK families=%d' % len(base))
    return 0


if __name__ == '__main__':
    sys.exit(main())
