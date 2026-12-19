#!/usr/bin/env python3
"""يبحث عن أول عنصر في uiautomator dump فيه النص المطلوب، ويطبع مركزه 'x y'.

الاستخدام: python3 ui_find.py ui.xml "العلم"
بيرجع 1 لو مفيش تطابق (والسكربت اللي بينادي عليه بيقرر يعمل إيه).
"""
import re
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) < 3:
        print("usage: ui_find.py <dump.xml> <needle>", file=sys.stderr)
        return 2
    path, needle = sys.argv[1], sys.argv[2]
    try:
        root = ET.parse(path).getroot()
    except Exception as exc:  # dump ناقص أو فاضي
        print(f"parse error: {exc}", file=sys.stderr)
        return 1
    for node in root.iter("node"):
        hay = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if needle and needle in hay:
            bounds = node.get("bounds") or ""
            nums = re.findall(r"-?\d+", bounds)
            if len(nums) == 4:
                x = (int(nums[0]) + int(nums[2])) // 2
                y = (int(nums[1]) + int(nums[3])) // 2
                print(f"{x} {y}")
                return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
