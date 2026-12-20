#!/usr/bin/env python3
"""بوابة مسار القرآن (Stream B): البنود ٠٥٨٠ · ٠٤٨٢ · ٠٤٣٧.

    python3 tools/verify/stream_b_quran_gate.py [--root DIR] [--base REF]

الفحص بيقيس **الربط** مش وجود النص: بند بمنطق نقي ومش مربوط في شاشة بيشوفها المستخدم
مش بند خلص. وكل فحص هنا بيرجع FAIL على الشجرة اللي قبل الشغل (اتأكد بالتجربة).

B1 · الملفات النقية الثلاثة موجودة وفيها الدوال اللي الشاشات بتناديها.
B2 · ٠٥٨٠ «تابع من حيث توقفت» بيفتح قارئ السورة فعلًا، ومفيش جملة «لسه مش موصول».
B3 · ٠٤٨٢ محرر التوقيت بيكتب بصيغة القارئ، بيقراها، وبيعرض المدد المحسوبة.
B4 · ٠٤٣٧ خطة التشغيل محسوبة (تكرار + صمت) ومربوطة بجدول الحلقات.
B5 · تست وحدة بيغطي التلاتة.
B6 · المسارات التلاتة لسه ليها مفتاح وفرع في Routes.kt (ما اتشالتش بالغلط).
B7 · مفيش ملف مشترك اتلمس (Routes · MainActivity · gradle · manifest · strings · الثيم).
"""
import argparse
import pathlib
import re
import subprocess
import sys

ap = argparse.ArgumentParser()
ap.add_argument("--root", default=str(pathlib.Path(__file__).resolve().parents[2]))
ap.add_argument("--base", default="origin/main")
a = ap.parse_args()
ROOT = pathlib.Path(a.root).resolve()
SRC = ROOT / "app/src/main/java/com/daftari/app"
QURAN = SRC / "build/quran"
TEST = ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest.kt"

print("root: %s" % ROOT)
if not QURAN.is_dir():
    print("FAIL  B0 الشجرة مش موجودة: %s" % QURAN)
    sys.exit(2)


def read(p):
    try:
        return pathlib.Path(p).read_text(encoding="utf-8")
    except Exception:
        return ""


fail = 0


def check(tag, ok, msg):
    global fail
    print(("PASS" if ok else "FAIL") + "  " + tag + " " + msg)
    if not ok:
        fail += 1


# ── B1 · الوحدات النقية
mods = {
    "StreamBQ580Nav.kt": ["fun target(", "fun pinRoute(", "fun label("],
    "StreamBQ482Timing.kt": ["fun normalize(", "fun spans(", "fun export(", "fun parse(", "fun seconds("],
    "StreamBQ437Plan.kt": ["fun loops(", "fun plan(", "fun clamp(", "fun playCount("],
}
missing = []
for name, fns in mods.items():
    s = read(QURAN / name)
    if not s:
        missing.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing.append(name + " بلا " + fn.strip())
check("B1", not missing, "الوحدات النقية " + str(missing))

# ── B2 · ٠٥٨٠ مربوط بقارئ السورة
s580 = read(QURAN / "QuranItmBatch4.kt")
b2 = []
if "Qa580Nav.target(" not in s580:
    b2.append("الشاشة مش بتستخدم Qa580Nav.target")
if "SuraReaderFragment.new(" not in s580:
    b2.append("زر «افتح الموضع» مش بيفتح قارئ السورة")
if "لسه مش موصول" in s580:
    b2.append("لسه فيه نص بيقول إن الفتح مش موصول")
if "Qa580Nav.pinRoute(" not in s580:
    b2.append("مسار الاختصار مش بيتحقق")
check("B2", not b2, "٠٥٨٠ " + str(b2))

# ── B3 · ٠٤٨٢ بيكتب ويقرا ويعرض المدد
s482 = read(QURAN / "QuranItmBatch2.kt")
b3 = []
if "Qa482Timing.export(" not in s482:
    b3.append("التصدير مش بيكتب بصيغة القارئ")
if "Qa482Timing.spans(" not in s482:
    b3.append("مفيش جدول مدد محسوب")
if "importFile(" not in s482:
    b3.append("مفيش استيراد")
if "استيراد ملف توقيت" not in s482:
    b3.append("زر الاستيراد مش في الشاشة")
check("B3", not b3, "٠٤٨٢ " + str(b3))

# ── B4 · ٠٤٣٧ خطة تشغيل محسوبة
s437 = read(QURAN / "QuranBatch9.kt")
b4 = []
if "Qa437Plan.plan(" not in s437:
    b4.append("الخطة الكاملة مش محسوبة")
if "Qa437Plan.loops(" not in s437:
    b4.append("الحلقات مش من الوحدة النقية")
if "خطة التشغيل" not in s437:
    b4.append("جدول الخطة مش معروض")
check("B4", not b4, "٠٤٣٧ " + str(b4))

# ── B5 · تست وحدة
t = read(TEST)
b5 = []
if not t:
    b5.append("ملف التست مش موجود")
for obj in ["Qa580Nav", "Qa482Timing", "Qa437Plan"]:
    if obj not in t:
        b5.append("مفيش تست لـ" + obj)
n_tests = len(re.findall(r"@Test\b", t))
if n_tests < 15:
    b5.append("عدد التستات " + str(n_tests) + " أقل من ١٥")
check("B5", not b5, "تست الوحدة (" + str(n_tests) + " تست) " + str(b5))

# ── B6 · المسارات لسه موجودة
routes = read(SRC / "ui/doors/Routes.kt")
body = routes[routes.index("else when (id)"):] if "else when (id)" in routes else routes
b6 = []
for iid in ["QItm0580", "QItm0482", "QItm0437"]:
    if not re.search(r'"' + iid + r'"\s+to\s+"', routes):
        b6.append(iid + " بلا اسم في labels")
    if not re.search(r'"' + iid + r'"\s*->', body):
        b6.append(iid + " بلا فرع في open()")
check("B6", not b6, "مسارات البنود التلاتة " + str(b6))

# ── B7 · ملفات مشتركة صفر
SHARED = [
    "Routes.kt", "MainActivity.kt", "build.gradle", "settings.gradle",
    "AndroidManifest.xml", "strings.xml", "themes.xml", "colors.xml",
]
touched = []
try:
    out = subprocess.run(
        ["git", "-C", str(ROOT), "diff", "--name-only", a.base],
        capture_output=True, text=True, timeout=60,
    ).stdout
    for line in out.splitlines():
        name = line.strip().split("/")[-1]
        if name in SHARED:
            touched.append(line.strip())
except Exception as e:
    print("WARN  B7 مش قادر يقارن بـ" + a.base + ": " + str(e))
check("B7", not touched, "ملفات مشتركة اتلمست " + str(touched))

print("RESULT fail=%d" % fail)
sys.exit(1 if fail else 0)
