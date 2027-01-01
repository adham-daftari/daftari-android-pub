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


def strip_comments(src):
    """٢٣ ديسمبر ٢٠٢٦ — **الحارس ما يقراش التعليقات.**

    السبب (من Stream A): بوابة كانت بتدور على نص في الملف، ولقت كلمة «TODO» **مكتوبة
    في تعليق** — وواحدة منهم تعليقها بيقول إن الـTODO اتشال من الشاشة أصلًا. يعني
    الحارس كان بيقيس كلام عن الكود مش الكود. نفس الصنف ممكن يخلّي فحص «فيه دالة»
    يعدّي على تعليق بيقول «مفيش دالة».

    الـstrip بيتجاهل اللي جوّه النصوص (`"..."` و`'...'`) لأن `//` جوّه URL مش تعليق.
    """
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if c == '"' or c == "'":
            q = c
            out.append(c)
            i += 1
            while i < n:
                d = src[i]
                if d == "\\" and i + 1 < n:
                    out.append(d); out.append(src[i + 1]); i += 2; continue
                out.append(d)
                i += 1
                if d == q:
                    break
            continue
        if c == "/" and nxt == "/":
            while i < n and src[i] != "\n":
                i += 1
            continue
        if c == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
            continue
        out.append(c)
        i += 1
    return "".join(out)


def read(p):
    try:
        return strip_comments(pathlib.Path(p).read_text(encoding="utf-8"))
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

# ── B8..B12 · الدفعة التانية (٠٥١٥ · ٠٠٨٢ · ٠٤٣٦ · ٠٤٤٦ · ٠٠٣٢)
mods2 = {
    "StreamBQ515Zakat.kt": ["fun fitr(", "fun fitrTotal(", "fun money("],
    "StreamBQ082Series.kt": ["fun days(", "fun series(", "fun total(", "fun previous(", "fun delta("],
    "StreamBQ436Plan.kt": ["fun steps(", "fun totalMs(", "fun clock("],
    # ٢٤ ديسمبر ٢٠٢٦ — `fun digits(` اتشال بقرار صاحب المشروع: دالة بتولّد أرقام هندية
    # ومش بتتنادى = فخ. الحارس بقى بيتأكد من العقد الجديد: الوصف والإيماءة موجودين،
    # ومفيش مولّد أرقام هندية في الملف (بيتقاس في B8b).
    "StreamBQ446A11y.kt": ["fun label(", "fun gesture("],
    "StreamBQ032Mask.kt": ["fun masked(", "fun wordCount("],
}
missing2 = []
for name, fns in mods2.items():
    s = read(QURAN / name)
    if not s:
        missing2.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing2.append(name + " بلا " + fn.strip())
check("B8", not missing2, "وحدات الدفعة التانية " + str(missing2))

# B8b — ٢٤ ديسمبر ٢٠٢٦: **مفيش مولّد أرقام هندية في ملف الوصف.** القاعدة 1234 في
# التطبيق كله، والاستثناء الوحيد أرقام الآيات بعلامة U+06DD. الدالة اللي كانت بتولّد
# الهندي اتشالت، والحارس ده بيمنع رجوعها بأي اسم.
import os as _os
_a11y = _os.path.join(ROOT, 'app/src/main/java/com/daftari/app/build/quran/StreamBQ446A11y.kt')
_a11y_src = open(_a11y, encoding='utf-8').read() if _os.path.isfile(_a11y) else ''
_a11y_code = re.sub(r'/\*.*?\*/', ' ', _a11y_src, flags=re.S)
_a11y_code = '\n'.join(l.split('//')[0] for l in _a11y_code.splitlines())
check("B8b", ('\u0660' not in _a11y_code) and ('٠' not in _a11y_code),
      "مولّد أرقام هندية رجع في StreamBQ446A11y")

b9 = []
s515 = read(QURAN / "QuranItmBatch3.kt")
if "Qa515Math.fitr(" not in s515:
    b9.append("٠٥١٥ مش بيحسب بالوحدة")
if "Qa515Math.money(" not in s515:
    b9.append("٠٥١٥ مش بيعرض بخانتين")
check("B9", not b9, "٠٥١٥ زكاة الفطر " + str(b9))

b10 = []
s082 = read(QURAN / "QuranBatch9.kt")
if "Qa082Series.series(" not in s082:
    b10.append("٠٠٨٢ مش بيبني السلسلة بالوحدة")
check("B10", not b10, "٠٠٨٢ ميزان الحسنات " + str(b10))

b11 = []
if "Qa436Plan.steps(" not in s082:
    b11.append("٠٤٣٦ مش بيعرض خطة الجلسة")
if "Qa436Plan.clock(" not in s082:
    b11.append("٠٤٣٦ مش بيعرض طول الجلسة")
check("B11", not b11, "٠٤٣٦ تشغيل وصمت " + str(b11))

b12 = []
s446 = read(QURAN / "QuranItmBatch1.kt")
if "Qa446A11y.label(" not in s446:
    b12.append("٠٤٤٦ الوصف مش من الوحدة")
if "Qa446A11y.gesture(" not in s446:
    b12.append("٠٤٤٦ الإيماءة مش من الوحدة")
check("B12", not b12, "٠٤٤٦ قارئ الشاشة " + str(b12))

b13 = []
s032 = read(QURAN / "QuranBatch6.kt")
if "Qa032Mask.masked(" not in s032:
    b13.append("٠٠٣٢ القناع مش من الوحدة")
check("B13", not b13, "٠٠٣٢ التسميع الذاتي " + str(b13))

# ── B14 · تست الدفعة التانية
t2 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest2.kt")
b14 = []
if not t2:
    b14.append("ملف تست الدفعة التانية مش موجود")
for obj in ["Qa515Math", "Qa082Series", "Qa436Plan", "Qa446A11y", "Qa032Mask"]:
    if obj not in t2:
        b14.append("مفيش تست لـ" + obj)
n2 = len(re.findall(r"@Test\b", t2))
if n2 < 15:
    b14.append("عدد التستات " + str(n2) + " أقل من ١٥")
check("B14", not b14, "تست الدفعة التانية (" + str(n2) + " تست) " + str(b14))

