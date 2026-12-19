#!/bin/bash
# فحص دائم: كل ملف .kt في شجرة المصدر لازم يكون في واحدة من ثلاث حالات:
#   اترجم (له .class في مجلد النواتج) · لسه في الطابور · في قايمة الفشل.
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
compiled=[f for f in files if os.path.basename(f)[:-3] in have or os.path.basename(f)[:-3]+'Kt' in have]
in_q=[f for f in files if os.path.basename(f) in q]
in_f=[f for f in files if os.path.basename(f) in fa]
lost=[f for f in files if f not in compiled and os.path.basename(f) not in q and os.path.basename(f) not in fa]
print("sources=%d compiled=%d queued=%d failed=%d lost=%d"%(len(files),len(compiled),len(in_q),len(in_f),len(lost)))
for f in lost[:20]: print("  LOST",f)
sys.exit(0 if not lost else 1)
PY
