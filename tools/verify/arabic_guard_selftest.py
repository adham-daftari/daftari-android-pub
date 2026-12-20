#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""اختبار ذاتي لملف قواعد حارس اللغة العربية.
كل قاعدة لازم يكون معاها examples_bad (تتمسك) و examples_good (تعدّي).
التشغيل: python3 arabic-guard-selftest.py app/src/main/assets/arabic-guard-rules.json
"""
import json, re, sys

def main(path):
    cfg = json.load(open(path, encoding='utf-8'))
    rules = cfg.get('rules') or []
    bad_total = 0
    errors = []
    for r in rules:
        rid = r.get('id', '?')
        pat_src = r.get('pattern')
        if not pat_src:
            errors.append(f"{rid}: مفيش pattern")
            continue
        try:
            pat = re.compile(pat_src)
        except re.error as e:
            errors.append(f"{rid}: نمط مش صالح — {e}")
            continue
        bad = r.get('examples_bad') or []
        good = r.get('examples_good') or []
        if not bad or not good:
            errors.append(f"{rid}: ناقص examples_bad أو examples_good")
        for s in bad:
            if not pat.search(s):
                errors.append(f"{rid}: المثال السيئ مش متمسك — «{s}»")
        for s in good:
            if pat.search(s):
                errors.append(f"{rid}: المثال السليم اتضرب — «{s}»")
        bad_total += len(bad)
    print(f"قواعد: {len(rules)} · أمثلة سيئة متجرّبة: {bad_total} · أخطاء: {len(errors)}")
    for e in errors:
        print("  ✗", e)
    return 1 if errors else 0

if __name__ == '__main__':
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/assets/arabic-guard-rules.json'))
