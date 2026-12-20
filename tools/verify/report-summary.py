#!/usr/bin/env python3
"""ملخّص تقرير جولة المسارات — الأرقام اللي بتهم، بالترتيب.

    python3 tools/verify/report-summary.py routes-report.csv
"""
import csv
import sys


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: report-summary.py <routes-report.csv>", file=sys.stderr)
        return 2
    rows = list(csv.DictReader(open(sys.argv[1], encoding="utf-8")))

    def n(k):
        return sum(1 for r in rows if (r.get(k) or "") == "1")

    print("ROUTES_TOTAL=%d" % len(rows))
    print("ROUTES_OPENED=%d" % n("opened"))
    print("ROUTES_FATAL=%d" % n("fatal"))
    print("ROUTES_BLANK=%d" % n("blank"))
    print("ROUTES_LOGGED=%d" % n("logged"))
    # 19 ديسمبر 2026: الحقل الفاضي معناه «مش مقاس» مش صفر. لو فيه صف مش مقاس
    # الرقم الكلي مجهول والأداة بتفشل — صفر رقم واثق، والمجهول اعتراف.
    same_unmeasured = sum(1 for r in rows if not (r.get("same_as_home") or "").strip())
    print("ROUTES_SAME_AS_HOME=%d" % n("same_as_home"))
    print("ROUTES_SAME_AS_HOME_UNMEASURED=%d" % same_unmeasured)
    print("ROUTES_WITH_ERROR=%d" % sum(1 for r in rows if (r.get("error_text") or "").strip()))

    for label, key in (("FATAL", "fatal"), ("BLANK", "blank"), ("SAME_AS_HOME", "same_as_home")):
        picked = [r for r in rows if (r.get(key) or "") == "1"]
        if picked:
            print("--- %s (%d) ---" % (label, len(picked)))
            for r in picked[:40]:
                print("  %s" % r["route"])

    errs = [r for r in rows if (r.get("error_text") or "").strip()]
    if errs:
        print("--- WITH_ERROR (%d) ---" % len(errs))
        for r in errs[:40]:
            print("  %-24s %s" % (r["route"], r["error_text"][:90]))

    if same_unmeasured:
        # ٢١ ديسمبر ٢٠٢٦ — الرسالة كانت بتقول «بلا عنوان شاشة» وده كان **غلط**: العنوان
        # موجود في عمود `title`، اللي ناقص هو عمود المقارنة نفسه (الأساس ما اتقاسش).
        # الرسالة بتقول اللي حصل بالظبط: العمود مجهول، والسبب في لوج الجولة.
        print("SAME_AS_HOME=UNKNOWN — %d صف عمود same_as_home فيه فاضي (الأساس مش مقاس). "
              "شوف BASELINE_* في لوج الجولة." % same_unmeasured)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
