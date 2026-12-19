#!/usr/bin/env python3
# ١٩ ديسمبر ٢٠٢٦ — يقرا dump الـuiautomator ويطلّع إحداثيات زر فيه نص معيّن.
# الاستخدام: topic_tap.py <xml> <كلمة>
# بيطبع "x y" أو سلسلة فاضية لو مالقاش العقدة. الـdump هو الحكم، مش تخمين مكان.
import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else ''
needle = sys.argv[2] if len(sys.argv) > 2 else 'المزيد'
try:
    xml = open(path, encoding='utf-8', errors='replace').read()
except Exception:
    print('')
    sys.exit(0)

# الترتيب في الـdump: text قبل bounds في نفس العقدة (نفس ترتيب uiautomator).
for m in re.finditer(r'<node[^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if needle in m.group(1):
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print('%d %d' % (x, y))
        break
