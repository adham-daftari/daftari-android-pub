#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس الحروف التالفة (U+FFFD) في شجرة المحتوى.

ليه: ١ يناير ٢٠٢٧ — المدقق لقى ٧٦ حديث فيهم `U+FFFD` (REPLACEMENT CHARACTER) جوّه الكلمة.
يعني النص اتكسر وقت الترميز والحرف الأصلي ضاع، والمستخدم بيقرا «إِسْح��اقُ» بدل «إِسْحَاقُ»
في تطبيق ديني. ده مش شكل، ده محتوى.

**الحارس على الداتا الأم مش على الـassets:** حارس على الـassets بيمسك العيب بعد ما اشتغل،
وحارس على الداتا بيمنعه من الأساس.

الاستخدام:
    python3 tools/verify/check_fffd.py                 # يفحص DAFTARI_DATA أو app/src/main/assets
    python3 tools/verify/check_fffd.py --root PATH     # شجرة معيّنة
    python3 tools/verify/check_fffd.py --selftest      # يتأكد إن الأداة نفسها بتشوف الحرف

**نمط السقف المتناقص (ratchet)** — قرار Main ١ يناير ٢٠٢٧: الحارس بيمسك **الزيادة** مش الموجود.
فيه ٣١٧ حرف تالف في شجرة المحتوى كلها (مقيس في رن ٥٣١٢٦٦٤٦٧٣ — مش ١٣٢ اللي كان
في `hadith/` لوحدها)، ووقف كل بناء لحد ما يتصلحوا بيوقف المسار الحرج (اللقطات).
فالحارس بيسجّل العدد الحالي كسقف: **زيادة = فشل**، **نقص = تحديث السقف تلقائيًا**،
ولما يوصل صفر السقف بيبقى صفر والحارس بيبقى حارس كامل بلا إعداد.

الخروج: ٠ سليم · ١ فيه زيادة · ٢ الشجرة مش موجودة
"""
import argparse
import os
import pathlib
import sys

BAD = "\ufffd"
EXTS = {".json", ".jsonl", ".csv", ".txt", ".md", ".xml"}
SKIP_DIRS = {"__pycache__", ".git", "build", "node_modules"}


def scan(root):
    """يرجّع قايمة (المسار النسبي، العدد، أول مثالين) لكل ملف فيه حرف تالف."""
    hits = []
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            if pathlib.Path(name).suffix.lower() not in EXTS:
                continue
            path = pathlib.Path(dirpath) / name
            try:
                text = path.read_text(encoding="utf-8", errors="replace")
            except OSError:
                continue
            n = text.count(BAD)
            if not n:
                continue
            examples = []
            start = 0
            while len(examples) < 2:
                i = text.find(BAD, start)
                if i < 0:
                    break
                examples.append(text[max(0, i - 20):i + 20].replace("\n", " "))
                start = i + 1
            hits.append((str(path.relative_to(root)), n, examples))
    hits.sort(key=lambda h: (-h[1], h[0]))
    return hits


def selftest():
    """الأداة اللي ما بتتحققش من نفسها بتموت بصمت."""
    import tempfile
    with tempfile.TemporaryDirectory() as d:
        pathlib.Path(d, "ok.json").write_text('{"a":"نص سليم"}', encoding="utf-8")
        pathlib.Path(d, "bad.json").write_text('{"a":"ن��فْسٌ"}', encoding="utf-8")
        hits = scan(d)
        if len(hits) != 1 or hits[0][0] != "bad.json" or hits[0][1] != 2:
            print("SELFTEST FAIL — الحارس مش شايف الحرف التالف:", hits)
            return 1
        print("SELFTEST OK — الحارس بيشوف التالف وسايب السليم")
        return 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=None)
    ap.add_argument("--ceiling", default=None, help="ملف السقف (افتراضي tools/verify/fffd-ceiling.txt)")
    ap.add_argument("--no-ratchet", action="store_true", help="فشل على أي حرف (بعد ما السقف يوصل صفر)")
    ap.add_argument("--selftest", action="store_true")
    a = ap.parse_args()

    if a.selftest:
        return selftest()

    root = a.root or os.environ.get("DAFTARI_DATA") or "app/src/main/assets"
    p = pathlib.Path(root)
    if not p.is_dir():
        print("FFFD_SCAN root=%s — الشجرة مش موجودة" % root)
        return 2

    hits = scan(p)
    total = sum(h[1] for h in hits)
    files = len(hits)

    ceil_path = pathlib.Path(a.ceiling or (pathlib.Path(__file__).resolve().parent / "fffd-ceiling.txt"))
    try:
        ceiling = int(ceil_path.read_text(encoding="utf-8").strip().split()[0])
    except Exception:
        ceiling = 0  # مفيش سقف = صفر مسموح

    print("FFFD: %d (السقف %d) — %d ملف" % (total, ceiling, files))
    for rel, n, ex in hits:
        print("  FFFD %s — %d حرف" % (rel, n))
        for e in ex:
            print("      مثال: %s" % e)

    if a.no_ratchet and total:
        print("FFFD=FAIL — %d حرف تالف (%d ملف). النص ده بيوصل المستخدم مكسور." % (total, files))
        return 1
    if total > ceiling:
        print("FFFD=FAIL — زاد %d حرف عن السقف (%d ← %d). ممنوع تلف جديد يدخل."
              % (total - ceiling, ceiling, total))
        return 1
    if total < ceiling:
        try:
            ceil_path.write_text("%d\n" % total, encoding="utf-8")
            print("FFFD=RATCHET — السقف نزل %d ← %d (الدين بيقل)" % (ceiling, total))
        except OSError as e:
            print("FFFD=RATCHET — السقف نزل %d ← %d (مش قادر أكتب الملف: %s)" % (ceiling, total, e))
    if total == 0:
        print("FFFD=OK — صفر حرف تالف")
    else:
        print("FFFD=OK (سقف) — %d حرف معروف، مش مسموح بزيادة" % total)
    return 0


if __name__ == "__main__":
    sys.exit(main())
