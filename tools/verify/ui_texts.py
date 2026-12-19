#!/usr/bin/env python3
"""يطبع كل النصوص الظاهرة في uiautomator dump مفصولة بـ | (الأول = عنوان الشاشة)."""
import sys
import xml.etree.ElementTree as ET

try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    print("")
    sys.exit(0)

out = []
for node in root.iter("node"):
    s = (node.get("text") or "").strip()
    if s:
        out.append(s)
print("|".join(out))