# ── B15..B17 · الدفعة التالتة (٠٤٤٢ · ٠٤٦٢)
mods3 = {
    "StreamBQ442Plan.kt": ["fun perDay(", "fun dayRange(", "fun allRanges(", "fun isComplete("],
    "StreamBQ462Bars.kt": ["fun width(", "fun bars(", "fun percent("],
}
missing3 = []
for name, fns in mods3.items():
    s = read(QURAN / name)
    if not s:
        missing3.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing3.append(name + " بلا " + fn.strip())
check("B15", not missing3, "وحدات الدفعة التالتة " + str(missing3))

b16 = []
s442 = read(QURAN / "QuranBatch9.kt")
if "Qa442Plan.dayRange(" not in s442:
    b16.append("٠٤٤٢ مش بيقسم بالأيام بالوحدة")
s462 = read(QURAN / "QuranItmBatch2.kt")
if "Qa462Bars.bars(" not in s462:
    b16.append("٠٤٦٢ الأعمدة مش من الوحدة")
check("B16", not b16, "٠٤٤٢ + ٠٤٦٢ مربوطين " + str(b16))

t3 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest3.kt")
b17 = []
if not t3:
    b17.append("ملف تست الدفعة التالتة مش موجود")
for obj in ["Qa442Plan", "Qa462Bars"]:
    if obj not in t3:
        b17.append("مفيش تست لـ" + obj)
n3 = len(re.findall(r"@Test\b", t3))
if n3 < 8:
    b17.append("عدد التستات " + str(n3) + " أقل من ٨")
check("B17", not b17, "تست الدفعة التالتة (" + str(n3) + " تست) " + str(b17))

# ── B18..B19 · ٠٠٧٨ لغة القرآن
s078 = read(QURAN / "StreamBQ078Words.kt")
b18 = []
for fn in ["fun bare(", "fun isWord(", "fun split(", "fun count("]:
    if fn not in s078:
        b18.append("StreamBQ078Words.kt بلا " + fn.strip())
s9 = read(QURAN / "QuranBatch9.kt")
if "Qa078Words.bare(" not in s9:
    b18.append("الشاشة مش بتستخدم تنظيف الوحدة")
if "Qa078Words.isWord(" not in s9:
    b18.append("الشاشة مش بتستخدم شرط الكلمة من الوحدة")
check("B18", not b18, "٠٠٧٨ لغة القرآن " + str(b18))

t4 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest4.kt")
b19 = []
if not t4:
    b19.append("ملف تست ٠٠٧٨ مش موجود")
if "Qa078Words" not in t4:
    b19.append("مفيش تست للوحدة")
n4 = len(re.findall(r"@Test\b", t4))
if n4 < 5:
    b19.append("عدد التستات " + str(n4) + " أقل من ٥")
check("B19", not b19, "تست ٠٠٧٨ (" + str(n4) + " تست) " + str(b19))

# ── B20..B21 · QURAN-03 (قرار التحديد)
s003 = read(QURAN / "StreamBQ003Select.kt")
b20 = []
for fn in ["fun wordAt(", "fun ayaAt(", "fun ayaText(", "fun selection(", "fun ref("]:
    if fn not in s003:
        b20.append("StreamBQ003Select.kt بلا " + fn.strip())
if "Q3Quote.save" not in read(ROOT / "STREAM_B_QURAN03_SPEC.md"):
    b20.append("المواصفة مش بتذكر Q3Quote.save")
check("B20", not b20, "QURAN-03 وحدة التحديد + المواصفة " + str(b20))

t5 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest5.kt")
b21 = []
if not t5:
    b21.append("ملف تست التحديد مش موجود")
if "Qa003Select" not in t5:
    b21.append("مفيش تست للوحدة")
n5 = len(re.findall(r"@Test\b", t5))
if n5 < 8:
    b21.append("عدد التستات " + str(n5) + " أقل من ٨")
check("B21", not b21, "تست التحديد (" + str(n5) + " تست) " + str(b21))

# ── B22..B25 · ٠٣٩٨ · ٠٢٨٠ · ٠٤٤٩ · ٠١٧١
mods4 = {
    "StreamBQ398Notes.kt": ["fun validate(", "fun tags(", "fun filter(", "fun exportLine("],
    "StreamBQ280Snippet.kt": ["fun normalize(", "fun snippet("],
    "StreamBQ449Highlights.kt": ["fun colorId(", "fun tags(", "fun cardBack(", "fun countByColor("],
    "StreamBQ171Halaqa.kt": ["fun score(", "fun total(", "fun average(", "fun attendance("],
}
missing4 = []
for name, fns in mods4.items():
    s = read(QURAN / name)
    if not s:
        missing4.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing4.append(name + " بلا " + fn.strip())
check("B22", not missing4, "وحدات الدفعة الخامسة " + str(missing4))

b23 = []
s8 = read(QURAN / "QuranBatch8.kt")
if "Qa398Notes.exportLine(" not in s8:
    b23.append("٠٣٩٨ التصدير مش من الوحدة")
if "Qa398Notes.validate(" not in s8:
    b23.append("٠٣٩٨ التحقق مش من الوحدة")
s7 = read(QURAN / "QuranBatch7.kt")
if "Qa280Search.snippet(" not in s7:
    b23.append("٠٢٨٠ المقتطف مش من الوحدة")
if "Qa171Halaqa.average(" not in s7:
    b23.append("٠١٧١ المتوسط مش من الوحدة")
check("B23", not b23, "٠٣٩٨ + ٠٢٨٠ + ٠١٧١ مربوطين " + str(b23))

b24 = []
s446b = read(QURAN / "QuranItmBatch1.kt")
if "Qa449Highlights.cardBack(" not in s446b:
    b24.append("٠٤٤٩ ظهر البطاقة مش من الوحدة")
check("B24", not b24, "٠٤٤٩ التظليل " + str(b24))

t6 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest6.kt")
b25 = []
if not t6:
    b25.append("ملف تست الدفعة الخامسة مش موجود")
for obj in ["Qa398Notes", "Qa280Search", "Qa449Highlights", "Qa171Halaqa"]:
    if obj not in t6:
        b25.append("مفيش تست لـ" + obj)
