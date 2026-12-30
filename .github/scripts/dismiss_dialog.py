#!/usr/bin/env python3
# ٣٠ ديسمبر ٢٠٢٦ — **قفل حوارات أول تشغيل قبل التسجيل.**
# سبب الملف: جولة الـ٦٠ شاشة طلعت كلها بحوار «لكي يصل الأذان في وقته» فوقها
# (رن 52647634017) — الحوار بيغطي نص الشاشة، فالفيديو ما يصلحش.
# الطريقة: نسحب شجرة الـuiautomator، وندوّر على زرار إغلاق معروف، وندوس مركزه.
# لو مفيش حوار، الملف بيخرج بصفر وما بيعملش حاجة.
import re
import subprocess
import sys

DISMISS = ["لاحقًا", "لاحقا", "ليس الآن", "تمام", "Got it", "موافق"]

def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True).stdout

def main():
    for attempt in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("shell", "cat", "/sdcard/ui.xml")
        if not xml:
            print("DISMISS no-dump attempt=%d" % attempt)
            return 0
        for label in DISMISS:
            pat = r'text="' + re.escape(label) + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'
            m = re.search(pat, xml)
            if not m:
                continue
            x1, y1, x2, y2 = map(int, m.groups())
            cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
            adb("shell", "input", "tap", str(cx), str(cy))
            print("DISMISS tapped=%s at=%d,%d attempt=%d" % (label, cx, cy, attempt))
            return 0
        # مفيش حوار — نخرج
        print("DISMISS none attempt=%d" % attempt)
        return 0
    return 0

if __name__ == "__main__":
    sys.exit(main())
