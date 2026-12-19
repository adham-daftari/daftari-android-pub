#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
مقارنة تغطية الأذكار: الملف القديم (assets/adhkar.json) مقابل الحزمة الحالية (library2/adhkar.json).

**المعيار هو المعرّف (`hisn-XXX`) أو الموضوع، والنص دليل ثانوي — مش الحكم.**
المصدرين نصّهم من نسختين مختلفتين (islamhouse_2522 مقابل نسخة تانية)، فالتشكيل و
«صلى الله عليه وسلم» مقابل ﷺ بيختلفوا. مقارنة النص الخام بتعدّ كل فرق صياغة «ناقص»
— وده اللي طلّع ١٣٦ «ناقصًا» كلهم كانوا موجودين.

وبيفحص كمان:
  - **مدخل فاضي** = فشل، **إلا** لو `entry_type == "narration"`: دي حكاية عن فعل النبي ﷺ،
    تعريفها إن `text` فاضي والنص في `context`. شرطها: `context` مش فاضي و`has_context: true`.
    (قاعدة «أي text فاضي = فشل» كانت هتفشل ٣ مدخلات سليمة وتخلّي حد يحوّل حكاية لذكر يتلى.)
  - **عدّ الباب**: `count` المعلن لازم يساوي عدد المداخل الفعلي.
  - الأعداد: عدد `entries` الحقيقي، وعدد `variants` كبدائل مش كأذكار مستقلة.

الاستخدام:
    python3 tools/check-adhkar-coverage.py OLD.json NEW.json

كود الخروج: 0 = الجديد بيغطي القديم والحزمة نضيفة · 1 = فيه ناقص أو مدخل فاضي.
"""
import json, sys, re

TASHKEEL = re.compile(r'[\u0617-\u061A\u064B-\u0652\u0670\u0640\u06D6-\u06ED]')

def norm(s):
    if not s:
        return ""
    s = TASHKEEL.sub('', s)
    s = (s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
           .replace('ى', 'ي').replace('ة', 'ه'))
    s = re.sub(r'[^\w\s]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip()

def digits(s):
    """أول رقم في نص — من «حصن المسلم · رقم ١٢» أو «رقم 12»."""
    if not s:
        return None
    m = re.search(r'[0-9٠-٩]+', s)
    if not m:
        return None
    return int(''.join(str(ord(c) - ord('٠')) if '٠' <= c <= '٩' else c for c in m.group(0)))

def load_old(path):
    data = json.load(open(path, encoding='utf-8'))
    out = []
    for bab in data:
        items = []
        for it in bab.get('items', []):
            items.append({'text': it.get('text', ''), 'num': digits(it.get('note', ''))})
        out.append({'title': bab.get('title', ''), 'items': items})
    return out

def load_new(path):
    data = json.load(open(path, encoding='utf-8'))
    groups = data.get('groups', [])
    by_num, by_id, by_text = {}, {}, {}
    empty, entries_count, variants_count, count_bad = [], 0, 0, []
    groups_out = []
    for g in groups:
        title = g.get('titleClean') or g.get('name') or ''
        texts = []
        for e in g.get('entries', []):
            entries_count += 1
            eid = e.get('id') or ''
            src = e.get('source') or {}
            num = src.get('number')
            etype = (e.get('entry_type') or '').strip()
            text_field = (e.get('text') or '').strip()
            ctx = (e.get('context') or '').strip()
            has_ctx = bool(e.get('has_context'))
            if etype == 'narration':
                # الحكاية نصها في context مش في text — الفاضي هنا تعريف النوع مش نقص
                if not ctx or not has_ctx:
                    empty.append((eid, title, etype, 'narration بلا context أو has_context'))
            elif not text_field and not ctx:
                empty.append((eid, title, etype or '—', 'text و context فاضيين'))
            for t in [e.get('text'), e.get('context')]:
                if t and t.strip():
                    texts.append(t)
                    by_text.setdefault(norm(t), eid)
            for v in (e.get('variants') or []):
                variants_count += 1
                vt = v.get('text') or ''
                if vt.strip():
                    texts.append(vt)
                    by_text.setdefault(norm(vt), eid)
            if num:
                by_num.setdefault(int(num), eid)
            if eid:
                by_id.setdefault(eid, eid)
        declared = g.get('count')
        actual = len(g.get('entries', []))
        if isinstance(declared, int) and declared != actual:
            count_bad.append((title, declared, actual))
        groups_out.append({'title': title, 'texts': texts})
    return {'groups': groups_out, 'by_num': by_num, 'by_id': by_id, 'by_text': by_text,
            'empty': empty, 'entries': entries_count, 'variants': variants_count, 'count_bad': count_bad}

def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    old, new = load_old(sys.argv[1]), load_new(sys.argv[2])
    new_all = set(new['by_text'].keys())
    new_long = [t for t in new_all if len(t) > 40]

    unmatched, via_text, via_num = [], 0, 0
    total = 0
    for bab in old:
        for i, it in enumerate(bab['items']):
            total += 1
            n = norm(it['text'])
            if it['num'] and it['num'] in new['by_num']:
                via_num += 1
                continue
            if n and n in new_all:
                via_text += 1
                continue
            if n and len(n) > 40 and any(n in c or c in n for c in new_long):
                via_text += 1
                continue
            unmatched.append((bab['title'], i + 1, it['num'], it['text'][:80].replace('\n', ' ')))

    print("القديم : %d بابًا · %d ذكرًا" % (len(old), total))
    print("الجديد : %d بابًا · %d مدخلًا · %d صيغة بديلة (البديلة مش ذكر مستقل)" %
          (len(new['groups']), new['entries'], new['variants']))
    print("اتطابق بالمعرّف (hisn-XXX): %d" % via_num)
    print("اتطابق بالنص (المعرّف مش في القديم): %d" % via_text)
    print("بلا مطابقة: %d" % len(unmatched))
    for bab, i, num, t in unmatched:
        print("   - [%s · #%d · رقم %s] %s" % (bab, i, num if num else "—", t))

    print("\nمدخلات فاضية بشكل غير مشروع: %d" % len(new['empty']))
    for eid, title, etype, why in new['empty']:
        print("   - %s · «%s» · %s · %s" % (eid or "بلا معرّف", title, etype, why))

    print("\nأبواب عدّها المعلن مش مطابق لعدد مداخلها: %d" % len(new['count_bad']))
    for title, declared, actual in new['count_bad']:
        print("   - «%s»: count=%d · الموجود=%d" % (title, declared, actual))

    if unmatched or new['empty'] or new['count_bad']:
        print("\nالنتيجة: فيه ناقص أو مدخل فاضي — متشيلش الملف القديم قبل التصحيح.")
        return 1
    print("\nالنتيجة: الجديد بيغطي القديم، والحزمة بلا مدخلات فاضية ولا عدّ غلط — الملف القديم يتشال.")
    return 0

if __name__ == '__main__':
    sys.exit(main())
