#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""٢٢ ديسمبر ٢٠٢٦ — **الحكم لازم يبقى جنب صاحبه في كل كتب الحديث.**

العيب اللي اتلقى في لقطة `hadith-abudawud.png` (جولة 51073738493): التطبيق كان
بيفصل الدرجات في سطر و«المصحِّحون» في سطر تحته لما عدد المُقيِّمين يزيد على ٣.
والنتيجة إن سجل فيه «ضعيف» بيطلع تحت لافتة «المصحِّحون» — **نسبة حكم لحد ما قالهوش**.

السكربت ده بيقيس النمط ده على **الحزمة نفسها**، بنفس منطق `HadithStore.gradeLine`:

  · المصدر: كل ملف `hadith/<book>_<n>.json` · الحقل `grades` · أزواج [مُقيِّم، درجة].
  · `bukhari`/`muslim` مستثنيين: `gradeLine` بترجع "" لهم (الحكم على مستوى الكتاب).
  · الدرجة بتتقسم على `<br>` زي الكود.
  · المُقيِّم المحجوب (`BANNED_GRADERS`) مش بيتحسب — زي الكود.

والخَرْج: لكل كتاب عدد السجلات اللي **كانت** هتطلع تحت «المصحِّحون» وفيها حكم ضعيف،
وكمان عدد السجلات اللي لسه الأعداد فيها مش متساوية (يعني لسه محتاجة السطر التاني،
بس بلقب محايد «المُقيِّمون» بعد الإصلاح).

