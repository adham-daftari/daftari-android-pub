#!/usr/bin/env python3
"""يدمج `tools/verify/placement-additions.json` في design/placement.json بعد استرجاع المحتوى.

السبب: `placement.json` ملك ريبو المحتوى (`daftari-data`)، و٧ مسارات أضافها Stream A
(`AdhkarSections` · `K07Rulings` · `Quran049/074/078/082/442`) لسه مالهاش سطر فيه،
فحارس `verifyRoutesPlacement` بيفشل في CI وكل بناء بيقف.
السطر هنا **مؤقت ومسجَّل في الريبو**: أول ما المحتوى يتحدّث، السكربت بيقول «موجود بالفعل»
وما بيغيّرش حاجة. بيطبع اللي أضافه بالاسم، ولو الملف مش موجود بيفشل بصوت عالي.
"""
import json, os, sys

DELTA = 'tools/verify/placement-additions.json'
TARGET = 'app/src/main/assets/design/placement.json'

if not os.path.isfile(TARGET):
    print('PLACEMENT_DELTA=NO_TARGET — %s مش موجود؛ الحارس هيقول إن الشبكة فاضية.' % TARGET)
    sys.exit(0)
with open(DELTA, encoding='utf-8') as f:
    delta = json.load(f)
with open(TARGET, encoding='utf-8') as f:
    js = json.load(f)
have = {s.get('id') for s in js.get('screens', [])}
added = []
for s in delta.get('screens', []):
    if s['id'] in have:
        continue
    js.setdefault('screens', []).append(s)
    added.append(s['id'])
if added:
    with open(TARGET, 'w', encoding='utf-8') as f:
        json.dump(js, f, ensure_ascii=False, indent=1)
    print('PLACEMENT_BRIDGE added=%d source=repo — %s' % (len(added), ', '.join(added)))
    print('PLACEMENT_DELTA=ADDED %d: %s' % (len(added), ', '.join(added)))
else:
    print('PLACEMENT_BRIDGE added=0 source=content — المحتوى فيه السطور، الجسر مش مستخدم.')
    print('PLACEMENT_DELTA=ALREADY_PRESENT — المحتوى فيه السطور، مفيش تعديل.')
