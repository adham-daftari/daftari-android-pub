#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""تدقيق الشاشات: كل مسار في `Routes` لازم يكون له (١) ربط حقيقي، (٢) اختبار دخان،
(٣) سطر في `placement.json`.

    python3 tools/verify/sysa_audit.py [--root .] [--placement PATH] [--smoke PATH] [--json]

ليه الأداة دي موجودة: الأعداد اللي كانت بتتقال عن «الشاشات المتحققة» كانت تقديرات.
الأداة بتقيس تلات حاجات ملموسة لكل مسار، وبتقول **أي فحص** فشل وليه — مش بتسقط
الشاشة بصمت. الشاشة اللي بتفشل فحص، السبب بيتطبع معاها.

الفحوص:
  1. wiring   — `Routes.open` بيرجّع كلاس موجود فعلًا في الشجرة (مش اسم في خريطة بس).
  2. smoke    — معرّف المسار موجود في قايمة الدخان (`routes-all.txt` افتراضيًا).
  3. placement— للمسار سطر في `design/placement.json` (الباب والترتيب).

مخرَج: عدّ لكل باب، وعدّ كلي، وقايمة الفشل. `--json` للاستهلاك الآلي.
خروج 1 لو فيه فشل، و0 لو كل المسارات عدّت.
"""
import argparse
import json
import os
import re
import sys
from collections import defaultdict

ROUTES = 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt'
SRC = 'app/src/main/java'


def parse_routes(root):
    """(المعرّف → اسم الكلاس أو None لو الربط مش كلاس) + بادئات المسارات البارامترية.
    البادئات بتتاخد من `id.startsWith(...)` في الكود نفسه — مش من أي معرّف بينتهي بـN،
    لأن `Lib:N` في خريطة التسميات كان بيبلع كل مسارات `Lib:` غلط."""
    path = os.path.join(root, ROUTES)
    if not os.path.isfile(path):
        return None, set()
    src = open(path, encoding='utf-8').read()
    starts = set(m.group(1) for m in re.finditer(r'id\.startsWith\("([A-Za-z:_.0-9]+)"\)', src))
    out = {}
    # "Id" -> com.daftari.app.x.Y()   ·   "Id" -> com.daftari.app.x.Y
    for m in re.finditer(r'"([A-Za-z:_.0-9]+)"\s*->\s*(com\.daftari\.[A-Za-z0-9_.]+)', src):
        rid, cls = m.group(1), m.group(2)
        parts = cls.split('.')
        # `...HifzFragment.open(...)` أو `...LedgerScreen.make(...)`: الكلاس هو اللي قبل الدالة
        if parts[-1][:1].islower() and len(parts) > 1:
            parts = parts[:-1]
        out[rid] = parts[-1]
    # خرائط التسميات "Id" to "label" — مسارات بدون ربط مباشر في نفس السطر
    for m in re.finditer(r'"([A-Za-z:_.0-9]+)"\s+to\s+"', src):
        out.setdefault(m.group(1), None)
    # المسارات البارامترية (startsWith) — تتسجل بشكلها كما هي
    for m in re.finditer(r'id\.startsWith\("([A-Za-z:_.0-9]+)"\)', src):
        out.setdefault(m.group(1) + 'N', None)
    return out, starts


def class_files(root):
    """فهرس الرموز المعرَّفة: اسم الكلاس/الأوبجكت → الملف.
    **اسم الملف مش اسم الكلاس** (Util.kt بيعرّف object U) — درس اتكرر في البناء ده،
    فالفهرس بيقرا محتوى الملفات مش أسماءها."""
    have = {}
    base = os.path.join(root, SRC)
    pat = re.compile(r'\b(?:class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)')
    for dp, _, fs in os.walk(base):
        for f in fs:
            if not f.endswith('.kt'):
                continue
            path = os.path.join(dp, f)
            try:
                txt = open(path, encoding='utf-8', errors='replace').read()
            except Exception:
                continue
            for m in pat.finditer(txt):
                have.setdefault(m.group(1), path)
            have.setdefault(f[:-3], path)
    return have


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default='.')
    ap.add_argument('--placement', default='../data/design/placement.json')
    ap.add_argument('--smoke', default='tools/verify/routes-all.txt')
    ap.add_argument('--json', action='store_true')
    a = ap.parse_args()
    root = a.root

    routes, starts = parse_routes(root)
    if routes is None:
        print('UNKNOWN: مش لاقي %s — الفحص الغائب فشل مش نجاح.' % ROUTES)
        return 2
    files = class_files(root)

    smoke = set()
    sp = a.smoke if os.path.isabs(a.smoke) else os.path.join(root, a.smoke)
    if os.path.isfile(sp):
        smoke = {l.strip() for l in open(sp, encoding='utf-8') if l.strip()}

    placement = {}
    pp = a.placement if os.path.isabs(a.placement) else os.path.join(root, a.placement)
    if not os.path.isfile(pp):
        # مكان بديل شائع: مجلد البيانات المجاور
        for cand in ('/tmp/data/design/placement.json', os.path.join(root, 'design/placement.json')):
            if os.path.isfile(cand):
                pp = cand
                break
    if os.path.isfile(pp):
        try:
            pl = json.load(open(pp, encoding='utf-8'))
            for s in pl.get('screens') or []:
                if isinstance(s, dict) and s.get('id'):
                    placement[s['id']] = s
        except Exception as e:
            print('WARN: تعذّر قراءة placement.json: %s' % e)

    rows = []
    params = []
    for rid, cls in sorted(routes.items()):
        # بارامترى = ليه بادئة startsWith **و** مش شاشة باب مسجّلة (مالوش placement ولا دخان).
        # مسارات `Lib:` ليها بادئة في الكود لكنها شاشات أبواب مسجّلة، فبتتدقق عادى.
        if any(rid.startswith(p) for p in starts) and rid not in placement and rid not in smoke:
            params.append(rid)
            continue
        reasons = []
        if rid.startswith('Lib:'):
            # مسارات المكتبة كلها بتتعمل عبر LibScreenFragment.make(...) — الربط مش كلاس لكل مسار.
            if 'LibScreenFragment' not in files:
                reasons.append('wiring: LibScreenFragment مش موجود في الشجرة')
        elif cls is None:
            reasons.append('wiring: مفيش كلاس مربوط (مسار عبر Lib: أو بارامترى)')
        elif cls not in files:
            reasons.append('wiring: الكلاس %s مش موجود في الشجرة' % cls)
        if rid not in smoke:
            reasons.append('smoke: المسار مش في قايمة الدخان')
        if rid not in placement:
            reasons.append('placement: مفيش سطر في placement.json')
        door = (placement.get(rid) or {}).get('door') or '—'
        rows.append({'id': rid, 'class': cls, 'door': door, 'ok': not reasons, 'reasons': reasons})

    per_door = defaultdict(lambda: {'total': 0, 'pass': 0})
    for r in rows:
        d = per_door[r['door']]
        d['total'] += 1
        if r['ok']:
            d['pass'] += 1

    failed = [r for r in rows if not r['ok']]
    summary = {
        'routes': len(rows),
        'param_routes': len(params),
        'pass': len(rows) - len(failed),
        'fail': len(failed),
        'smoke_list': len(smoke),
        'placement_list': len(placement),
        'doors': {k: v for k, v in sorted(per_door.items())},
    }
    if a.json:
        print(json.dumps({'summary': summary, 'failed': failed}, ensure_ascii=False, indent=1))
        return 1 if failed else 0

    print('=== sysa_audit ===')
    print('مسارات: %d · عدّى %d · فشل %d · بارامترية %d' % (
        summary['routes'], summary['pass'], summary['fail'], summary['param_routes']))
    print('قايمة الدخان: %d · placement: %d' % (summary['smoke_list'], summary['placement_list']))
    print('--- لكل باب ---')
    for door, v in summary['doors'].items():
        print('  %-22s %3d/%3d' % (door, v['pass'], v['total']))
    if failed:
        print('--- الفشل (%d) ---' % len(failed))
        for r in failed:
            print('  %s' % r['id'])
            for x in r['reasons']:
                print('      - %s' % x)
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())
