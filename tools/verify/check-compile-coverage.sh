#!/bin/bash
# فحص دائم: كل ملف .kt في شجرة المصدر لازم يكون في واحدة من ثلاث حالات:
#   اترجم (له .class في مجلد النواتج) · لسه في الطابور · في قايمة الفشل.
# «اتترجم» = أي نوع معرَّف في الملف عنده .class — مش لازم الكلاس يكون باسم الملف:
# `Util.kt` بيعرّف `object U` فالناتج `U.class`.
# المجموع لازم يساوي عدد الملفات. أي فرق = ملف ضايع في صمت.
#
# مفيش مسار جهاز هنا: المسارات بتتاخد كوسائط (أو من البيئة).
#   الاستخدام: check-compile-coverage.sh <مجلد-المصدر> <مجلد-النواتج> [مجلد-نواتج-تاني ...]
#   الطابور وقايمة الفشل اختياريين: QUEUE=... FAILS=...
# المجهول مش صفر: مجلد مصدر أو نواتج مش موجود = UNKNOWN + خروج 2 (البناء يقف).
set -u
SRC=${1:-${SRC:-}}
[ -n "$SRC" ] || { echo "UNKNOWN no_source_dir (usage: check-compile-coverage.sh <src-dir> <classes-dir>...)"; exit 2; }
[ -d "$SRC" ] || { echo "UNKNOWN source_dir_missing=$SRC"; exit 2; }
shift || true
OUTS=("$@")
if [ ${#OUTS[@]} -eq 0 ]; then
  [ -n "${OUT:-}" ] && OUTS=("$OUT") || { echo "UNKNOWN no_classes_dir"; exit 2; }
fi
for o in "${OUTS[@]}"; do
  [ -d "$o" ] || { echo "UNKNOWN classes_dir_missing=$o"; exit 2; }
done
QUEUE=${QUEUE:-}
FAILS=${FAILS:-}
python3 - "$SRC" "$QUEUE" "$FAILS" "${OUTS[@]}" <<'PY'
import os,sys
src,queue,fails=sys.argv[1],sys.argv[2],sys.argv[3]
outs=sys.argv[4:]
files=[]
for dp,_,fs in os.walk(src):
    for f in fs:
        if f.endswith('.kt'): files.append(os.path.join(dp,f))
have=set()
for o in outs:
    for dp,_,fs in os.walk(o):
        for f in fs:
            if f.endswith('.class'): have.add(f.split('$')[0][:-6])
def load(p):
    try: return set(l.strip() for l in open(p) if l.strip())
    except (FileNotFoundError, TypeError): return set()
q=set(os.path.basename(x) for x in load(queue)); fa=set(os.path.basename(x) for x in load(fails))
import re
# ١٩ ديسمبر ٢٠٢٦ — التصحيح: الملف مش لازم يطلّع كلاس بنفس اسمه.
# `Util.kt` بيعرّف `object U` فالناتج `U.class`، والفحص القديم كان بيدوّر على
# `Util.class` أو `UtilKt.class` فبيقول LOST وهو مترجم فعلًا (٧٢ ملف كده).
# دلوقتي بنقرا أسماء الأنواع على المستوى الأعلى من الملف نفسه (بلا مسافة بادئة)،
# وأي اسم منهم له `.class` يبقى الملف اترجم. ولو الملف فيه دالة على المستوى الأعلى
# الناتج `<الاسم>Kt.class` زي ما هو.
TYPE = re.compile(r'^(?:@\w+(?:\([^)]*\))?\s*)*'
                  r'(?:(?:public|internal|private|abstract|open|final|sealed|data|enum|'
                  r'annotation|inline|value|expect|actual|companion)\s+)*'
                  r'(?:class|interface|object)\s+([A-Za-z_]\w*)')
TOPFUN = re.compile(r'^(?:@\w+(?:\([^)]*\))?\s*)*'
                    r'(?:(?:public|internal|private|inline|suspend|operator|infix|'
                    r'tailrec|external|expect|actual|override)\s+)*fun\s')
def candidates(path):
    base = os.path.basename(path)[:-3]
    out = {base, base + 'Kt'}
    try:
        text = open(path, encoding='utf-8', errors='replace').read()
    except OSError:
        return out
    for line in text.splitlines():
        if not line or line[0] in ' \t':      # جوه نوع/دالة: الناتج هيكون Outer$Inner واتغطّى بالـOuter
            continue
        if line[0] in '/}':                   # تعليق أو إغلاق
            continue
        m = TYPE.match(line)
        if m:
            out.add(m.group(1))
        if TOPFUN.match(line):
            out.add(base + 'Kt')
    return out
compiled = [f for f in files if candidates(f) & have]
in_q=[f for f in files if os.path.basename(f) in q]
in_f=[f for f in files if os.path.basename(f) in fa]
lost=[f for f in files if f not in compiled and os.path.basename(f) not in q and os.path.basename(f) not in fa]
print("sources=%d compiled=%d queued=%d failed=%d lost=%d"%(len(files),len(compiled),len(in_q),len(in_f),len(lost)))
for f in lost[:20]: print("  LOST",f)
sys.exit(0 if not lost else 1)
PY
