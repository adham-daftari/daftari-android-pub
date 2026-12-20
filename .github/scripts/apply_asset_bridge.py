#!/usr/bin/env python3
"""جسر الأصول: ملفات `tools/content-pending/` تنسخ على `app/src/main/assets/` قبل البناء.

السبب: `app/src/main/assets/*` مستثنى من git، ومصدره ريبو المحتوى الخاص `daftari-data`
(مفتاحه مش مع الوكيل). فالأصول الجديدة تتحط هنا كنسخة مسجّلة في الريبو، وتتنسخ وقت البناء.

**قاعدتان من صاحب التطبيق:**
١) عدّاد في كل بناء: `ASSET_BRIDGE added=N source=repo skipped=M` — لو بقى `added=0` يبقى المحتوى
   بقى فيه الملفات، والجسر ممكن يتشال.
٢) **المحتوى بيكسب:** أي ملف موجود أصلًا في `assets/` (من ريبو المحتوى) ما يتكتبش فوقه أبدًا.
"""
import json
import os
import shutil
import sys

SRC = 'tools/content-pending'
DST = 'app/src/main/assets'

if not os.path.isdir(SRC):
    print('ASSET_BRIDGE added=0 source=none skipped=0 — مفيش مجلد معلّق.')
    sys.exit(0)
if not os.path.isdir(DST):
    print('ASSET_BRIDGE added=0 source=none skipped=0 — مفيش assets (المحتوى ما نزلش).')
    sys.exit(0)

def is_placeholder(path):
    """ملف قالب/فاضي: صفر بايت، أو JSON فيه `items` قايمة فاضية.

    ٢٠ ديسمبر ٢٠٢٦ — القاعدة القديمة (`exists` ← skip) كانت بتخلّي **القالب الفاضي**
    يكسب على المحتوى الحقيقي: `library2/fiqh-bab.json` فاضي في المستودع، والملف المعلّق
    فيه ٦٨ مدخل، فالجسر يطبع `skipped` والشاشة تفضل فاضية والبناء يبان ناجح.
    القاعدة الضيقة: **الفاضي ما يكسبش**. الملف اللي فيه محتوى حقيقي ما يتكتبش فوقه أبدًا.
    """
    try:
        if os.path.getsize(path) == 0:
            return True
    except OSError:
        return False
    if not path.endswith('.json'):
        return False
    try:
        d = json.load(open(path, encoding='utf-8'))
    except Exception:
        return False
    return isinstance(d, dict) and isinstance(d.get('items'), list) and len(d['items']) == 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    cases = []
    a = os.path.join(d, 'empty.json'); open(a, 'w').write('')
    cases.append((a, True, 'صفر بايت'))
    b = os.path.join(d, 'stub.json'); open(b, 'w').write('{"_schema":{}, "items": []}')
    cases.append((b, True, 'items فاضية'))
    c = os.path.join(d, 'real.json'); open(c, 'w').write('{"items":[{"id":"x"}]}')
    cases.append((c, False, 'محتوى حقيقي'))
    f = os.path.join(d, 'flags.json'); open(f, 'w').write('{"book_status":{"bukhari":{"complete":false}}}')
    cases.append((f, False, 'dict بلا items (flags)'))
    bad = 0
    for path, want, why in cases:
        got = is_placeholder(path)
        print('SELFTEST %-28s want=%s got=%s %s' % (why, want, got, 'OK' if got == want else 'FAIL'))
        if got != want: bad += 1
    print('ASSET_BRIDGE_SELFTEST %s' % ('PASS' if bad == 0 else 'FAIL %d' % bad))
    return 0 if bad == 0 else 1


if '--selftest' in sys.argv:
    sys.exit(selftest())

added, skipped, replaced = [], [], []
for root, _dirs, files in os.walk(SRC):
    for name in sorted(files):
        src = os.path.join(root, name)
        rel = os.path.relpath(src, SRC)
        dst = os.path.join(DST, rel)
        if os.path.exists(dst):
            # الفاضي ما يكسبش: لو الوجهة قالب فاضي والمصدر فيه محتوى → المصدر يكتب.
            if is_placeholder(dst) and not is_placeholder(src):
                shutil.copy2(src, dst)
                replaced.append(rel)
                continue
            skipped.append(rel)
            continue
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)
        added.append(rel)

print('ASSET_BRIDGE added=%d source=repo skipped=%d replaced_empty=%d' % (len(added), len(skipped), len(replaced)))
if replaced:
    print('ASSET_BRIDGE replaced-empty=' + ', '.join(replaced))
if added:
    print('ASSET_BRIDGE_FILES ' + ', '.join(added))
if skipped:
    print('ASSET_BRIDGE_SKIPPED (المحتوى موجود، ما اتكتبش فوقه) ' + ', '.join(skipped))