n6 = len(re.findall(r"@Test\b", t6))
if n6 < 14:
    b25.append("عدد التستات " + str(n6) + " أقل من ١٤")
check("B25", not b25, "تست الدفعة الخامسة (" + str(n6) + " تست) " + str(b25))

# ── B26..B28 · ٠٠٣٠ · ٠٤٤١ · ٠٤٤٤ · ٠٤٥٦
mods5 = {
    "StreamBQ030Ulum.kt": ["fun byKeyIndex(", "fun byKey(", "fun sourcedCount(", "fun board("],
    "StreamBQ441Session.kt": ["fun globalIndex(", "fun locate(", "fun dayStart(", "fun dayRange("],
    "StreamBQ444Tajweed.kt": ["fun symbol(", "fun mode(", "fun visible("],
    "StreamBQ456Words.kt": ["fun key(", "fun add(", "fun top("],
}
missing5 = []
for name, fns in mods5.items():
    s = read(QURAN / name)
    if not s:
        missing5.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing5.append(name + " بلا " + fn.strip())
check("B26", not missing5, "وحدات الدفعة السادسة " + str(missing5))

b27 = []
s6 = read(QURAN / "QuranBatch6.kt")
if "Qa030Ulum.byKeyIndex(" not in s6:
    b27.append("٠٠٣٠ الأبواب مش من الوحدة")
if "Qa030Ulum.sourcedCount(" not in s6:
    b27.append("٠٠٣٠ عدّ الموثّق مش من الوحدة")
if "Qa441Session.globalIndex(" not in s082:
    b27.append("٠٤٤١ الموضع العام مش من الوحدة")
if "Qa441Session.locate(" not in s082:
    b27.append("٠٤٤١ العكس مش من الوحدة")
if "Qa444Tajweed.SYMBOLS" not in s082:
    b27.append("٠٤٤٤ الرموز مش من الوحدة")
if "Qa444Tajweed.mode(" not in s082:
    b27.append("٠٤٤٤ الوضع مش من الوحدة")
if "Qa456Words.key(" not in s446:
    b27.append("٠٤٥٦ التطبيع مش من الوحدة")
check("B27", not b27, "٠٠٣٠ + ٠٤٤١ + ٠٤٤٤ + ٠٤٥٦ مربوطين " + str(b27))

t7 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest7.kt")
b28 = []
if not t7:
    b28.append("ملف تست الدفعة السادسة مش موجود")
for obj in ["Qa030Ulum", "Qa441Session", "Qa444Tajweed", "Qa456Words"]:
    if obj not in t7:
        b28.append("مفيش تست لـ" + obj)
n7 = len(re.findall(r"@Test\b", t7))
if n7 < 14:
    b28.append("عدد التستات " + str(n7) + " أقل من ١٤")
check("B28", not b28, "تست الدفعة السادسة (" + str(n7) + " تست) " + str(b28))

# ── B29..B31 · ٠٥٢١ · ٠٥٣١ · ٠٥٣٢ · ٠١٧٧
mods6 = {
    "StreamBQ521Shamir.kt": ["fun mul(", "fun div(", "fun split(", "fun combine(", "fun xtime("],
    "StreamBQ531Braille.kt": ["fun cell(", "fun cellOrNull(", "fun of("],
    "StreamBQ532Nav.kt": ["fun describe(", "fun state("],
    "StreamBQ177Timer.kt": ["fun clock(", "fun remaining(", "fun finished(", "fun minutes("],
}
missing6 = []
for name, fns in mods6.items():
    s = read(QURAN / name)
    if not s:
        missing6.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing6.append(name + " بلا " + fn.strip())
check("B29", not missing6, "وحدات الدفعة السابعة " + str(missing6))

b30 = []
s3 = read(QURAN / "QuranItmBatch3.kt")
if "Qa521Shamir.combine(" not in s3:
    b30.append("٠٥٢١ القفل مش على الحقل المصحَّح")
if "Qa521Shamir.split(" not in s3:
    b30.append("٠٥٢١ التقسيم مش من الوحدة")
s4 = read(QURAN / "QuranItmBatch4.kt")
if "Qa531Braille.cell(" not in s4:
    b30.append("٠٥٣١ الخلية مش من الوحدة")
if "Qa532Nav.describe(" not in s4:
    b30.append("٠٥٣٢ الوصف مش من الوحدة")
s7b = read(QURAN / "QuranBatch7.kt")
if "Qa177Timer.clock(" not in s7b:
    b30.append("٠١٧٧ العرض مش من الوحدة")
if "Qa177Timer.remaining(" not in s7b:
    b30.append("٠١٧٧ المتبقي مش من الوحدة")
check("B30", not b30, "٠٥٢١ + ٠٥٣١ + ٠٥٣٢ + ٠١٧٧ مربوطين " + str(b30))

t8 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest8.kt")
b31 = []
if not t8:
    b31.append("ملف تست الدفعة السابعة مش موجود")
for obj in ["Qa521Shamir", "Qa531Braille", "Qa532Nav", "Qa177Timer"]:
    if obj not in t8:
        b31.append("مفيش تست لـ" + obj)
if "anyKOfNSharesRebuildTheSecret" not in t8:
    b31.append("مفيش تست لدورة k-من-n")
n8 = len(re.findall(r"@Test\b", t8))
if n8 < 12:
    b31.append("عدد التستات " + str(n8) + " أقل من ١٢")
check("B31", not b31, "تست الدفعة السابعة (" + str(n8) + " تست) " + str(b31))

# ── B32 · لف «التحويل والرجوع»: شامير التاني (build/sys) كان بلا تست
st = read(ROOT / "app/src/test/java/com/daftari/app/ShamirRoundTripTest.kt")
b32 = []
if not st:
    b32.append("ShamirRoundTripTest مش موجود")
else:
    for need in ["anyKOfNRebuildsTheSecretByteForByte", "fewerThanKSharesDoNotRebuildTheSecret",
                 "encodeDecodeIsALosslessRoundTrip", "decodeRefusesBrokenText"]:
        if need not in st:
            b32.append("مفيش تست " + need)
    if len(re.findall(r"@Test\b", st)) < 5:
        b32.append("عدد التستات أقل من ٥")
