#!/usr/bin/env python3
"""مركز أول حقل إدخال (EditText) في uiautomator dump — يطبع 'x y' أو لا شيء.

الاستخدام: python3 ui_first_edit.py ui.xml
"""
import re
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: ui_first_edit.py <dump.xml>", file=sys.stderr)
        return 2
    try:
        root = ET.parse(sys.argv[1]).getroot()
    except Exception:
        return 1
    for node in root.iter("node"):
        if (node.get("class") or "").endswith("EditText"):
            nums = [int(x) for x in re.findall(r"-?\d+", node.get("bounds") or "")]
            if len(nums) == 4:
                print(f"{(nums[0] + nums[2]) // 2} {(nums[1] + nums[3]) // 2}")
                return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
