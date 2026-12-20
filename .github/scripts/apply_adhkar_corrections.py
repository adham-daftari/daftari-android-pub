#!/usr/bin/env python3
"""دلتا تصحيحات الأذكار: تعدّل `assets/library2/adhkar.json` بعد استرجاع المحتوى.

**ليه دلتا مش تصحيح في المصدر:** `adhkar.json` ملك `daftari-data`، والمفتاح مش مع الوكيل.
الجسر ما بيكتبش فوق المحتوى (قاعدة «المحتوى بيكسب»)، فنسخة مصححة في الجسر بتتخطّى وتبقى
موجودة في الريبو ومش في التطبيق — وده أسوأ من مفيش تصحيح.

**قاعدة صاحب التطبيق: السكربت ما يعدّيش بصمت.**
- معرّف مش موجود → فشل.
- القيمة الحالية مش مطابقة للي التصحيح متوقعه (المحتوى اتغيّر من تحته) → فشل.
- غير كده: يكتب القيمة ويطبع سطر لكل بند، وسطر إجمالي.

`tools/DELTAS.md` بيسجّل الدلتا دي وحالتها (مؤقت / اتطبق في المصدر).
"""
import json
import os
import sys

ASSET = 'app/src/main/assets/library2/adhkar.json'
SPEC = 'tools/content-pending/adhkar/adhkar-corrections.json'

# حقول التصحيح في الملف مقابل الحقول في المحتوى.
FIELD_MAP = {
    'source': 'source',
    'grade': 'grade',
    'source.url': 'source_url',
    'text_type': 'text_type',
    'grade_note': 'grade_note',
}


def die(msg):
    print('ADHKAR_CORRECTIONS FAILED — ' + msg)
    sys.exit(1)


def find_entry(node, wanted_id):
    """يلاقي قاموس عنده id == wanted_id في أي عمق (المحتوى ممكن يكون قائمة أو كائن جواه قوايم)."""
    if isinstance(node, dict):
        if node.get('id') == wanted_id:
            return node
        for v in node.values():
            hit = find_entry(v, wanted_id)
            if hit is not None:
                return hit
    elif isinstance(node, list):
        for v in node:
            hit = find_entry(v, wanted_id)
            if hit is not None:
                return hit
    return None


def main():
    if not os.path.isfile(ASSET):
        print('ADHKAR_CORRECTIONS applied=0 skipped=0 missing=0 — مفيش %s (المحتوى ما نزلش).' % ASSET)
        return 0
    if not os.path.isfile(SPEC):
        die('ملف التصحيحات مش موجود: %s' % SPEC)

    spec = json.load(open(SPEC, encoding='utf-8'))
    corrections = spec.get('corrections') or []
    if not corrections:
        die('ملف التصحيحات فاضي — ده مش نجاح.')

    doc = json.loads(open(ASSET, encoding='utf-8').read())

    applied, already, missing, mismatch = 0, 0, [], []
    for c in corrections:
        cid = c.get('id', '?')
        field = FIELD_MAP.get(c.get('field', ''))
        if field is None:
            die('%s: حقل غير معروف «%s»' % (cid, c.get('field')))
        entry = find_entry(doc, cid)
        if entry is None:
            missing.append(cid)
            continue
        current = entry.get(field)
        want_old = c.get('current')
        want_new = c.get('correct')
        if current == want_new:
            already += 1
            print('%s %s: مطابق بالفعل (%s) SKIP' % (cid, field, want_new))
            continue
        if current != want_old:
            mismatch.append('%s %s: المتوقع «%s» والموجود «%s»' % (cid, field, want_old, current))
            continue
        entry[field] = want_new
        applied += 1
        print('%s %s: %s -> %s OK' % (cid, field, want_old, want_new))

    if missing or mismatch:
        for m in missing:
            print('  MISSING %s — المعرّف مش موجود في المحتوى' % m)
        for m in mismatch:
            print('  MISMATCH %s' % m)
        die('applied=%d already=%d missing=%d mismatch=%d — المحتوى مش اللي التصحيح بيفترضه.'
            % (applied, already, len(missing), len(mismatch)))

    if applied:
        open(ASSET, 'w', encoding='utf-8').write(json.dumps(doc, ensure_ascii=False, indent=1))
    print('ADHKAR_CORRECTIONS applied=%d skipped=%d missing=0' % (applied, already))
    return 0


if __name__ == '__main__':
    sys.exit(main())