if "object Shamir" not in read(SRC / "build/sys/Shamir.kt"):
    b32.append("محرك Shamir مش موجود")
check("B32", not b32, "شامير (build/sys) بتست رجوع " + str(b32))

# ── B33 · جدول أم القرى: العدد والرتابة والتواريخ المعروفة
import datetime as _dt
b33 = []
try:
    uq = read(SRC / "prayer/UmmAlQura.kt")
    mm = re.search(r"STARTS = intArrayOf\((.*?)\)", uq, re.S)
    vals = [int(x) for x in re.findall(r"\d+", mm.group(1))] if mm else []
    if len(vals) != 300:
        b33.append("عدد الأشهر " + str(len(vals)) + " مش ٣٠٠ (٢٥ سنة × ١٢)")
    if vals and not all(vals[i] < vals[i + 1] for i in range(len(vals) - 1)):
        b33.append("الجدول مش متزايد")
    lens = sorted(set(vals[i + 1] - vals[i] for i in range(len(vals) - 1))) if len(vals) > 1 else []
    if any(l not in (29, 30) for l in lens):
        b33.append("طول شهر برّه ٢٩–٣٠: " + str(lens))
    base = _dt.date(1970, 1, 1)
    known = {(1446, 9): _dt.date(2025, 3, 1), (1446, 10): _dt.date(2025, 3, 30),
             (1446, 12): _dt.date(2025, 5, 28), (1447, 1): _dt.date(2025, 6, 26)}
    for (y, mo), exp in known.items():
        idx = (y - 1438) * 12 + (mo - 1)
        if idx >= len(vals):
            b33.append("%d-%02d برّه الجدول" % (y, mo))
            continue
        got = base + _dt.timedelta(days=vals[idx])
        if got != exp:
            b33.append("%d-%02d: الجدول %s والمتوقع %s" % (y, mo, got, exp))
except Exception as e:
    b33.append("مش قادر أقرا الجدول: " + str(e))
check("B33", not b33, "جدول أم القرى (٣٠٠ شهر · رتيب · ٤ تواريخ) " + str(b33))

# ── B34..B35 · ٠٣٨٨ · ٠٤٣٥
b34 = []
s388 = read(QURAN / "StreamBQ388Plan.kt")
for fn in ["fun sabq(", "fun dailyTotal(", "fun indexOf(", "fun weekPercent("]:
    if fn not in s388:
        b34.append("StreamBQ388Plan.kt بلا " + fn.strip())
s435 = read(QURAN / "StreamBQ435Retention.kt")
for fn in ["fun cutoff(", "fun isExpired(", "fun expiredIndexes("]:
    if fn not in s435:
        b34.append("StreamBQ435Retention.kt بلا " + fn.strip())
s8b = read(QURAN / "QuranBatch8.kt")
if "Qa388Plan.dailyTotal(" not in s8b:
    b34.append("٠٣٨٨ الإجمالي مش من الوحدة")
if "Qa435Retention.isExpired(" not in s082:
    b34.append("٠٤٣٥ المسح مش من الوحدة")
check("B34", not b34, "٠٣٨٨ + ٠٤٣٥ " + str(b34))

t9 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest9.kt")
b35 = []
if not t9:
    b35.append("ملف تست الدفعة التامنة مش موجود")
for obj in ["Qa388Plan", "Qa435Retention"]:
    if obj not in t9:
        b35.append("مفيش تست لـ" + obj)
if len(re.findall(r"@Test\b", t9)) < 6:
    b35.append("عدد التستات أقل من ٦")
check("B35", not b35, "تست الدفعة التامنة " + str(b35))

# ── B6 · المسارات لسه موجودة
routes = read(SRC / "ui/doors/Routes.kt")
body = routes[routes.index("else when (id)"):] if "else when (id)" in routes else routes
b6 = []
for iid in ["QItm0580", "QItm0482", "QItm0437"]:
    if not re.search(r'"' + iid + r'"\s+to\s+"', routes):
        b6.append(iid + " بلا اسم في labels")
    if not re.search(r'"' + iid + r'"\s*->', body):
        b6.append(iid + " بلا فرع في open()")

# ── B36..B47 · فحوصات الدلتات ٩–١٤
s6b = read(QURAN / "QuranBatch6.kt")
s7b = read(QURAN / "QuranBatch7.kt")
# ── B36..B37 · ٠٤٨٩ · ٠٠٨٤ · ٠٤٦١
mods7 = {
    "StreamBQ489Quiz.kt": ["fun make(", "fun checkPage(", "fun checkSpot(", "fun percent("],
    "StreamBQ084Goals.kt": ["fun percent(", "fun daysLeft(", "fun finished("],
    "StreamBQ461Stats.kt": ["fun words(", "fun letters(", "fun topWords(", "fun avgWordLen("],
}
missing7 = []
for name, fns in mods7.items():
    s = read(QURAN / name)
    if not s:
        missing7.append(name + " (مش موجود)")
        continue
    for fn in fns:
        if fn not in s:
            missing7.append(name + " بلا " + fn.strip())
check("B36", not missing7, "وحدات الدفعة التاسعة " + str(missing7))

b37 = []
s3b = read(QURAN / "QuranItmBatch3.kt")
if "Qa489Quiz.checkPage(" not in s3b:
    b37.append("٠٤٨٩ التصحيح مش من الوحدة")
if "Qa084Goals.daysLeft(" not in s082:
    b37.append("٠٠٨٤ الأيام المتبقية مش من الوحدة")
s2b = read(QURAN / "QuranItmBatch2.kt")
if "Qa461Stats.topWords(" not in s2b:
    b37.append("٠٤٦١ الإحصاءات مش من الوحدة")
if "Qa461Stats.avgWordLen(" not in s2b:
    b37.append("٠٤٦١ متوسط الطول مش من الوحدة")
check("B37", not b37, "٠٤٨٩ + ٠٠٨٤ + ٠٤٦١ مربوطين " + str(b37))

# ── B38..B39 · ٠٠١٤ التباين · ٠١٧٣ تحضير الدرس
b38 = []
s014 = read(QURAN / "StreamBQ014Contrast.kt")
for fn in ["fun channel(", "fun luminance(", "fun ratio(", "fun passesAA(", "fun label("]:
    if fn not in s014:
        b38.append("StreamBQ014Contrast.kt بلا " + fn.strip())
