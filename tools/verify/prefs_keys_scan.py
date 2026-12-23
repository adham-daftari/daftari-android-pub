#!/usr/bin/env python3
"""مفاتيح الـPrefs اللي بتتقرا ومفيش كاتب ليها.

٢٣ ديسمبر ٢٠٢٦ — السبب: `s26_sections` (شاشة Sys26) و`s581_simple` (الوضع المبسّط)
الاتنين بيتقروا في الكود **ومفيش أي حاجة في الشجرة بتكتبهم** — يعني إعداد ظاهر
ومستحيل المستخدم يفعّله. ده مش عيب شاشة، ده إعداد بيدّعي إنه بيحفظ.

الطريقة: كل مفتاح نصي في `getString/getBoolean/getInt/getLong/getFloat` =
قراءة، وكل مفتاح في `putString/putBoolean/putInt/putLong/putFloat` أو
`edit().put…` = كتابة. الفرق = مفاتيح بلا كاتب.

المخرجات: سطر لكل مفتاح بلا كاتب + `PREFS_KEYS_READ=… WRITTEN=… READ_NO_WRITE=…`.

**حدود النسخة الأولى (مسجّلة، مش مخفية):**
- النمط بيمسك `getString/getBoolean/getInt/…` و`put*` بالاسم الحرفي بس، **فبيغلط في
  الحالتين**: (أ) بيعتبر `JSONObject.getInt("nextDue")` قراءة Prefs وهي مش كده،
  (ب) بيفوّت القراءة/الكتابة اللي بتمر على wrapper (`SA.list(c, "s26_sections")`،
  `S.prefs(c).getBool("s581_simple", …)`، `S.store(c, "s395").update(…)`).
- فالقايمة **مرشّحين للمراجعة** مش حكم نهائي. الحكم النهائي من `grep` على المفتاح
  نفسه في الشجرة كلها.
"""
import os, re, sys

ROOT = 'app/src/main/java'
GET = re.compile(r'\bget(?:String|Boolean|Int|Long|Float)\s*\(\s*"([A-Za-z0-9_.]+)"')
PUT = re.compile(r'\bput(?:String|Boolean|Int|Long|Float|StringSet)\s*\(\s*"([A-Za-z0-9_.]+)"')


def main():
    reads, writes = {}, {}
    for dirpath, _, files in os.walk(ROOT):
        for fn in files:
            if not fn.endswith('.kt'):
                continue
            p = os.path.join(dirpath, fn)
            src = open(p, encoding='utf-8', errors='replace').read()
            # ٢٣ ديسمبر ٢٠٢٦ — التعليقات مش كود: مفتاح مذكور في تعليق مش قراءة ولا كتابة.
            src = re.sub(r'/\*.*?\*/', '', src, flags=re.S)
            src = re.sub(r'//[^\n]*', '', src)
            for m in GET.finditer(src):
                reads.setdefault(m.group(1), set()).add(p)
            for m in PUT.finditer(src):
                writes.setdefault(m.group(1), set()).add(p)
    orphans = sorted(k for k in reads if k not in writes)
    for k in orphans:
        print('PREFS_READ_NO_WRITE %s  read_in=%s' % (k, ','.join(sorted(os.path.basename(x) for x in reads[k]))[:160]))
    print('PREFS_KEYS_READ=%d WRITTEN=%d READ_NO_WRITE=%d' % (len(reads), len(writes), len(orphans)))
    return 0


if __name__ == '__main__':
    sys.exit(main())
