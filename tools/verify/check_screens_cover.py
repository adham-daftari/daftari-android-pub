#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: كل شاشة في الشجرة إما في `Routes.open` أو معلنة «بتتفتح بالكود» ومعاها لقطة.

٢٥ ديسمبر ٢٠٢٦ — **جولة «٥٠٤ مسار» كانت بتتقري كأنها كل التطبيق، وهي مش كده.**
`Routes.open` هو الباب اللي الجولة بتفتح بيه، فأي شاشة بيبنيها الكود مباشرة
(`Modules.ALL` · `go(...)` · `Wiring` بالاسم · `.make(...)`) **عمرها ما اتشافت في ولا
جولة**، مهما كبّرنا الرقم. القياس اللي بيسكت عن شاشة = قياس بيكذب.

القاعدة (زي `check_routes_cover.py` بس من الناحية التانية):
  ١) الشاشة في `Routes.open`  ⇒ الجولة بتشوفها.
  ٢) أو في `screens-by-code.json` بـ`shot` معلن موجود في `routes-all.txt` ⇒ الجولة بتشوفها.
  ٣) أو `dead` بسبب مكتوب ⇒ **بتتعرض في التقرير** ومش بتتقري تغطية (عيب مسجّل).
  ٤) ولا واحدة من دول ⇒ **أحمر بالاسم**.

والمدخل المعلن اللي بقى مش شاشة في الشجرة ⇒ أحمر كمان، عشان القايمة ما تعفّنش.