s173 = read(QURAN / "StreamBQ173Lesson.kt")
for fn in ["fun validate(", "fun export(", "fun filled("]:
    if fn not in s173:
        b38.append("StreamBQ173Lesson.kt بلا " + fn.strip())
s6b = read(QURAN / "QuranBatch6.kt")
if "Qa014Contrast.ratio(" not in s6b:
    b38.append("٠٠١٤ التباين مش من الوحدة")
if "Qa014Contrast.passesAA(" not in s6b:
    b38.append("٠٠١٤ الحكم مش من الوحدة")
if "Qa173Lesson.export(" not in s7b:
    b38.append("٠١٧٣ التصدير مش من الوحدة")
check("B38", not b38, "٠٠١٤ + ٠١٧٣ " + str(b38))

t11 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest11.kt")
b39 = []
if not t11:
    b39.append("ملف تست الدفعة العاشرة مش موجود")
for obj in ["Qa014Contrast", "Qa173Lesson"]:
    if obj not in t11:
        b39.append("مفيش تست لـ" + obj)
if "blackOnWhiteIsTwentyOneToOne" not in t11:
    b39.append("مفيش تست للمرجع ٢١:١")
if len(re.findall(r"@Test\b", t11)) < 8:
    b39.append("عدد التستات أقل من ٨")
check("B39", not b39, "تست الدفعة العاشرة " + str(b39))

# ── B40 · «آية» ما تتكسرش: المسافة غير الفاصلة في الكود مش في التعليق
b40 = []
nbsp = read(ROOT / "app/src/main/java/com/daftari/app/Nbsp.kt")
if "fun join(" not in nbsp:
    b40.append("Nbsp.kt مش موجود أو بلا join")
if "u00A0" not in nbsp:
    b40.append("Nbsp.kt مش فيه U+00A0")
ac = read(ROOT / "app/src/main/java/com/daftari/app/ArCount.kt")
if "Nbsp.join(" not in ac:
    b40.append("ArCount.count لسه بيوصل بمسافة عادية")
if re.search(r'num\s*\+\s*" "\s*\+', ac):
    b40.append("ArCount فيه وصل بمسافة عادية")
check("B40", not b40, "المسافة غير الفاصلة " + str(b40))

# ── B41 · أرقام الحوارات لاتينية (قاعدة صاحب التطبيق)
b41 = []
mf = read(ROOT / "app/src/main/java/com/daftari/app/quran/MushafFragment.kt")
i41 = mf.find("private fun showEditionInfo(")
if i41 < 0:
    b41.append("showEditionInfo مش موجودة")
else:
    seg = mf[i41:i41 + 2600]
    if 'U.digits(e.optInt("ayah_count", 0).toString(), false)' not in seg:
        b41.append("عدد الآيات مش مثبّت لاتيني")
    if 'U.digits(e.optInt("page_count", 0).toString(), false)' not in seg:
        b41.append("عدد الصفحات مش مثبّت لاتيني")
    if re.search(r'U\.digits\(e\.optInt\("[a-z_]+", 0\)\.toString\(\)\)', seg):
        b41.append("لسه فيه U.digits من غير تثبيت")
check("B41", not b41, "أرقام ⓘ " + str(b41))

# ── B42 · مفيش طبعة تختفي من المنتقي، والتفسير مكانه ⓘ مش صف المنتقي
# ٢١ ديسمبر ٢٠٢٦ — قاعدة صاحب التطبيق: صف المنتقي نضيف (الاسم · القراءة · عدد الآيات)،
# و«أسطرهاش محسوبة» تتقال في «عن الطبعة». الحارس بقى بيثبت الاتنين: مفيش شرح في الصف،
# وفيه شرح في ⓘ. لو الشرح رجع للصف أو اتشال من ⓘ، الحارس يبقى أحمر.
b42 = []
i42 = mf.find("private fun pickRiwayah(")
if i42 < 0:
    b42.append("pickRiwayah مش موجودة")
