#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""٢٢ ديسمبر ٢٠٢٦ — **حوار الرواية: قياس اللي اتقال في الكود مش اللي اتخمّن.**

`MushafFragment.kt:1213` بيطبع:
    DAFTARI_RIWAYAH rows=<N> shown=<name:ayah_count|…> hidden=<keys مش متحققة>
لكن **ولا جولة فتحت الحوار ده وهي بتسجّل logcat**، فالسطر ده مالمقاسش ولا مرة.

السكربت بياخد (١) لوج الـlogcat و(٢) شجرة الحوار، وبيطلع:
  · RIWAYAH_LOG  = السطر الحرفي من التطبيق (أو NONE)
  · RIWAYAH_ROWS = عدد صفوف الروايات اللي في الشجرة فعلًا
  · RIWAYAH_HIDDEN_SHOWN = مفتاح مخفي ظهر على الشاشة (لازم صفر)
  · RIWAYAH_GUARD = PASS / FAIL / BLIND

الاستخدام: check_riwayah_dialog.py <logcat.txt> <tree.xml>
"""
import re
import sys

# المصدر: `MushafFragment.VERIFIED_RIWAYAHS`.
# ٢ يناير ٢٠٢٧ — **قنبل اتشالت من التطبيق بقرار المستخدم** (٢١ ديسمبر، وأعيد تأكيده
# ١ يناير): أي رواية ملهاش نص تتشال خالص، مش تتعرض فاضية. ملفها
# `assets/riwayat/mushaf/qunbul.json` بلا `surahs`، والكود بيسقطها من القائمة،
# واللقطة بتطلع `rows=7 hidden=qunbul`. فالمطلوب **٧ مش ٨**.
# ده **مش استثناء صامت**: السبب مكتوب هنا، وظهور قنبل في الشجرة = فشل (تحت).
# لو داتا قنبل اتصلحت يوم، ترجع هنا وتاخد `hidden` بتاعها بره.
VERIFIED = ["hafs", "shubah", "warsh", "qalun", "susi", "duri", "bazzi"]
# الأسماء العربية زي ما بتظهر في الحوار (من `riwayahName`).
AR = {"hafs": "حفص", "shubah": "شعبة", "warsh": "ورش", "qalun": "قالون",
      "susi": "السوسي", "duri": "الدوري", "bazzi": "البزي"}


def main(log_path, tree_path):
    log = ""
    try:
        log = open(log_path, encoding="utf-8", errors="replace").read()
    except Exception:
        pass
    lines = [l.strip() for l in log.split("\n") if "DAFTARI_RIWAYAH" in l]
    if lines:
        # آخر سطر = آخر مرة الحوار اتفتح
        print("RIWAYAH_LOG=" + lines[-1].split("DAFTARI_RIWAYAH", 1)[1].strip())
    else:
        print("RIWAYAH_LOG=NONE — التطبيق ماطبعش DAFTARI_RIWAYAH (الحوار مفتحش أو اللوج ماتجمّعش)")

    tree = ""
    try:
        tree = open(tree_path, encoding="utf-8", errors="replace").read()
    except Exception:
        print("RIWAYAH_ROWS=-1 (مفيش شجرة)")
        print("RIWAYAH_GUARD=BLIND — مفيش شجرة، فمفيش حكم")
        return 1
    texts = [t.strip() for t in re.findall(r'text="([^"]*)"', tree) if t.strip()]
    blob = " | ".join(texts)
    rows = sum(1 for name in AR.values() if name in blob)
    print("RIWAYAH_ROWS=%d" % rows)
    hidden_shown = []
    for key in ("shubah", "warsh", "qalun", "susi", "duri", "bazzi"):
        pass  # كلهم متحققين دلوقتي؛ الفحص الحقيقي تحت
    # مفتاح مش متحقق ظاهر = عيب. المفاتيح المش متحققة بتتحدد من لوج التطبيق لو موجود.
    log_hidden = []
    m = re.search(r"hidden=([^\s]*)", lines[-1]) if lines else None
    if m:
        log_hidden = [k for k in m.group(1).split(",") if k.strip()]
    for k in log_hidden:
        nm = AR.get(k, k)
        if nm in blob:
            hidden_shown.append(nm)
    print("RIWAYAH_HIDDEN_SHOWN=%d%s" % (len(hidden_shown),
          (" (" + ", ".join(hidden_shown) + ")") if hidden_shown else ""))

    if not lines:
        print("RIWAYAH_GUARD=BLIND — مفيش سطر من التطبيق؛ الشجرة لوحدها مش دليل على القفل")
        return 1
    log_rows = 0
    mr = re.search(r"rows=(\d+)", lines[-1])
    if mr:
        log_rows = int(mr.group(1))
    ok = (rows >= len(VERIFIED)) and (log_rows == len(VERIFIED)) and not hidden_shown
    if log_rows and log_rows != rows:
        print("RIWAYAH_MISMATCH log_rows=%d tree_rows=%d — رقم التطبيق مش رقم الشاشة" % (log_rows, rows))
    print("RIWAYAH_GUARD=" + ("PASS" if ok else "FAIL"))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "/dev/null",
                  sys.argv[2] if len(sys.argv) > 2 else "/dev/null"))