الاستخدام:  python3 check_grade_pairing.py <مجلد hadith>
"""
import json, os, re, sys, glob, collections

WEAK = ["ضعيف", "منكر", "موضوع", "باطل", "معلول", "شاذ", "متروك", "منقطع", "مرسل",
        "da'if", "daif", "weak", "munkar", "mawdu", "batil", "fabricated", "rejected"]
BANNED = ["darussalam", "dar us salam", "dar-al-salam", "دار السلام", "دارالسلام"]
SKIP = ("bukhari", "muslim")
WEAK_RE = re.compile("|".join(re.escape(w) for w in WEAK), re.IGNORECASE)


def banned(name):
    n = (name or "").strip().lower().replace("\u200f", "").replace("\u200e", "")
    return (not n) or any(n == b or b in n for b in BANNED)


def split_grades(raw):
    raw = (raw or "").replace("\r", "")
    return [p.strip() for p in re.split(r"<br\s*/?>", raw, flags=re.I) if p.strip()]


def main(root):
    files = sorted(glob.glob(os.path.join(root, "*.json")))
    if not files:
        print("GRADE_PAIRING=UNKNOWN — مفيش ملفات في %s" % root)
        return 1
    # ٢٢ ديسمبر ٢٠٢٦ — **الحارس كان بيعدّ ملفات مش في الفهرس.**
    # `hadith/` فيها ١١ ملف ترمذي موضوعي (`tirmidhi_33_fitan.json` … `tirmidhi_49_virtues.json`)
    # **مش في `index.json`**، ومحتواها مكرر. الحارس كان بيمسح كل `*.json` فطلع
    # `tirmidhi recs=4954` بينما الفهرس بيقول ٣٩٢٤ — رقم واثق وهو بيقيس حاجة تانية.
    # والقاعدة اللي اتقالت مرارًا: المحتوى اللي بيتعرض هو اللي في الفهرس.
    listed = set()
    try:
        idx = json.load(open(os.path.join(root, "index.json"), encoding="utf-8"))
        for v in idx.values():
            for sec in (v.get("sections") or []):
                f = sec.get("file") or ""
                if f:
                    listed.add(os.path.basename(f))
    except Exception as e:
        print("GRADE_PAIRING_INDEX=UNREADABLE — %s" % e)
    skipped = 0
    if listed:
        before = len(files)
        files = [f for f in files if os.path.basename(f) in listed]
        skipped = before - len(files)
        print("GRADE_PAIRING_INDEX files_listed=%d skipped_not_in_index=%d" % (len(listed), skipped))
    per_book = collections.defaultdict(lambda: {"recs": 0, "old_risk": 0, "mismatch": 0,
                                                "no_grade": 0, "paired": 0, "new_fallback": 0})
    examples = []
    for f in files:
        base = os.path.basename(f)
        book = re.match(r"([a-z]+)_", base)
        if not book:
            continue
        book = book.group(1)
        if book in SKIP:
            continue
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        grades = d.get("grades") or {}
        for num, pairs in grades.items():
            per_book[book]["recs"] += 1
            gl, gr = [], []
            for pair in pairs:
                if not isinstance(pair, list) or len(pair) < 2:
                    continue
                who, grade = str(pair[0]), str(pair[1])
                for part in split_grades(grade):
                    gl.append(part)
                    if not banned(who):
                        gr.append(who.strip())
            if not gl:
                per_book[book]["no_grade"] += 1
                continue
            # **شرط الكود القديم بالحرف** (`HadithStore.gradeLine` قبل f3ca76f):
            #   if (graders.size == grades.size && grades.size <= 3) → سطر واحد مقرون
            #   else → الدرجات في سطر، و«المصحِّحون: …» في سطر تحته.
            # يعني العدد ٤ بأربع أسماء (زي أبو داود #1) كان **برضه** بيتفصل.
            if len(gr) != len(gl):
                per_book[book]["new_fallback"] += 1
            old_paired = (len(gr) == len(gl) and len(gl) <= 3)
            if old_paired:
                per_book[book]["paired"] += 1
                continue
            # الفرع القديم: سطرين + لافتة «المصحِّحون» — هنا العيب.
            per_book[book]["mismatch"] += 1
            weak = [g for g in gl if WEAK_RE.search(g)]
            if weak:
                per_book[book]["old_risk"] += 1
                if len(examples) < 5:
                    examples.append((base, num, who if pairs else "", weak[0], gl, gr))

    total_risk = sum(v["old_risk"] for v in per_book.values())
    print("GRADE_PAIRING_SCAN files=%d books=%d" % (len(files), len(per_book)))
    for book in sorted(per_book):
        v = per_book[book]
        print("GRADE_PAIRING %-9s recs=%-5d old_paired=%-5d old_split=%-4d old_risk=%-4d new_fallback=%-4d"
              % (book, v["recs"], v["paired"], v["mismatch"], v["old_risk"], v["new_fallback"]))
    print("GRADE_PAIRING_TOTAL old_risk=%d mismatch=%d" % (total_risk, sum(v["mismatch"] for v in per_book.values())))
    for e in examples:
        print("GRADE_PAIRING_EXAMPLE %s #%s :: %s" % (e[0], e[1], e[3]))
    # ٢) **الكود نفسه**: القرين ممنوع يكون مشروط بعدد.
    #    الشرط القديم `graders.size == grades.size && grades.size <= 3` هو سبب العيب:
    #    أربع أسماء بأربع درجات كان بيتفصل. الحارس ده بيمسك رجوعه.
    code = ""
    cands = []
    if os.environ.get("GRADE_CODE"):
        cands.append(os.environ["GRADE_CODE"])
    cands.append("app/src/main/java/com/daftari/app/library/HadithStore.kt")
    for cand in cands:
        if os.path.exists(cand):
            code = open(cand, encoding="utf-8").read()
            break
    if not code:
        print("GRADE_PAIRING_CODE=UNKNOWN — مش لاقي HadithStore.kt")
        return 1
    bad_cap = re.search(r"grades\.size\s*<=\s*\d", code)
    # ممنوع لافتة «المصحِّحون» في نص الواجهة (بقت «المُقيِّمون»)
    bad_label = re.search(r'"المصحِّحون', code)
    if bad_cap:
        print("GRADE_PAIRING_CODE=CAP_FOUND — «%s»" % bad_cap.group(0))
    if bad_label:
        print("GRADE_PAIRING_CODE=LABEL_FOUND — «المصحِّحون» لسه في الكود")
    code_ok = not bad_cap and not bad_label
    print("GRADE_PAIRING_CODE=%s" % ("OK" if code_ok else "FAILED"))

    # الشرط الحاكم: (أ) الكود مبيقيدش القرين بعدد، (ب) مفيش سجل يقدر يعرض
    # حكمًا ضعيفًا تحت لافتة تصحيح. (ب) بيتمنع بنيويًا لما (أ) يتحقق.
    ok = code_ok
    print("GRADE_PAIRING=%s" % ("OK" if ok else "FAILED"))
    return 0 if ok else 1


def selftest():
    """**حارس متجرّبش في الحمرة = حارس مش موجود.**
    بنولّد `HadithStore.kt` صناعي بالشرط القديم (`grades.size <= 3`) ولافتة
    «المصحِّحون»، ونتأكد إن الحارس بيرجع فشل. وبعدها نشغّله على الكود الحقيقي
    ونتأكد إنه بيرجع نجاح. لو الحارس بقى أعمى، الخطوة دي تفشل.
    """
    import subprocess, tempfile
    here = os.path.abspath(__file__)
    root = sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets/hadith"
    bad = ('fun gradeLine() {\n'
           '    if (graders.size == grades.size && grades.size <= 3) return paired()\n'
           '    return l1 + "\\n" + "المصحِّحون: " + graders\n'
           '}\n')
    with tempfile.TemporaryDirectory() as td:
        p = os.path.join(td, "HadithStore.kt")
        open(p, "w", encoding="utf-8").write(bad)
        env = dict(os.environ, GRADE_CODE=p)
        rc_red = subprocess.run([sys.executable, here, root], env=env,
                                capture_output=True).returncode
    rc_green = subprocess.run([sys.executable, here, root],
                              capture_output=True).returncode
    ok = (rc_red != 0) and (rc_green == 0)
    print("GRADE_PAIRING_SELFTEST=%s (كود قديم rc=%d لازم ≠0 · كود حالي rc=%d لازم 0)"
          % ("PASS" if ok else "FAIL", rc_red, rc_green))
    return 0 if ok else 1


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(selftest())
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/hadith"))
