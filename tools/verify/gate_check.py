#!/usr/bin/env python3
"""فاحص البوابات: بيقدر يفشل على مخالفة متعمدة — مش أداة always-pass.

    python3 tools/verify/gate_check.py [--root DIR]

G1 · كل ملف بيشغّل صوت لازم يكون فيه نداء بوابة ترخيص قبل التشغيل.
G2 · بوابة الترخيص نفسها لازم تسأل عن **وجود الملف** (مش عن حقل في البيانات) ويكون فيها فرع منع.
G3 · كل ملف بيبعت إشعار لازم يسأل عن ساعات الهدوء.
G4 · دالة استقبال إشعارات مالهاش أي مستدعي = كود ميت بيدّعي إنه موصول.
"""
import pathlib, re, sys, argparse

ap = argparse.ArgumentParser()
ap.add_argument("--root", default=str(pathlib.Path(__file__).resolve().parents[2]))
a = ap.parse_args()
ROOT = pathlib.Path(a.root).resolve()
SRC = ROOT / "app/src/main/java/com/daftari/app"
# **الشجرة اللي بتتفحص بتتطبع قبل أي نتيجة.** بوابة بتقول PASS على شجرة مش المقصودة
# أسوأ من بوابة حمرا — السطر ده بيخلّي السؤال ده مستحيل (١٨ ديسمبر ٢٠٢٦).
print("root: %s" % ROOT)
if not SRC.is_dir():
    print("FAIL  G0 الشجرة مش موجودة: %s" % SRC)
    sys.exit(2)
PKGS = ["build/sys", "build/quran", "build/pray", "build/dhikr"]
files = []
for p in PKGS:
    files += sorted((SRC / p).glob("*.kt"))

def read(p): return p.read_text(encoding="utf-8")
fail = 0

# ── G1
bad = []
for p in files:
    s = read(p)
    plays = ("MediaPlayer()" in s or "SoundPool(" in s) and re.search(r"(?<![.\w])start\(\)", s)
    if not plays: continue
    if not re.search(r"SysBAudio\.(admit|claim|claimUri|claimLicensed)\(", s):
        bad.append(p.name)
print(("PASS" if not bad else "FAIL") + "  G1 gate before playback " + str(bad))
fail += bool(bad)

# ── G2
audio = SRC / "build/sys/SysBAudio.kt"
s = read(audio) if audio.exists() else ""
has_fs = bool(re.search(r"\.exists\(\)", s))
has_block = "BLOCK" in s
ok = has_fs and has_block
print(("PASS" if ok else "FAIL") + "  G2 gate checks the real file (exists=%s, block=%s)" % (has_fs, has_block))
fail += (not ok)

# ── G3
bad = []
for p in files:
    s = read(p)
    if "NotificationCompat.Builder" in s or ".notify(" in s:
        if not re.search(r"inQuiet|SysBQuiet\.allowed|allowedNow", s):
            bad.append(p.name)
print(("PASS" if not bad else "FAIL") + "  G3 quiet checked before notifying " + str(bad))
fail += bool(bad)

# ── G4
allsrc = "\n".join(read(p) for p in SRC.rglob("*.kt"))
dead = []
for p in files:
    for m in re.finditer(r"fun (handle|receive|onReceive)\(([^)]*)\)\s*[:{]", read(p)):
        name = m.group(1)
        if not re.search(r"\.%s\(" % name, allsrc):
            dead.append("%s.%s" % (p.stem, name))
print(("PASS" if not dead else "FAIL") + "  G4 receivers have a caller " + str(dead))
fail += bool(dead)

# ── G5 · كل مكان بيحاول يجيب حاجة من الشبكة بيسأل حارس «بلا شبكة»
NET = re.compile(r"openConnection|HttpURLConnection|URL\(\"https?://|URL\(url\)|URL\(u\)|URL\(MODEL_URL\)")
# ملفات الشبكة اللي الحارس بيغطيها من نقطة واحدة (النداء في ملف تاني)
COVERED = {
    "sync/android/Http.kt": "SyncFacade.onRedirect",
    "sync/android/DriveClient.kt": "SyncFacade.driveClient",
    "app/data/packs/Downloader.kt": "AndroidNetworkStatus.isOnline",
}
unguarded = []
guarded = 0
for p in SRC.rglob("*.kt"):
    s = read(p)
    if not NET.search(s):
        continue
    rel = str(p.relative_to(SRC.parent.parent.parent.parent.parent))
    if "SysBOffline.allowed" in s or any(rel.endswith(k) for k in COVERED):
        guarded += 1
    else:
        unguarded.append(rel)
print(("PASS" if not unguarded else "FAIL") + "  G5 offline gate before every network call (%d guarded)" % guarded + (" " + str(unguarded) if unguarded else ""))
fail += bool(unguarded)

# ── G6 · اللغة: مفيش نص إنجليزي في الواجهة، والإعداد بيتقرا فعلًا
SINK = re.compile(r"(setText\(|\.text\s*=|B2\.t\(|B4\.text\(|Ui\.body\(|Ui\.heading\(|toast\(|T\.toast\(|S\.info\(|S\.note\(|S\.empty\(|kv\()")
LIT = re.compile(r'"([^"\\\n]{6,})"')
ENG = re.compile(r"^[A-Za-z][A-Za-z0-9 ,.:!?'\u2019\-\u2013()]*$")
eng = []
for p in SRC.rglob("*.kt"):
    for i, line in enumerate(read(p).splitlines(), 1):
        t = line.strip()
        if t.startswith(("*", "//")) or not SINK.search(line):
            continue
        for m in LIT.finditer(line):
            v = m.group(1)
            if re.search("[\u0600-\u06FF]", v) or not ENG.match(v) or len(v.split()) < 2:
                continue
            if any(k in v for k in ("http", "www.", "UTF", "%s", "%d", "/")):
                continue
            eng.append("%s:%d %s" % (p.name, i, v[:40]))
main = read(SRC / "MainActivity.kt") if (SRC / "MainActivity.kt").exists() else ""
reads_lang = "SysBLang.code(" in main
ok6 = (not eng) and reads_lang
print(("PASS" if ok6 else "FAIL") + "  G6 language: no English in UI (%d) + MainActivity reads the setting (%s)" % (len(eng), reads_lang))
if eng:
    print("   ", eng[:6])
fail += (not ok6)

# ── G7 · مفيش إحالة على PATCHES (ملف مش موجود) في نص أو تعليق
pat = []
for p in SRC.rglob("*.kt"):
    if "PATCHES" in read(p):
        pat.append(p.name)
print(("PASS" if not pat else "FAIL") + "  G7 no PATCHES references " + str(pat))
fail += bool(pat)

print("---\nfailures: %d" % fail)
sys.exit(0 if fail == 0 else 1)
