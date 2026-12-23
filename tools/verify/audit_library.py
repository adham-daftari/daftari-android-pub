#!/usr/bin/env python3
"""تدقيق ملفات المتون (library/books/*.jsonl) بنفس القواعد المستخدمة في البناء.

الاستخدام:
    python3 audit_library.py <مجلد الملفات> [--csv audit.csv]

القواعد (نفس قواعد المحوِّل oi2jsonl.py):
  يتشال من النص: ms\\d+ · @QB@/@QE@/@MATN@/@QUR@ وأي @MARKER@ · ### AUTO · :section:
                 PageV\\d+P\\d+ · أي وسم HTML · ~~ · # مفردة في الطرفين
  سجل نصه بعد التنضيف أقل من 10 حروف = يتشال (أرقام صفحات يتيمة، كسور)
  سجل فيه كلمة لاتينية (٣ حروف أو أكتر) = يتشال (سطر حقوق الناشر المطبوع)
  الأرقام العربية-الهندية (٠-٩) تفضل زي ما هي — دي أرقام أصلية في المتن المطبوع
  استثناء معروف: في ملف القرآن سجل واحد قصير («الر» / «طه» / «يس») وهو آية حقيقية، مش عيب
"""
import json
import os
import re
import sys

MS = re.compile(r"\bms\d+\b")
HTML = re.compile(r"<[^>]{1,200}>")
MARK = re.compile(r"@\s*[A-Za-z_]{2,}\s*@")
PAGE = re.compile(r"PageV\d+P\d+")
AUTO = re.compile(r"###\s*AUTO")
SECTION = re.compile(r":section:\d*")
TILDE = re.compile(r"~~+")
LATIN_WORD = re.compile(r"[A-Za-z]{3,}")
HINDI = re.compile(r"[\u0660-\u0669\u06f0-\u06f9]")


def clean(t: str) -> str:
    t = HTML.sub(" ", t)
    t = t.replace("@QB@", "« ").replace("@QE@", " »")
    t = MARK.sub(" ", t)
    t = PAGE.sub(" ", t)
    t = AUTO.sub(" ", t)
    t = SECTION.sub(" ", t)
    t = MS.sub(" ", t)
    t = TILDE.sub(" ", t)
    t = re.sub(r"(^|\s)#(\s|$)", " ", t)
    return re.sub(r"\s+", " ", t).strip(" .-~#")


def audit_file(path):
    recs = []
    bad_json = 0
    with open(path, encoding="utf-8") as fh:
        for i, line in enumerate(fh):
            if not line.strip():
                continue
            try:
                o = json.loads(line)
            except Exception:
                bad_json += 1
                continue
            if i == 0:
                continue
            recs.append(o.get("text", ""))
    empty = [t for t in recs if not t.strip()]
    short = [t for t in recs if 0 < len(t.strip()) < 10]
    dirty = [t for t in recs if (MS.search(t) or HTML.search(t) or MARK.search(t)
                                  or PAGE.search(t) or AUTO.search(t) or SECTION.search(t)
                                  or TILDE.search(t))]
    latin = [t for t in recs if LATIN_WORD.search(t)]
    repl = sum(t.count("\ufffd") for t in recs)
    hindi = sum(len(HINDI.findall(t)) for t in recs)
    return {
        "file": os.path.basename(path),
        "records": len(recs),
        "empty": len(empty),
        "short": len(short),
        "dirty": len(dirty),
        "latin": len(latin),
        "replacement_char": repl,
        "hindi_digits": hindi,
        "bad_json": bad_json,
        "first": (recs[0][:40] if recs else ""),
        "last": (recs[-1][-40:] if recs else ""),
        "latin_sample": (latin[0][:80] if latin else ""),
        "dirty_sample": (dirty[0][:80] if dirty else ""),
    }


GUARD_COLUMNS = ("empty", "short", "dirty", "latin", "replacement_char", "bad_json")


def guard(d):
    """بوابة البناء: أي ملف فيه عيب في أعمدة [GUARD_COLUMNS] بيوقف البناء.

    ٢٣ ديسمبر ٢٠٢٦ — القاعدة اللي اتكسرت فعلًا: ٢٠ ملف متن دخلوا المكتبة وفيهم
    `ms####` و`@QB@` و`PageV01P213` وHTML في **كل سجل**، والجولة قالت «٢٤/٢٤ بيرسموا
    متن» لأنها بتقيس إن في نص، مش إن النص نضيف. البوابة دي بتقيس النضافة.
    """
    files = sorted(f for f in os.listdir(d) if f.endswith(".jsonl"))
    if not files:
        print(f"AUDIT_GUARD FAIL — مفيش ملفات .jsonl في {d}")
        return 1
    rows = [audit_file(os.path.join(d, f)) for f in files]
    bad = [r for r in rows if any(r[c] for c in GUARD_COLUMNS)]
    print(f"AUDIT_GUARD files={len(rows)} records={sum(r['records'] for r in rows)} "
          f"bad={len(bad)}")
    for r in bad:
        print(f"  DIRTY file={r['file']} empty={r['empty']} short={r['short']} dirty={r['dirty']} "
              f"latin={r['latin']} fffd={r['replacement_char']} badjson={r['bad_json']} "
              f"sample={r['dirty_sample'][:60] or r['latin_sample'][:60]}")
    if bad:
        print(f"AUDIT_GUARD FAIL — {len(bad)} ملف فيه عيب")
        return 1
    print("AUDIT_GUARD OK — صفر سجل وسخ · صفر لاتيني · صفر FFFD · صفر JSON فاسد · صفر سجل قصير")
    return 0


