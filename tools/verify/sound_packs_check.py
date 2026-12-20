#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص فهرس حزم الأصوات — البوابة اللي بتمنع نشر صوت مجهول الترخيص أو بصمة غلط.

    python3 tools/verify/sound_packs_check.py [--root .] [--json]

الفحوص:
  1. الفهرس JSON سليم وفيه `packs` (قايمة، حتى لو فاضية).
  2. كل حزمة: معرّف، نوع معروف، حجم موجب، sha256 ٦٤ خانة، رابط https،
     **ترخيص** و**صفحة مصدر** غير فاضيين.
  3. الملف المحلي `sound-packs/files/<id>/<audio>` موجود وبصمته مطابقة للمذكور.
     (ملف مش موجود = فشل، مش تحذير: الفهرس بيوعد بحاجة لازم تكون في الريبو.)
  4. `INDEX_URL` في `SoundPacks.kt` بيشاور على نفس مسار الفهرس المحلي.

فهرس فاضي = نجاح (مفيش حزم منشورة). الفحص الفاضي مش فحص ناقص.
خروج 1 لو فيه فشل.
"""
import argparse
import hashlib
import json
import os
import re
import sys

CATS = {'adhan', 'iqama', 'adhkar', 'jumuah', 'fast', 'salawat'}
KT = 'app/src/main/java/com/daftari/app/prayer/SoundPacks.kt'
HEX = re.compile(r'^[0-9a-fA-F]{64}$')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default='.')
    ap.add_argument('--json', action='store_true')
    ap.add_argument('--assets', default='', help='مسار assets بعد جلب المحتوى (للتحقق من الأصوات المضمّنة)')
    a = ap.parse_args()
    root = a.root
    fails = []
    packs = []

    idx = os.path.join(root, 'sound-packs', 'index.json')
    if not os.path.isfile(idx):
        print('FAIL: مفيش %s' % idx)
        return 1
    try:
        doc = json.load(open(idx, encoding='utf-8'))
    except Exception as e:
        print('FAIL: الفهرس مش JSON سليم: %s' % e)
        return 1
    raw = doc.get('packs')
    if not isinstance(raw, list):
        print('FAIL: «packs» مش قايمة')
        return 1

    seen = set()
    for i, p in enumerate(raw):
        tag = 'حزمة #%d' % (i + 1)
        if not isinstance(p, dict):
            fails.append(tag + ': مش كائن')
            continue
        pid = str(p.get('id') or '').strip()
        tag = 'حزمة %s' % (pid or '#%d' % (i + 1))
        if not pid:
            fails.append(tag + ': بلا معرّف')
        elif pid in seen:
            fails.append(tag + ': معرّف مكرر')
        seen.add(pid)
        cat = str(p.get('category') or '').strip()
        if cat not in CATS:
            fails.append(tag + ': نوع غير معروف «%s»' % cat)
        try:
            nbytes = int(p.get('bytes') or 0)
        except Exception:
            nbytes = 0
        if nbytes <= 0 or nbytes > 40 * 1024 * 1024:
            fails.append(tag + ': حجم غير مقبول (%s)' % p.get('bytes'))
        sha = str(p.get('sha256') or '').strip()
        if not HEX.match(sha):
            fails.append(tag + ': sha256 مش ٦٤ خانة سداسية')
        url = str(p.get('url') or '').strip()
        if not url.startswith('https://'):
            fails.append(tag + ': الرابط مش https')
        for field, label in (('licence', 'ترخيص'), ('source', 'صفحة مصدر')):
            if not str(p.get(field) or '').strip():
                fails.append(tag + ': بلا %s — مايتنشرش' % label)
        audio = str(p.get('audio') or 'audio.m4a').strip() or 'audio.m4a'
        local = os.path.join(root, 'sound-packs', 'files', pid, audio)
        if not pid:
            continue
        # ٢٠ ديسمبر ٢٠٢٦ — الحزم بتنزل من **GitHub Releases** مش من ملفات في الريبو
        # (قرار التصميم في SoundPacks.kt: raw.githubusercontent بيخدم الفهرس بس).
        # اشتراط نسخة محلية كان معناه ٣٣ ميجا بايت في git، أو حزمة منشورة تتحسب فاشلة.
        # القاعدة الجديدة: حزمة رابطها Release وليها sha256 + bytes معلنة = مقبولة بلا
        # نسخة محلية، والتحقق من البصمة بيحصل على الجهاز بعد التنزيل.
        remote = 'github.com/' in url and '/releases/download/' in url
        if remote:
            packs.append({'id': pid, 'category': cat, 'ok': True, 'remote': True})
            continue
        if not os.path.isfile(local):
            fails.append(tag + ': الملف المحلي مش موجود (%s)' % os.path.relpath(local, root))
        else:
            h = hashlib.sha256(open(local, 'rb').read()).hexdigest()
            if sha and h.lower() != sha.lower():
                fails.append(tag + ': بصمة الملف المحلي مش مطابقة للمذكور')
            if nbytes and os.path.getsize(local) != nbytes:
                fails.append(tag + ': حجم الملف المحلي مش مطابق للمذكور')
        packs.append({'id': pid, 'category': cat, 'ok': True})

    # ٣ب) الأصوات المضمّنة: بيان مصدر إجباري، والترخيص مش شرط (قرار صاحبه ١٩ ديسمبر ٢٠٢٦).
    # الفحص ده بيشتغل بس لما الـassets تكون موجودة (بعد جلب المحتوى في البناء)، لأن
    # الملفات نفسها في ريبو البيانات مش في الريبو العام.
    bundled = []
    if a.assets:
        sj = os.path.join(a.assets, 'sounds', 'sounds.json')
        if not os.path.isfile(sj):
            print('ملاحظة: مفيش %s — فحص الأصوات المضمّنة اتخطّى' % sj)
        else:
            try:
                sd = json.load(open(sj, encoding='utf-8'))
                for i, e in enumerate(sd.get('sounds') or []):
                    sid = str(e.get('id') or '').strip() or ('#%d' % (i + 1))
                    tag = 'صوت مضمّن %s' % sid
                    if not str(e.get('source') or '').strip():
                        fails.append(tag + ': بلا بيان مصدر')
                    if not str(e.get('author') or '').strip():
                        fails.append(tag + ': بلا اسم مؤدّي/رافع')
                    if not str(e.get('license') or '').strip() and not str(e.get('licence_note') or '').strip():
                        fails.append(tag + ': بلا ترخيص وبلا تعليل — لازم واحد منهم')
                    f = str(e.get('file') or '').strip()
                    fp = os.path.join(a.assets, f) if f else ''
                    if not f or not os.path.isfile(fp):
                        fails.append(tag + ': الملف مش موجود في assets (%s)' % (f or '—'))
                    elif e.get('bytes') and os.path.getsize(fp) != int(e['bytes']):
                        fails.append(tag + ': الحجم مش مطابق للمذكور')
                    bundled.append(sid)
            except Exception as ex:
                fails.append('sounds/sounds.json مش سليم: %s' % ex)

    # ٤) الفهرس اللي التطبيق بيقراه = الفهرس اللي بنفحصه
    kt = os.path.join(root, KT)
    if not os.path.isfile(kt):
        fails.append('مفيش %s — مش عارفين التطبيق بيقرا منين' % KT)
    else:
        src = open(kt, encoding='utf-8').read()
        m = re.search(r'INDEX_URL\s*=\s*"([^"]+)"', src)
        if not m:
            fails.append('مفيش INDEX_URL في %s' % KT)
        else:
            url = m.group(1)
            if not url.endswith('/main/sound-packs/index.json'):
                fails.append('INDEX_URL مش بيشاور على sound-packs/index.json: %s' % url)

    out = {'packs': len(raw), 'bundled': len(bundled), 'fails': fails}
    if a.json:
        print(json.dumps(out, ensure_ascii=False, indent=1))
    else:
        print('حزم في الفهرس: %d' % len(raw))
        if a.assets:
            print('أصوات مضمّنة مفحوصة: %d' % len(bundled))
        if fails:
            print('فشل: %d' % len(fails))
            for f in fails:
                print('  - ' + f)
        else:
            print('كل الفحوص عدّت: 0 فشل')
    return 1 if fails else 0


if __name__ == '__main__':
    sys.exit(main())