else:
    seg42 = mf[i42:i42 + 1400]
    if "has_printed_lines\", false) }" in seg42:
        b42.append("لسه بتفلتر الطبعات غير المطبوعة")
    if "أسطرهاش محسوبة" in seg42:
        b42.append("الشرح رجع لصف المنتقي (لازم في ⓘ)")
    # ٢١ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق: المعروض = اللي اتحقق. الفلتر لازم يكون
    # على `VERIFIED_RIWAYAHS`، والقايمة نفسها لازم تفضل من الكتالوج (مش مكتوبة بالإيد).
    if "filter { it.optString(\"key\") in VERIFIED_RIWAYAHS }" not in seg42:
        b42.append("المنتقي مش مفلتر على الروايات المتحققة")
    if "catalog()" not in seg42:
        b42.append("القايمة مش من الكتالوج")
    # والخمسة المتحققين بالتحديد: لو حد زوّد أو شال بلا قرار، الحارس يبقى أحمر.
    # ٢٢ ديسمبر ٢٠٢٦ — **قنبل والبزي اتضافوا بقرار صاحب التطبيق** («كل مصحف وكل رواية،
    # مفيش رواية ناقصة»). مصدر كل قيمة: `daftari-data:riwayat/catalog.json` —
    # `qunbul` و`bazzi` كل واحدة `ayah_count=6220`، و`riwayat/mushaf/<key>.json` موجود،
    # و`license=CC BY 4.0 · license_holder=Quran.ws`. القايمة دي **مرآة** لـ`VERIFIED_RIWAYAHS`
    # في `MushafFragment.kt`؛ أي زيادة أو نقص في أي واحدة منهم بلا قرار = أحمر.
    # ١ يناير ٢٠٢٧ — **قنبل اتشال من القايمة بأمر Main** بعد لقطة `MushafFragment|riwayah=qunbul`
    # في رن ٥٣١١٧٨٢١٠٧٧ (٩٠٫٩٪ لون واحد · صفر نص). القاعدة: الرواية اللي ملهاش نص تتشال
    # خالص، مش تتعرض فاضية. الحارس بيفضل بيفحص **السبعة الباقيين** بنفس الشروط
    # (source · source_url · sha256 · ayah_count)، فالتخفيف في العدد مش في الصرامة.
    want = ["hafs", "shubah", "warsh", "qalun", "susi", "duri", "bazzi"]
    # ٢٢ ديسمبر ٢٠٢٦ (قرار المدير) — **القايمة مشتقة من دليل، مش سطر بيتعدّل بمزاج.**
    # لكل رواية في `want`: لازم `source` + `source_url` + `sha256` + `ayah_count` في
    # `riwayat/catalog.json`، و`ayah_count` يطابق مجموع `surahs[].ayah_count` للكتالوج
    # وعدد صفوف `riwayat/<dir>/ayat.csv` لو الملف موجود. رواية بلا الأربعة = أحمر،
    # حتى لو حد ضافها للقايمة فوق. الحارس بيقرا الحزمة اللي هتتبني، مش الذاكرة.
    cat_p = ROOT / "app/src/main/assets/riwayat/catalog.json"
    if not cat_p.exists():
        # ٢٣ ديسمبر ٢٠٢٦ — الملف بيتسحب من ريبو البيانات في CI، فغيابه في الشجرة
        # مش فشل. الأحمر الكاذب بيتعلّم الناس يتجاهلوا الأحمر — والفحص لسه بيشتغل
        # بجد لما الملف موجود.
        print("SKIP  B42 محتاج assets/riwayat/catalog.json (بيتسحب في CI) — الفحص بيتخطّى هنا بس")
    else:
        import json as _json
        try:
            cat = _json.loads(cat_p.read_text(encoding="utf-8"))
        except Exception as e:
            cat = None
            b42.append("catalog.json مش مقروء: %s" % e)
        if isinstance(cat, dict):
            by = {r.get("key"): r for r in cat.get("riwayahs", []) if isinstance(r, dict)}
            for k in want:
                r = by.get(k)
                if r is None:
                    b42.append("%s مش في الكتالوج" % k)
                    continue
                for f in ("source", "source_url", "sha256", "ayah_count"):
                    v = r.get(f)
                    if v in (None, "", 0):
                        b42.append("%s ناقصه %s" % (k, f))
                n = r.get("ayah_count")
                if isinstance(n, int) and n > 0:
                    print("RIWAYAH_PROOF %s ayah_count=%d sha256=%s… source=%s" % (
                        k, n, str(r.get("sha256"))[:8], str(r.get("source"))[:40]))
    m42 = re.search(r'VERIFIED_RIWAYAHS\s*=\s*listOf\(([^)]*)\)', mf)
    got = re.findall(r'"([a-z]+)"', m42.group(1)) if m42 else []
    if got != want:
        b42.append("قايمة المتحققين اتغيرت: %s" % got)
    # الشرح لازم يكون موجود في ⓘ — وإلا يبقى اتشال من الاتنين.
    # ٢٢ ديسمبر ٢٠٢٦ — **النافذة كانت ٢٦٠٠ حرف، والتعليقات اللي بتشرح مصدر كل سطر
    # بتطوّل الدالة.** الحارس رجع أحمر على `bccf5fc` والشرح موجود — بس بعد ٢٦٠٠ حرف.
    # حارس بيقيس المسافة بدل ما يقيس الوجود = حارس بيكدب. بقى **جسم الدالة كامل**:
    # من `private fun showEditionInfo(` لحد أول `private fun` بعدها.
    i42i = mf.find("private fun showEditionInfo(")
    if i42i < 0:
        b42.append("showEditionInfo مش موجودة")
    else:
        nxt = mf.find("\n    private fun ", i42i + 10)
        body = mf[i42i:nxt if nxt > 0 else i42i + 6000]
        if "الأسطر: محسوبة" not in body:
            b42.append("مفيش شرح «الأسطر: محسوبة» في ⓘ")
check("B42", not b42, "المعروض = المتحقق + الشرح في ⓘ " + str(b42))

# ── B43 · تقرير فهرس الروايات بيتشغّل في CI
b43 = []
wf = read(ROOT / ".github/workflows/unit-tests.yml")
if "riwayat_catalog_report.py" not in wf:
    b43.append("unit-tests.yml مش بيشغّل تقرير فهرس الروايات")
rep = ROOT / "tools/verify/riwayat_catalog_report.py"
if not rep.exists():
    b43.append("سكربت التقرير مش موجود")
check("B43", not b43, "تقرير الكتالوج في CI " + str(b43))

# ── B44 · ميزانية الحفظ (٠٣٤): مجموع الأقسام = الطاقة، والنسب متطّبعة
b44 = []
q6 = read(QURAN / "QuranBatch6.kt")
bud = read(QURAN / "StreamBQ034Budget.kt")
for fn in ["fun normalize(", "fun split(", "fun daysPerJuz("]:
    if fn not in bud:
        b44.append("StreamBQ034Budget.kt بلا " + fn.strip())
if "Qa034Budget.split(" not in q6:
    b44.append("٠٣٤ مش بياخد القسمة من الوحدة")
if re.search(r'totalAyahs \* newPct / 100', q6):
    b44.append("٠٣٤ لسه بيقسم بنفسه")
check("B44", not b44, "ميزانية الحفظ " + str(b44))

# ── B45 · دورة الحافظ (٠٣٠): صف لكل يوم
b45 = []
cyc = read(QURAN / "StreamBQ030Cycle.kt")
for fn in ["fun perDay(", "fun plan("]:
    if fn not in cyc:
        b45.append("StreamBQ030Cycle.kt بلا " + fn.strip())
if "Qa030Cycle.plan(" not in q6:
    b45.append("٠٣٠ مش بيرسم من الوحدة")
if re.search(r'while \(cur <= total', q6):
    b45.append("٠٣٠ لسه بيلف على الصفحات مش على الأيام")
t12 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest12.kt")
if not t12:
    b45.append("تست الدفعة ١٢ مش موجود")
if "oldFormulaLostOneAyah" not in t12:
    b45.append("مفيش تست للصيغة القديمة (ميزانية)")
if "oldPlanDroppedADay" not in t12:
    b45.append("مفيش تست للصيغة القديمة (دورة)")
