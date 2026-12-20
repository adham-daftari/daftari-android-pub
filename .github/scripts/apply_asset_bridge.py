#!/usr/bin/env python3
"""جسر الأصول: ملفات `tools/content-pending/` تنسخ على `app/src/main/assets/` قبل البناء.

السبب: `app/src/main/assets/*` مستثنى من git، ومصدره ريبو المحتوى الخاص `daftari-data`
(مفتاحه مش مع الوكيل). فالأصول الجديدة تتحط هنا كنسخة مسجّلة في الريبو، وتتنسخ وقت البناء.

**قاعدتان من صاحب التطبيق:**
١) عدّاد في كل بناء: `ASSET_BRIDGE added=N source=repo skipped=M` — لو بقى `added=0` يبقى المحتوى
   بقى فيه الملفات، والجسر ممكن يتشال.
٢) **المحتوى بيكسب:** أي ملف موجود أصلًا في `assets/` (من ريبو المحتوى) ما يتكتبش فوقه أبدًا.
"""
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

added, skipped = [], []
for root, _dirs, files in os.walk(SRC):
    for name in sorted(files):
        src = os.path.join(root, name)
        rel = os.path.relpath(src, SRC)
        dst = os.path.join(DST, rel)
        if os.path.exists(dst):
            skipped.append(rel)
            continue
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)
        added.append(rel)

print('ASSET_BRIDGE added=%d source=repo skipped=%d' % (len(added), len(skipped)))
if added:
    print('ASSET_BRIDGE_FILES ' + ', '.join(added))
if skipped:
    print('ASSET_BRIDGE_SKIPPED (المحتوى موجود، ما اتكتبش فوقه) ' + ', '.join(skipped))