def selftest():
    """أحمر لازم يفشل، أخضر لازم يعدّي — حارس ما اتجرّبش في الحمرة = حارس مش موجود."""
    import tempfile, shutil
    cases = []
    root = tempfile.mkdtemp(prefix="audit-guard-")
    try:
        clean_dir = os.path.join(root, "clean")
        os.makedirs(clean_dir)
        with open(os.path.join(clean_dir, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            fh.write(json.dumps({"book": "رأس"}, ensure_ascii=False) + "\n")
            fh.write(json.dumps({"text": "بسم الله الرحمن الرحيم وبه نستعين"}, ensure_ascii=False) + "\n")
        cases.append(("أخضر: متن نضيف", clean_dir, 0))

        dirty_dir = os.path.join(root, "dirty")
        os.makedirs(dirty_dir)
        with open(os.path.join(dirty_dir, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            fh.write(json.dumps({"book": "رأس"}, ensure_ascii=False) + "\n")
            fh.write(json.dumps({"text": "@QB@ بسم الله ms1687 PageV01P213 @QE@"}, ensure_ascii=False) + "\n")
        cases.append(("أحمر: بقايا ترميز في السجل", dirty_dir, 1))

        latin_dir = os.path.join(root, "latin")
        os.makedirs(latin_dir)
        with open(os.path.join(latin_dir, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            fh.write(json.dumps({"book": "رأس"}, ensure_ascii=False) + "\n")
            fh.write(json.dumps({"text": "حقوق الطبع محفوظة Dar al-Kutub للناشر"}, ensure_ascii=False) + "\n")
        cases.append(("أحمر: كلمة لاتينية (سطر حقوق)", latin_dir, 1))

        short_dir = os.path.join(root, "short")
        os.makedirs(short_dir)
        with open(os.path.join(short_dir, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            fh.write(json.dumps({"book": "رأس"}, ensure_ascii=False) + "\n")
            fh.write(json.dumps({"text": "١٢٣"}, ensure_ascii=False) + "\n")
        cases.append(("أحمر: سجل أقل من ١٠ حروف", short_dir, 1))

        bad = 0
        for label, path, want in cases:
            rc = guard(path)
            got = 0 if rc == 0 else 1
            mark = "OK" if got == want else "WRONG"
            print(f"SELFTEST {mark} — {label} (متوقع {'أخضر' if want == 0 else 'أحمر'} · "
                  f"طلع {'أخضر' if got == 0 else 'أحمر'})")
            if got != want:
                bad += 1
        if bad:
            print(f"SELFTEST FAIL — {bad} حالة من {len(cases)}")
            return 1
        print(f"SELFTEST OK — {len(cases)} حالة، الحارس بيمسك الحمرا وبيسيب الأخضر")
        return 0
    finally:
        shutil.rmtree(root, ignore_errors=True)


def main():
    if "--selftest" in sys.argv:
        return selftest()
    if "--guard" in sys.argv:
        return guard(sys.argv[sys.argv.index("--guard") + 1])
    d = sys.argv[1]
    out_csv = None
    if "--csv" in sys.argv:
        out_csv = sys.argv[sys.argv.index("--csv") + 1]
    files = sorted(f for f in os.listdir(d) if f.endswith(".jsonl"))
    rows = [audit_file(os.path.join(d, f)) for f in files]
    print(f"{'file':<36}{'recs':>7}{'empty':>7}{'short':>7}{'dirty':>7}{'latin':>7}{'FFFD':>6}{'hindi':>7}{'badjson':>8}")
    for r in rows:
        print(f"{r['file']:<36}{r['records']:>7}{r['empty']:>7}{r['short']:>7}{r['dirty']:>7}"
              f"{r['latin']:>7}{r['replacement_char']:>6}{r['hindi_digits']:>7}{r['bad_json']:>8}")
    print(f"\nملفات: {len(rows)} · سجلات: {sum(r['records'] for r in rows)} · "
          f"محتاج تنظيف: {sum(1 for r in rows if r['dirty'] or r['short'] or r['empty'] or r['latin'])} ملف")
    if out_csv:
        import csv
        with open(out_csv, "w", newline="", encoding="utf-8") as fh:
            w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()) if rows else [])
            w.writeheader()
            w.writerows(rows)
        print("csv:", out_csv)


if __name__ == "__main__":
    main()