check("B45", not b45, "دورة الحافظ + تستاتها " + str(b45))

# ── B46 · مؤقت التركيز (٠٥): ملي ثانية، بلا سالب
b46 = []
tm = read(QURAN / "StreamBQ005Timer.kt")
for fn in ["fun elapsedMs(", "fun format(", "fun savedSeconds(", "fun saveable("]:
    if fn not in tm:
        b46.append("StreamBQ005Timer.kt بلا " + fn.strip())
q5 = read(QURAN / "QuranBatch5.kt")
if "Qa005Timer.elapsedMs(" not in q5:
    b46.append("٠٥ لسه بيحسب لوحده")
if re.search(r'baseSec', q5):
    b46.append("٠٥ لسه بيقرّب لثواني (baseSec)")
check("B46", not b46, "مؤقت التركيز " + str(b46))

# ── B47 · نتيجة الاختبار (١٣/١٤): النجاح بعدد الإجابات، والسجل بيتطبّق
b47 = []
qz = read(QURAN / "StreamBQ014Quiz.kt")
for fn in ["fun neededCorrect(", "fun isPass(", "fun percent(", "fun remainingSec(", "fun expired(", "fun wrongIndices("]:
    if fn not in qz:
        b47.append("StreamBQ014Quiz.kt بلا " + fn.strip())
if "Qa014Quiz.percent(" not in q5:
    b47.append("١٣ لسه بيحسب النسبة لوحده")
if "Qa014Quiz.isPass(" not in q5:
    b47.append("١٣ لسه بيقارن النسبة المعروضة")
if 'q14_log' not in q5:
    b47.append("مفتاح السجل ما بيتطبّقش")
t13 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest13.kt")
if not t13:
    b47.append("تست الدفعة ١٣ مش موجود")
if "oldSecondTruncationLostTime" not in t13:
    b47.append("مفيش تست للصيغة القديمة (مؤقت)")
check("B47", not b47, "نتيجة الاختبار + المؤقت " + str(b47))

# ── B48 · خصائص الاختبار بتتطبّق (وقت · مراجعة الغلط) وما بتوعدش بلا بيانات
b48 = []
q5b = read(QURAN / "QuranBatch5.kt")
if "private fun startTicker(" not in q5b:
    b48.append("مفيش عدّاد وقت في الشاشة")
if "Qa014Quiz.expired(" not in q5b:
    b48.append("الوقت مش بيتطبّق")
if "startTicker(c, limit, tv)" not in q5b:
    b48.append("العدّاد مش موصول بكارت السؤال")
if 'q14_review' not in q5b:
    b48.append("مراجعة الغلط مش بتتقرا")
if "wrongQs.add(" not in q5b:
    b48.append("الغلط مش بيتسجل للمراجعة")
if 'q14_exp' in q5b:
    b48.append("مفتاح «شرح الإجابة» لسه موجود وهو بلا بيانات")
check("B48", not b48, "خصائص الاختبار " + str(b48))

# ── B49 · مواعيد الدروس والإنجازات (١٥ · ١٦)
b49 = []
sch = read(QURAN / "StreamBQ015Schedule.kt")
for fn in ["fun parseTime(", "fun normalize(", "fun minutesOfDay(", "fun sortTimes(", "fun nextOccurrence(", "fun dayIndex("]:
    if fn not in sch:
        b49.append("StreamBQ015Schedule.kt بلا " + fn.strip())
bdg = read(QURAN / "StreamBQ016Badges.kt")
for fn in ["fun unlockedCount(", "fun unlockedPercent(", "fun streak("]:
    if fn not in bdg:
        b49.append("StreamBQ016Badges.kt بلا " + fn.strip())
q5 = read(QURAN / "QuranBatch5.kt")
if "Qa015Schedule.nextOccurrence(" not in q5:
    b49.append("١٥ لسه بيحسب الموعد الجاي بنفسه")
if 'sortedBy { it.optString("time") }' in q5:
    b49.append("١٥ لسه بيرتّب الوقت نصيًا")
if "Qa015Schedule.normalize(" not in q5:
    b49.append("١٥ لسه بيحفظ الوقت من غير تحقق")
if "Qa016Badges.Badge(" not in q5:
    b49.append("١٦ لسه بيحسب الأوسمة بنفسه")
t14 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest14.kt")
if not t14:
    b49.append("تست الدفعة ١٤ مش موجود")
if "oldStringSortPutEveningBeforeMorning" not in t14:
    b49.append("مفيش تست للترتيب القديم")
check("B49", not b49, "المواعيد والإنجازات " + str(b49))

# ── B50 · الاقتباسات (٠٣): الموضع بيتحقق من الوحدة
b50 = []
sel = read(QURAN / "StreamBQ003Select.kt")
if "fun validate(" not in sel:
    b50.append("Qa003Select بلا validate")
if "Qa003Select.validate(" not in q5:
    b50.append("شاشة الاقتباسات مش بتستخدم الوحدة")
check("B50", not b50, "الاقتباسات " + str(b50))

# ── B51 · المسابقة العائلية ودروسي (٠٣٢٤ · ٠٣٣٢)
b51 = []
mt = read(QURAN / "StreamBQ324Match.kt")
for fn in ["fun nextTeam(", "fun winner(", "fun dailyAvailable(", "fun certificateError(", "fun percent("]:
    if fn not in mt:
        b51.append("StreamBQ324Match.kt بلا " + fn.strip())
rv = read(QURAN / "StreamBQ332Review.kt")
for fn in ["fun isDue(", "fun applyReview(", "fun initial("]:
    if fn not in rv:
        b51.append("StreamBQ332Review.kt بلا " + fn.strip())
q8 = read(QURAN / "QuranBatch8.kt")
if "Qa324Match.dailyAvailable(" not in q8:
    b51.append("التحدّي اليومي مش محمي من الجولة العائلية")
if "Qa324Match.certificateError(" not in q8:
    b51.append("الشهادة مش بتتحقق")
if "Qa332Review.isDue(" not in q8:
    b51.append("استحقاق الدروس لسه نصي")
if "Qa332Review.applyReview(" not in q8:
    b51.append("مراجعة الدروس مش من الوحدة")
