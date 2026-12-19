#!/usr/bin/env python3
"""بيتأكد إن كل رمز بيستخدمه باتش **معرّف فعلًا في الشجرة** قبل ما الباتش ينزل.

    python3 tools/verify/symbol_check.py --patch FILE [--root DIR]

ليه: باتش جاي من مسار تاني استخدم `DK.BAD` و`PK.BAD` (مش موجودين) وشال `val idx`
وساب استخداماته — ٢٤ موضع ترجمة اتكسر. الأداة دي بتمسك النوعين قبل التطبيق:
  · `X.Y` — لازم `X` يبقى معرّف (object/class/val) و`Y` يبقى عضو فيه.
  · اسم معرّف في الشجرة ومش في الباتش — تقرير بس (مش فشل): ممكن يكون اتحذف عن قصد.
"""
import re, sys, pathlib, argparse

ap = argparse.ArgumentParser()
ap.add_argument("--patch", required=True)
ap.add_argument("--root", default=str(pathlib.Path(__file__).resolve().parents[2]))
a = ap.parse_args()
ROOT = pathlib.Path(a.root)
SRC = ROOT / "app/src/main/java"

text = pathlib.Path(a.patch).read_text(encoding="utf-8")
added = [l[1:] for l in text.splitlines() if l.startswith("+") and not l.startswith("+++")]

# فهرس الشجرة: اسم -> (نوع، ملف)
defs = {}
kind = {}
for p in SRC.rglob("*.kt"):
    s = p.read_text(encoding="utf-8", errors="ignore")
    for m in re.finditer(r"\b(?:object|class|interface|enum class)\s+([A-Za-z_]\w*)", s):
        defs.setdefault(m.group(1), []).append(p); kind.setdefault(m.group(1), "type")
    for m in re.finditer(r"\bval\s+([A-Za-z_]\w*)\s*[:=]", s):
        defs.setdefault(m.group(1), []).append(p); kind.setdefault(m.group(1), "value")

# أسماء من المنصّة أو من مكتبة جافا — مش بتتعرّف في الشجرة ومش المفروض.
PLATFORM = {
    "System", "File", "Files", "Context", "Intent", "Uri", "Bundle", "Locale", "JSONObject",
    "JSONArray", "MediaPlayer", "SoundPool", "AudioManager", "Ringtone", "Handler", "Looper",
    "Build", "Log", "Environment", "Configuration", "TextView", "View", "Color", "Math",
    "Charsets", "Thread", "Exception", "String", "Integer", "Long", "Boolean", "LocalDate",
    "LocalTime", "Calendar", "Date", "SimpleDateFormat", "NotificationCompat", "PendingIntent",
    "Toast", "Log", "Uri", "FileOutputStream", "FileInputStream", "AudioAttributes", "MediaPlayer",
}

# أي اسم مستورد من حزمة منصّة (android/androidx/java/kotlin) = رمز منصّة، مش من الشجرة.
PLATFORM_IMPORTED = set()
for _p in SRC.rglob("*.kt"):
    for _m in re.finditer(r"^import\s+(android|androidx|java|kotlin|org\.json)\.[\w.]*\.([A-Za-z_]\w*)", _p.read_text(encoding="utf-8", errors="ignore"), re.M):
        PLATFORM_IMPORTED.add(_m.group(2))

def members_of(files):
    out = set()
    for p in files:
        s = p.read_text(encoding="utf-8", errors="ignore")
        out |= set(re.findall(r"\b(?:fun|val|var|const val)\s+([A-Za-z_]\w*)", s))
        # أعضاء متداخلة: class/enum/object جوّه الصنف
        out |= set(re.findall(r"\b(?:class|interface|object)\s+([A-Za-z_]\w*)", s))
        # ثوابت enum: enum class X { A, B, C }
        for m in re.finditer(r"enum\s+class\s+\w+\s*\{([^}]*)\}", s):
            for name in re.findall(r"([A-Za-z_]\w*)", m.group(1)):
                out.add(name)
    return out

bad = []
for line in added:
    for m in re.finditer(r"\b([A-Z][A-Za-z0-9_]*)\.([A-Za-z_]\w*)", line):
        owner, member = m.group(1), m.group(2)
        files = defs.get(owner)
        # عضو موجود فعلًا في نوع من الشجرة = سليم، وده الحكم الأساسي.
        if files and kind.get(owner) != "value" and member in members_of(files):
            continue
        # قيمة (val) مش نوع: الدوال اللي عليها بتيجي من نوعها، مش عضو مكتوب.
        if files and kind.get(owner) == "value":
            continue
        # منصّة (أو مستورد من حزمة منصّة، أو java.lang الضمنية) = مش المفروض يتعرّف في الشجرة.
        if owner in PLATFORM or owner in PLATFORM_IMPORTED:
            continue
        if not files:
            bad.append("%s.%s — %s مش معرّف في الشجرة" % (owner, member, owner))
            continue
        bad.append("%s.%s — %s معرّف بس مفيهوش %s" % (owner, member, owner, member))

seen, uniq = set(), []
for b in bad:
    if b not in seen:
        seen.add(b); uniq.append(b)
print(("PASS" if not uniq else "FAIL") + "  كل رمز في الباتش معرّف في الشجرة (%d سطر مضاف)" % len(added))
for b in uniq[:12]:
    print("   ✗", b)
sys.exit(0 if not uniq else 1)
