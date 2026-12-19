#!/usr/bin/env python3
"""أول نص خطأ ظاهر في uiautomator dump — أو لا شيء.

الشاشة اللي بتفتح وبتعرض «تعذّر تحميل الكتاب» بتتحسب `opened=1` في التقرير،
وده تقرير بيكدب. الأداة دي بتطلّع نص الخطأ نفسه عشان يتحسب.

    python3 tools/verify/ui_error.py ui.xml
"""
import sys
import xml.etree.ElementTree as ET

PHRASES = ("تعذّر", "تعذر", "لا يوجد", "محتاج مصدر", "مش متاح", "لسه ما اتعملش", "لم يعد")


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: ui_error.py <dump.xml>", file=sys.stderr)
        return 2
    try:
        root = ET.parse(sys.argv[1]).getroot()
    except Exception:
        return 1
    for node in root.iter("node"):
        s = (node.get("text") or "").strip()
        if not s:
            continue
        for p in PHRASES:
            if p in s:
                print(s.replace("\n", " ")[:200])
                return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
