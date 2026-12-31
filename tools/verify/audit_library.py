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
    sharh_parts = []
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
            # ٣١ ديسمبر ٢٠٢٦ — **`sharh` كان مش معدود.** في `fiqh-mumti-buyu` الشرح ١٨٬٨٩١
            # حرف من ١٬٣٩١٬٣٧٣ (١٫٣٪)، وفقدُه كان بيعدّي لأن البوابة بتعدّ `text` بس.
            _sh = o.get("sharh") or ""
            if isinstance(_sh, str):
                sharh_parts.append(_sh)
    empty = [t for t in recs if not t.strip()]
    short = [t for t in recs if 0 < len(t.strip()) < 10]
    dirty = [t for t in recs if (MS.search(t) or HTML.search(t) or MARK.search(t)
                                  or PAGE.search(t) or AUTO.search(t) or SECTION.search(t)
                                  or TILDE.search(t))]
    latin = [t for t in recs if LATIN_WORD.search(t)]
    # ٢٣ ديسمبر ٢٠٢٦ — **«قوس مفتوح» مش دايمًا قص.** في المغني العنوان الكامل بيفتح
    # اقتباس «مسألة؛ قال: (…» وبيقفل بعد فقرات، فعدّاد الأقواس الخام بيعاقب العنوان
    # الكامل. المقياس اللي بيفرق: قوس مفتوح **وطول العنوان ≤ ٦٦** = مقطوع عند سقف ٦٣.
    # ده العمود اللي البوابة بتحكم بيه.
    chapters = []
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if not line:
            continue
        try:
            r = json.loads(line)
        except Exception:
            continue
        ch = r.get("chapter")
        if not ch:
            continue
        for t in (ch if isinstance(ch, list) else [ch]):
            if isinstance(t, str) and t.strip():
                chapters.append(t.strip())
    trunc = sum(1 for t in chapters
                if (t.count("(") + t.count("[") + t.count("«")) > (t.count(")") + t.count("]") + t.count("»"))
                and len(t) <= 66)
    chars = sum(len(t) for t in recs)
    sharh_chars = sum(len(t) for t in sharh_parts)
    repl = sum(t.count("\ufffd") for t in recs)
    hindi = sum(len(HINDI.findall(t)) for t in recs)
    return {
        "file": os.path.basename(path),
        "records": len(recs),
        "chars": chars,
        "sharh_chars": sharh_chars,
        "trunc": trunc,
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


# ٢٣ ديسمبر ٢٠٢٦ — **`trunc` بقى بلاغ مش بوابة** (قرار المالك).
# البوابة اللي بتفشل على حالة معروفة ومقبولة (٦٠ عنوان باب مقطوع في المصدر) بتتشال أو
# بتتعطّل بعد أول أسبوع، والحارس المعطّل أسوأ من مفيش حارس. اللي بيفشل: أعراض الفساد بس.
# `trunc` بيتطبع كل مرة (`AUDIT_TRUNC files= titles=`) ويفشل **بس لو زاد** عن السقف —
# يعني ملف جديد اتلوّث، مش القديم المعروف.
GUARD_COLUMNS = ("empty", "short", "dirty", "latin", "replacement_char", "bad_json")
TRUNC_MAX = 60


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
    trunc_files = [r for r in rows if r["trunc"]]
    trunc_titles = sum(r["trunc"] for r in rows)
    print(f"AUDIT_TRUNC files={len(trunc_files)} titles={trunc_titles} (بلاغ — مش بوابة)")
    for r in trunc_files:
        print(f"  TRUNC file={r['file']} titles={r['trunc']}")
    if bad:
        print(f"AUDIT_GUARD FAIL — {len(bad)} ملف فيه عيب")
        return 1
    if trunc_titles > TRUNC_MAX:
        print(f"AUDIT_GUARD FAIL — عناوين مقطوعة زادت عن السقف: {trunc_titles} > {TRUNC_MAX}")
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

        # ٢٣ ديسمبر ٢٠٢٦ — **قرار المالك: `trunc` بلاغ مش بوابة.** الحالتين دول بيثبّتوا
        # السلوك الجديد: عناوين مقطوعة معروفة = أخضر، وعناوين فوق السقف = أحمر.
        def trunc_dir(name, n):
            d = os.path.join(root, name); os.makedirs(d)
            with open(os.path.join(d, "b.001.jsonl"), "w", encoding="utf-8") as fh:
                fh.write(json.dumps({"book": "رأس"}, ensure_ascii=False) + "\n")
                for i in range(n):
                    fh.write(json.dumps({"text": "بسم الله الرحمن الرحيم وبه نستعين",
                                         "chapter": "باب الصبر (٣"}, ensure_ascii=False) + "\n")
            return d

        cases.append(("أخضر: عناوين مقطوعة تحت السقف (بلاغ مش بوابة)", trunc_dir("trunc_ok", 5), 0))
        cases.append(("أحمر: عناوين مقطوعة فوق السقف", trunc_dir("trunc_over", TRUNC_MAX + 5), 1))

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
        # ٢٤ ديسمبر ٢٠٢٦ — الحالات الحمرا بتطبع `AUDIT_GUARD FAIL — …` وهي بتثبت إن الحارس
        # بيمسك. جولة `b0916ae` اتقري فيها `65 > 60` عيبَ محتوى وهو حالة اختبار. السطر ده
        # بيقول العدد المتوقّع صراحةً.
        print("SELFTEST_EXPECTED_RED=%d" % sum(1 for c in cases if c[2] != 0))
        return 0
    finally:
        shutil.rmtree(root, ignore_errors=True)


def chars_guard(d, baseline_path, tol_pct=0.1):
    """بوابة الحروف: مجموع حروف `text` لأي كتاب ما ينقصش عن خط الأساس.

    ٢٣ ديسمبر ٢٠٢٦ — **الحارس القديم كان بيعدّ سجلات ومش بيشوف الفقد.** إعادة توليد
    لنووي وابن هشام والمغني طلعت بزيادة في عدد السجلات ونقص ٣٦٪ و٤١٪ و٤٪ في مجموع
    الحروف — والتدقيق عدّاها لأن مفيش عمود بيقيس النص نفسه. القاعدة: مجموع الحروف
    ينقص = البناء يقف، والتسامح ٠٫١٪ بس.
    """
    base = json.load(open(baseline_path, encoding="utf-8"))
    bad = []
    files = sorted(f for f in os.listdir(d) if f.endswith(".jsonl"))
    for f in files:
        r = audit_file(os.path.join(d, f))
        want = base.get(f)
        if want is None:
            bad.append((f, r["chars"], None, "مش في خط الأساس"))
            continue
        floor = want * (1 - tol_pct / 100.0)
        if r["chars"] < floor:
            bad.append((f, r["chars"], want, f"نقص {want - r['chars']} حرف"))
        # ٣١ ديسمبر ٢٠٢٦ — بوابة `sharh` المستقلة: لو خط الأساس فيه شرح، نقصه فشل.
        want_s = base.get(f + "#sharh")
        if want_s is not None and r["sharh_chars"] < want_s * (1 - tol_pct / 100.0):
            bad.append((f + "#sharh", r["sharh_chars"], want_s,
                        f"نقص شرح {want_s - r['sharh_chars']} حرف"))
    sharh_total = sum(audit_file(os.path.join(d, f))["sharh_chars"] for f in files)
    print(f"CHARS_GUARD files={len(files)} baseline={len(base)} bad={len(bad)} sharh_chars={sharh_total}")
    for f, got, want, why in bad:
        print(f"  CHARS_DROP file={f} chars={got} baseline={want} — {why}")
    if bad:
        print(f"CHARS_GUARD FAIL — {len(bad)} ملف")
        return 1
    print("CHARS_GUARD OK — مجموع حروف كل كتاب ≥ خط الأساس (تسامح ٠٫١٪)")
    return 0


def chars_selftest():
    import tempfile, shutil
    root = tempfile.mkdtemp(prefix="chars-guard-")
    try:
        books = os.path.join(root, "books")
        os.makedirs(books)
        recs = [{"book": "رأس"}] + [{"text": "بسم الله الرحمن الرحيم وبه نستعين " * 3} for _ in range(5)]
        with open(os.path.join(books, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            for r in recs:
                fh.write(json.dumps(r, ensure_ascii=False) + "\n")
        total = sum(len(r["text"]) for r in recs[1:])
        base = os.path.join(root, "baseline.json")
        json.dump({"b.001.jsonl": total}, open(base, "w", encoding="utf-8"))
        rc1 = chars_guard(books, base)
        # الحالة الحمرا: نحذف سجلين
        with open(os.path.join(books, "b.001.jsonl"), "w", encoding="utf-8") as fh:
            for r in recs[:4]:
                fh.write(json.dumps(r, ensure_ascii=False) + "\n")
        rc2 = chars_guard(books, base)
        ok = (rc1 == 0 and rc2 == 1)
        print(f"SELFTEST {'OK' if ok else 'WRONG'} — الحروف: أخضر على الأصل ({'أخضر' if rc1 == 0 else 'أحمر'}) · أحمر بعد حذف سجلين ({'أحمر' if rc2 == 1 else 'أخضر'})")
        return 0 if ok else 1
    finally:
        shutil.rmtree(root, ignore_errors=True)


def main():
    if "--chars-selftest" in sys.argv:
        return chars_selftest()
    if "--chars-guard" in sys.argv:
        d = sys.argv[sys.argv.index("--chars-guard") + 1]
        b = sys.argv[sys.argv.index("--baseline") + 1]
        return chars_guard(d, b)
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