الاستخدام: python3 tools/verify/check_screens_cover.py [--selftest]
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app/src/main/java')
ROUTES_KT = os.path.join(ROOT, 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt')
LIST_TXT = os.path.join(ROOT, 'tools/verify/routes-all.txt')
BY_CODE = os.path.join(ROOT, 'tools/verify/screens-by-code.json')

# المضيف نفسه: كل مسار بيترسم جواه، مش شاشة تتنقّل.
HOST = 'MainActivity'

DECL_RE = re.compile(
    r'^\s*(?:@\w+\s*)*(?:public |internal |private |abstract |open |sealed )*'
    r'(class|object)\s+([A-Za-z0-9_]+)\s*(\([^)]*\))?\s*(?::\s*([A-Za-z0-9_.]+)\s*\()?',
    re.M)


def scan(src_root=SRC):
    """(الكلاسات، قواعدها) — قراءة واحدة للشجرة."""
    info = {}
    for dirpath, _, files in os.walk(src_root):
        for f in files:
            if not f.endswith('.kt'):
                continue
            p = os.path.join(dirpath, f)
            try:
                src = open(p, encoding='utf-8', errors='replace').read()
            except OSError:
                continue
            for m in DECL_RE.finditer(src):
                kind, name, params, base = m.groups()
                if not base:
                    continue
                if name in info:
                    continue
                pkg = re.search(r'^package\s+([\w.]+)', src, re.M)
                info[name] = {'file': p, 'base': base.split('.')[-1], 'params': params,
                              'fqn': (pkg.group(1) + '.' + name) if pkg else name}
    return info


def ancestry(name, info):
    out, cur = [], name
    for _ in range(8):
        v = info.get(cur)
        if not v:
            break
        out.append(v['base'])
        cur = v['base']
    return out


def universe(info):
    """كل شاشة: `Fragment` أو `AppCompatActivity`، مش قاعدة لنفسها، ومش المضيف."""
    bases = set(v['base'] for v in info.values())
    out = {}
    for name, v in info.items():
        if name == HOST or name in bases:
            continue
        a = ancestry(name, info)
        if 'Fragment' in a or 'AppCompatActivity' in a:
            out[name] = v
    return out


def routes_reachable(routes_src):
    """أسماء الكلاسات اللي `open` بينشئها — النصوص والتعليقات بتتشال قبل المقارنة.

    `"HifzFragment" -> PracticeScreen.open(0)` حالة حقيقية: الاسم في نصّ مسار،
    والشاشة اللي بتتفتح حاجة تانية. لو ما شلناش النصوص، الحارس هيقول «مغطّاة» وهي مش كده.
    """
    body = routes_src.split('fun open', 1)[1] if 'fun open' in routes_src else routes_src
    body = re.sub(r'/\*.*?\*/', '', body, flags=re.S)
    body = re.sub(r'//[^\n]*', '', body)
    body = re.sub(r'"(?:[^"\\]|\\.)*"', '""', body)
    return set(re.findall(r'[A-Za-z0-9_]+', body))


def evaluate(info, routes_src, declared, manifest):
    uni = universe(info)
    reach = routes_reachable(routes_src)
    covered = {n for n in uni if n in reach}
    by_code, dead, uncovered, stale, noshot = {}, {}, [], [], []
    for n in sorted(uni):
        if n in covered:
            continue
        d = declared.get(n)
        if d is None:
            uncovered.append(n)
            continue
        if d.get('dead'):
            dead[n] = d['dead']
            continue
        shot = (d.get('shot') or '').strip()
        if not shot:
            noshot.append(n)
            continue
        if manifest is not None and shot not in manifest:
            noshot.append(n)
            continue
        by_code[n] = shot
    for n in declared:
        if n not in uni:
            stale.append(n)
    return {'universe': len(uni), 'routes': len(covered), 'by_code': by_code,
            'dead': dead, 'uncovered': uncovered, 'stale': stale, 'noshot': noshot}


def fqns_in_tree(info):
    return set(v.get('fqn') for v in info.values() if v.get('fqn'))


def load(path, default):
    if not os.path.isfile(path):
        return default
    with open(path, encoding='utf-8') as fh:
        return json.load(fh)


def manifest_lines():
    if not os.path.isfile(LIST_TXT):
        return None
    out = set()
    for line in open(LIST_TXT, encoding='utf-8'):
        line = line.strip()
        if line and not line.startswith('#'):
            out.add(line)
    return out


def selftest():
    ok = True
    info = {'FakeScreen': {'file': 'x.kt', 'base': 'Fragment', 'params': None},
            'ToolBase': {'file': 'y.kt', 'base': 'Fragment', 'params': None},
            'RealOne': {'file': 'z.kt', 'base': 'ToolBase', 'params': None}}
    routes = 'object Routes {\n fun open(id: String) = when (id) {\n "RealOne" -> RealOne()\n else -> null }\n}'
    # ١) شاشة مش في Routes ومش معلنة ⇒ أحمر
    r = evaluate(info, routes, {}, None)
    if r['uncovered'] != ['FakeScreen']:
        print('SELFTEST_FAIL 1 uncovered=%s' % r['uncovered'])
        ok = False
    # ٢) معلنة بلقطة مش في القايمة ⇒ أحمر
    r = evaluate(info, routes, {'FakeScreen': {'shot': 'Class:FakeScreen'}}, {'RealOne'})
    if r['noshot'] != ['FakeScreen']:
        print('SELFTEST_FAIL 2 noshot=%s' % r['noshot'])
        ok = False
    # ٣) معلنة بلقطة في القايمة ⇒ أخضر
    r = evaluate(info, routes, {'FakeScreen': {'shot': 'Class:FakeScreen'}}, {'Class:FakeScreen'})
    if r['uncovered'] or r['noshot']:
        print('SELFTEST_FAIL 3 %s' % r)
        ok = False
    # ٤) مدخل معلن مش شاشة ⇒ عفن
    r = evaluate(info, routes, {'GoneScreen': {'shot': 'Class:GoneScreen'}}, {'Class:GoneScreen'})
    if r['stale'] != ['GoneScreen']:
        print('SELFTEST_FAIL 4 stale=%s' % r['stale'])
        ok = False
    # ٥) اسم في نصّ مسار مش تغطية
    routes2 = 'object Routes {\n fun open(id: String) = when (id) {\n "FakeScreen" -> RealOne()\n else -> null }\n}'
    r = evaluate(info, routes2, {}, None)
    if 'FakeScreen' not in r['uncovered']:
        print('SELFTEST_FAIL 5 — اسم في نصّ مسار اتقري تغطية')
        ok = False
    print('SCREENS_COVER_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def bad_class_lines(fqns):
    """`Class:<fqn>` في القوايم اللي بيشحنها الهارنس — الكلاس لازم يكون موجود فعلًا.

    `routes-all-3.txt` كان فيه `Class:com.daftari.app.library.SourceSheetScreen`،
    والكلاس ده مش في الشجرة (الصح `build.pray.SourceSheetScreen`). الهارنس بيفتحه
    بـ`Class.forName`، فالفشل معناه الشاشة اللي قبلها في اللقطة — سطر بيكذب في القايمة.
    """
    import glob
    bad = []
    for path in sorted(glob.glob(os.path.join(ROOT, 'tools/verify/routes-all*.txt'))):
        for i, line in enumerate(open(path, encoding='utf-8'), 1):
            line = line.strip()
            if not line.startswith('Class:'):
                continue
            fqn = line[len('Class:'):]
            if fqn not in fqns:
                bad.append((os.path.basename(path), i, fqn))
    return bad


def main():
    if '--selftest' in sys.argv:
        return selftest()
    for p in (ROUTES_KT, BY_CODE):
        if not os.path.isfile(p):
            print('FAIL SCREENS_COVER_INPUT_MISSING path=%s' % p)
            return 2
    info = scan()
    routes_src = open(ROUTES_KT, encoding='utf-8').read()
    declared = load(BY_CODE, {}).get('screens', {})
    r = evaluate(info, routes_src, declared, manifest_lines())
    print('SCREENS_COVER universe=%d routes=%d by_code=%d dead=%d uncovered=%d stale=%d noshot=%d'
          % (r['universe'], r['routes'], len(r['by_code']), len(r['dead']),
             len(r['uncovered']), len(r['stale']), len(r['noshot'])))
    for n in r['uncovered']:
        print('FAIL SCREEN_NOT_COVERED %s — مش في Routes.open ومش معلنة في screens-by-code.json' % n)
    for n in r['noshot']:
        print('FAIL SCREEN_DECLARED_NO_SHOT %s — معلنة بس اللقطة مش في routes-all.txt' % n)
    for n in r['stale']:
        print('FAIL SCREEN_DECLARATION_STALE %s — معلنة ومش شاشة في الشجرة (امسحها)' % n)
    for n, why in sorted(r['dead'].items()):
        print('DEAD_SCREEN %s — %s' % (n, why))
    noclass = bad_class_lines(fqns_in_tree(info))
    for path, line, fqn in noclass:
        print('FAIL SHOT_CLASS_MISSING %s:%d — الكلاس %s مش في الشجرة' % (path, line, fqn))
    bad = bool(r['uncovered'] or r['stale'] or r['noshot'] or noclass)
    print('SCREENS_COVER_RESULT=%s' % ('FAIL' if bad else 'OK'))
    return 2 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
