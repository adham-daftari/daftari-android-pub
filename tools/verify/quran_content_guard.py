#!/usr/bin/env python3
"""حارس محتوى المصحف — شرط تسليم (قرار Main ٢٩ ديسمبر ٢٠٢٦، ١١:٠٢ص).

بيفشل لو:
  ١. أي سطر بلا `type` معروف، أو سطر آية فاضي.
  ٢. سطر `surah_name` بلا رقم سورة صحيح (١..١١٤)  ← «اسم سورة مش فاضي».
  ٣. سطر `basmallah` فيه كلمات (أكواد صفحة تانية ⇒ نص غلط).
  ٤. سطرين متتاليين بيبدأوا بنفس ٤ رموز  ← التكرار اللي المستخدم شافه.
  ٥. مجموع كلمات الآيات في الصفحة ≠ مجموع التخطيط (first/last word id).
  ٦. نص البسملة في الكود مش النص الكامل بالتشكيل.
**صفر ملف مقروء = فشل، مش نجاح** — والحكم بيتكتب في ملف دايماً.
"""
import json, glob, os, re, sys, unicodedata

DATA = os.environ.get("DAFTARI_DATA", "/workspace/dd")
LAYOUT = os.path.join(DATA, "reference/mushaf-layout/layout/kfgqpc-v2-1421h-15-lines.db")
OUT = os.environ.get("QURAN_CONTENT_GUARD_OUT", "quran-content-guard.txt")
SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..",
                   "app/src/main/java/com/daftari/app/quran/QpcPageScreen.kt")
BASMALA = "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u064e\u0651\u0647\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0652\u0645\u064e\u0670\u0646\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0650\u064a\u0645\u0650"

def layout_counts():
    import sqlite3
    c = sqlite3.connect(LAYOUT)
    out = {}
    for page, t, f, l in c.execute("select page_number,line_type,first_word_id,last_word_id from pages"):
        if t != 'ayah':
            continue
        try:
            n = int(l) - int(f) + 1
        except Exception:
            continue
        if n > 0:
            out[page] = out.get(page, 0) + n
    return out

def run(paths):
    fails, notes = [], []
    if not paths:
        return ["صفر ملفات مقروءة — الحارس أعمى، والحكم فشل"], notes
    want = layout_counts() if os.path.exists(LAYOUT) else {}
    if not want:
        # التخطيط مش في حزمة التطبيق (مجرد `reference/` متشال عن قصد) — بنسجّل
        # التخطي صريح بدل ما ندّعي إننا فحصنا.
        notes.append("التخطيط مش موجود في %s — فحص «مجموع الكلمات = التخطيط» متخطّى" % LAYOUT)
    pages = 0
    for p in paths:
        page = int(re.sub(r"\D", "", os.path.basename(p)) or 0)
        try:
            d = json.load(open(p, encoding="utf-8"))
        except Exception as e:
            fails.append("ص%s: الملف مقروش (%s)" % (page, e)); continue
        pages += 1
        lines = d.get("lines") or []
        ayah_words = 0
        prev = None
        for l in lines:
            t = l.get("type")
            w = l.get("words") or []
            if t not in ("ayah", "surah_name", "basmallah"):
                fails.append("ص%s سطر %s: نوع مجهول %r" % (page, l.get("n"), t)); continue
            if t == "surah_name":
                s = l.get("surah")
                if not isinstance(s, int) or not (1 <= s <= 114):
                    fails.append("ص%s سطر %s: اسم سورة بلا رقم صحيح (%r)" % (page, l.get("n"), s))
            elif t == "basmallah":
                if w:
                    fails.append("ص%s سطر %s: سطر بسملة فيه %d كلمة (أكواد صفحة تانية)"
                                 % (page, l.get("n"), len(w)))
            else:
                if not w:
                    fails.append("ص%s سطر %s: سطر آية فاضي" % (page, l.get("n")))
                ayah_words += len(w)
                key = "".join(w[:4])
                if prev is not None and key and key == prev:
                    fails.append("ص%s سطر %s: تكرار — أول ٤ رموز زي السطر اللي قبله"
                                 % (page, l.get("n")))
                prev = key
        exp = want.get(page)
        if exp is not None and ayah_words != exp:
            fails.append("ص%s: كلمات الآيات %d ≠ التخطيط %d" % (page, ayah_words, exp))
    notes.append("صفحات مقروءة: %d" % pages)
    return fails, notes

def main():
    src_ok = False
    try:
        src = open(SRC, encoding="utf-8").read()
        m = re.search(r'BASMALA\s*=\s*"((?:\\u[0-9a-fA-F]{4}|\s)+)"', src)
        if m:
            got = re.sub(r"\\u([0-9a-fA-F]{4})", lambda mm: chr(int(mm.group(1), 16)), m.group(1))
            src_ok = got == BASMALA
    except Exception as e:
        print("SRC_ERR", e)
    paths = sorted(glob.glob(os.path.join(DATA, "qpc", "p*.json")))
    fails, notes = run(paths)
    if not src_ok:
        fails.append("نص البسملة في الكود مش النص الكامل بالتشكيل")
    verdict = "PASS" if not fails else "FAIL"
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("verdict=%s\n" % verdict)
        for n in notes: f.write("note: %s\n" % n)
        for x in fails[:400]: f.write("fail: %s\n" % x)
    print("verdict=%s failures=%d" % (verdict, len(fails)))
    for x in fails[:20]: print(" -", x)
    return 0 if verdict == "PASS" else 1

def selftest():
    """سيلف-تست: الحارس لازم يفشل في الحالات اللي بيحرسها."""
    bad = []
    f, _ = run([])
    if not f: bad.append("صفر ملفات طلّع PASS — الحارس أعمى")
    import tempfile
    def case(lines, name):
        d = tempfile.mkdtemp(); p = os.path.join(d, "p2.json")
        json.dump({"page": 2, "lines": lines}, open(p, "w"))
        ff, _ = run([p])
        if not ff: bad.append("حالة %s عدّت وهي المفروض تفشل" % name)
    case([{"n": 1, "type": "surah_name", "words": []}], "اسم سورة بلا رقم")
    case([{"n": 1, "type": "basmallah", "words": ["\uf001"]}], "بسملة بكلمات")
    case([{"n": 1, "type": "ayah", "words": []}], "سطر آية فاضي")
    case([{"n": 1, "type": "ayah", "words": ["\uf001", "\uf002", "\uf003", "\uf004"]},
          {"n": 2, "type": "ayah", "words": ["\uf001", "\uf002", "\uf003", "\uf004"]}], "تكرار")
    print("SELFTEST " + ("PASS" if not bad else "FAIL"))
    for b in bad: print(" -", b)
    return 0 if not bad else 1

if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(selftest())
    sys.exit(main())