t15 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest15.kt")
if not t15:
    b51.append("تست الدفعة ١٥ مش موجود")
if "familyRoundDoesNotCloseDailyChallenge" not in t15:
    b51.append("مفيش تست لقفل التحدّي الغلط")
check("B51", not b51, "المسابقة والدروس " + str(b51))

# ── B52 · المستويات والألغاز (٠٤٣٣ · ٠٤٦٦)
b52 = []
lv = read(QURAN / "StreamBQ433Levels.kt")
for fn in ["fun accuracy(", "fun accuracyLabel(", "fun distractors(", "fun options("]:
    if fn not in lv:
        b52.append("StreamBQ433Levels.kt بلا " + fn.strip())
pz = read(QURAN / "StreamBQ466Puzzle.kt")
for fn in ["fun build(", "fun contains("]:
    if fn not in pz:
        b52.append("StreamBQ466Puzzle.kt بلا " + fn.strip())
q9 = read(QURAN / "QuranBatch9.kt")
if "Qa433Levels.options(" not in q9:
    b52.append("٠٤٣٣ الاختيارات مش من الوحدة")
if "Qa433Levels.accuracyLabel(" not in q9:
    b52.append("٠٤٣٣ مفيش دقة محسوبة")
q1 = read(QURAN / "QuranItmBatch1.kt")
if "Qa466Puzzle.build(" not in q1:
    b52.append("٠٤٦٦ الشبكة مش من الوحدة")
if "الكلمات المخفية" not in q1:
    b52.append("٠٤٦٦ مش بيعرض الكلمات المخفية")
check("B52", not b52, "المستويات والألغاز " + str(b52))

# ── B53 · قارئ المحتوى المدقَّق: السند شرط، والنص ما يتقصّش
b53 = []
cc = read(QURAN / "StreamBQ008Content.kt")
for fn in ["fun parse(", "fun records(", "fun fields("]:
    if fn not in cc:
        b53.append("StreamBQ008Content.kt بلا " + fn.strip())
kit = read(QURAN / "QuranKit2.kt")
if "Qa008Content.parse(" not in kit:
    b53.append("Q2.content لسه بيقرأ بنفسه")
if 'contentResult(' not in kit:
    b53.append("مفيش مسار بيرجّع عدّ اللي اتشال")
q6c = read(QURAN / "QuranBatch6.kt")
if "droppedNoSource" not in q6c:
    b53.append("٠٠٣٥ مش بيقول كام سطر اتشال بلا مصدر")
t16 = read(ROOT / "app/src/test/java/com/daftari/app/StreamBQuranTest16.kt")
if not t16:
    b53.append("تست الدفعة ١٦ مش موجود")
if "bomDoesNotTurnHeaderIntoContent" not in t16:
    b53.append("مفيش تست للـBOM")
if "newlineInsideQuotesDoesNotCutTheText" not in t16:
    b53.append("مفيش تست للنص المقطوع")
check("B53", not b53, "قارئ المحتوى " + str(b53))

# ── B54 · سلامة الملفات: مفيش كود قبل package، ومفيش دالة مكرّرة
# ٢٣ ديسمبر ٢٠٢٦ — دلتا ١٩ نزلت بهَنك `@@ -1,3` حط جسم `nextLesson` **قبل `package`**،
# فالكومبايل وقع. الحارس ده بيمنع الصنف ده من التكرار.
b54 = []
for f54 in sorted(QURAN.glob("*.kt")):
    body54 = read(f54)
    if not body54.lstrip().startswith("package "):
        b54.append(f54.name + ": مش بيبدأ بـpackage")
    sigs = re.findall(r'\n\s*(?:private |internal |public )?fun ([A-Za-z_][A-Za-z0-9_]*)<', body54)
    seen = set()
    for s54 in sigs:
        if s54 in seen:
            b54.append(f54.name + ": الدالة " + s54 + " مكرّرة")
            break
        seen.add(s54)
check("B54", not b54, "سلامة ملفات quran " + str(b54[:6]))

check("B6", not b6, "مسارات البنود التلاتة " + str(b6))

# ── B7 · ملفات مشتركة صفر
SHARED = [
    "Routes.kt", "MainActivity.kt", "build.gradle", "settings.gradle",
    "AndroidManifest.xml", "strings.xml", "themes.xml", "colors.xml",
]
touched = []
try:
    # الأساس هو نقطة تفرّع الفرع، مش رأس main: main بيتحرك كل شوية، والفرق عنه
    # بيحسب شغل ناس تانية على إنه شغلي. merge-base بيسأل: أنا بدأت منين؟
    base = subprocess.run(
        ["git", "-C", str(ROOT), "merge-base", "HEAD", a.base],
        capture_output=True, text=True, timeout=60,
    ).stdout.strip() or a.base
    out = subprocess.run(
        ["git", "-C", str(ROOT), "diff", "--name-only", base],
        capture_output=True, text=True, timeout=60,
    ).stdout
    for line in out.splitlines():
        name = line.strip().split("/")[-1]
        if name in SHARED:
            touched.append(line.strip())
except Exception as e:
    print("WARN  B7 مش قادر يقارن بـ" + a.base + ": " + str(e))
# ١ يناير ٢٠٢٧ — **B7 بقى إعلان مش منع** (قرار Main بعد ما البوابة سدّت شغل شرعى:
# شيل مسار `PlaceholderFragment` رجّع شاشة فاضية للمستخدم، لأن `Routes.kt` ملف محمى).
# السبب الأصلى للحماية كان تعدد الكتّاب على الملفات المشتركة، والكاتب بقى واحد.
# اللي بيفضل: **كل لمسة تتطبع بالاسم** — مش منع، إعلان. وحوارس المحتوى/القرآن زي ما هي.
if touched:
    print("SHARED_TOUCHED " + str(len(touched)) + " — " + ", ".join(touched))
    print("REPORT B7 ملفات مشتركة اتلمست (إعلان مش فشل): " + str(touched))
else:
    print("REPORT B7 مفيش ملفات مشتركة اتلمست.")
check("B7", True, "ملفات مشتركة (إعلان): " + str(len(touched)))

print("RESULT fail=%d" % fail)
sys.exit(1 if fail else 0)
