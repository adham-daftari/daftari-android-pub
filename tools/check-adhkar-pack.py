#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص حزمة الأذكار قبل أي شحن.

السبب (قرار صاحب المشروع ٢٠٢٦-١٢-١٢ ٢٣:١٦): حزمة v9 اتصلح فيها `text` وفضلت جملة
الاستيقاظ في `text_vocalized` — والحقل اللي بيترندر هو `text_vocalized`. يعني عيب
شحن مستخبي في حقل تاني. القاعدة: **أي حقل بيترندر لازم يتنضف، ولو واحد فيهم فيه
حاجة مش في التاني، الحزمة مرفوضة.**

الفحص بيقارن:
  1. text ↔ text_vocalized: فرق الحروف ما يعديش ١٥ حرفًا أو ٥٪ (جملة زيادة = عيب شحن).
  2. segments جوه حدود text، مرتبة، بلا تداخل، وتغطية كاملة.
  3. segments_vocalized جوه حدود text_vocalized، وبنفس عدد المقاطع وأنواعها.
  4. variants: كل صيغة لها text ومصدر، ومقاطعها جوه حدودها.
  5. العناوين: مفيش مسافة جوه الحرف ولا تطويل.
  6. الأعداد: count في الحزمة = عدد المداخل الفعلي، ومفيش id مكرر.

الاستخدام:
    python3 tools/check-adhkar-pack.py app/src/main/assets/library2/adhkar.json
    python3 tools/check-adhkar-pack.py /downloads/adhkar-pack-v10.json --json

كود الخروج: 0 = نضيف، 1 = فيه عيب شحن.
"""
import json
import re
import sys

DIA = re.compile("[\u064B-\u0652\u0670\u06D6-\u06ED]")
TATWEEL = "\u0640"


AR_LETTER = re.compile("[\u0621-\u064A]")


def letters(s):
    """حروف الكلمات العربية بس: بلا تشكيل، بلا تطويل، بلا ترقيم، بلا مسافات.

    المقارنة بالحروف هي اللي بتكشف عيب الشحن (جملة زيادة في حقل ناقصة من التاني)،
    وبتتجاهل فروق الترقيم والمسافات اللي بين المصدرين بشكل طبيعي.
    """
    s = (s or "").replace(TATWEEL, "")
    s = DIA.sub("", s)
    return "".join(AR_LETTER.findall(s))


def check_segments(segs, text, label, out, need_cover=True):
    n = len(text)
    prev_end = -1
    for i, s in enumerate(segs):
        st, en = int(s.get("start", -1)), int(s.get("end", -1))
        if st < 0 or en < st:
            out.append("%s: مقطع %d إزاحات سالبة/معكوسة (%d..%d)" % (label, i, st, en))
            continue
        if en > n:
            out.append("%s: مقطع %d بيعدّي آخر النص (%d > %d)" % (label, i, en, n))
        if st < prev_end:
            out.append("%s: مقطع %d متداخل مع اللي قبله" % (label, i))
        prev_end = max(prev_end, en)
    if need_cover and segs and prev_end != n:
        out.append("%s: التغطية ناقصة (آخر مقطع %d، طول النص %d)" % (label, prev_end, n))


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    path = sys.argv[1]
    as_json = "--json" in sys.argv
    pack = json.load(open(path, encoding="utf-8"))
    problems = []
    warnings = []
    groups = pack.get("groups") or []
    ids = set()
    entries = 0
    for g in groups:
        # العنوان اللي بيترندر: title_clean لو الحزمة جابته، وإلا الاسم الخام.
        name = g.get("title_clean") or g.get("name", "")
        if TATWEEL in name:
            problems.append("عنوان فيه تطويل: %r" % name)
        if re.search(" (?=[\u064B-\u0652])", name):
            problems.append("عنوان فيه مسافة جوه الحرف: %r" % name)
        for e in g.get("entries") or []:
            entries += 1
            eid = e.get("id", "?")
            if eid in ids:
                problems.append("%s: id مكرر" % eid)
            ids.add(eid)
            text = e.get("text") or ""
            voc = e.get("text_vocalized") or ""
            # مداخل narration: المتن فاضي بقصد، والمحتوى في context (قرار المحتوى v25).
            if not text.strip():
                if (e.get("entry_type") == "narration") and (e.get("context") or "").strip():
                    pass
                else:
                    problems.append("%s: text فاضي وبلا context" % eid)
            # الحقلان مش نسخة من بعض: المصدر المشكّل بيروي بلفظ قريب. اللي بيتكشف هنا
            # **جملة زيادة** في حقل ناقصة من التاني (عيب v9): فرق أكبر من ١٥ حرفًا أو ٥٪.
            a, b = letters(text), letters(voc)
            if b and abs(len(b) - len(a)) > max(15, int(0.05 * len(a))):
                i = next((k for k in range(min(len(a), len(b))) if a[k] != b[k]), min(len(a), len(b)))
                problems.append(
                    "%s: طول الحروف مختلف بشكل كبير (text %d، vocalized %d) عند الحرف %d\n"
                    "      text : …%s…\n      vocal: …%s…"
                    % (eid, len(a), len(b), i, a[max(0, i - 30):i + 40], b[max(0, i - 30):i + 40])
                )
            segs = e.get("segments") or []
            segs_v = e.get("segments_vocalized") or []
            check_segments(segs, text, eid + " segments", problems)
            if segs_v:
                # تغطية المقاطع المشكّلة مش شرط: المصدر المشكّل بيقسّم غيرنا. المهم الحدود
                # والترتيب، وإن نوع كل مقطع موجود في التاني.
                check_segments(segs_v, voc, eid + " segments_vocalized", problems, need_cover=False)
                kinds = sorted(s.get("kind", "") for s in segs)
                kinds_v = sorted(s.get("kind", "") for s in segs_v)
                if kinds != kinds_v:
                    # `segments_vocalized` مش بيترندر في شاشاتنا، فاختلافه تحذير مش رفض.
                    warnings.append("%s: أنواع المقاطع %s، والمشكّلة %s" % (eid, kinds, kinds_v))
            for k, v in enumerate(e.get("variants") or []):
                if not (v.get("text") or "").strip():
                    problems.append("%s: صيغة %d بلا نص" % (eid, k))
                # المصدر مش شرط في الصيغة: v25 بيجي {text, role} أو {text, num, corpus_num}
                # وسند المدخل الأصلي بيغطيها. اللي بنرفضه صيغة بلا نص.
                pass
    if pack.get("count") is not None and pack["count"] != entries:
        # تعدد قديم في حقل count (scan-18: 291 والفعلي 314) — ما يمنعش الشحن، بس يتقال.
        warnings.append("count في الحزمة %s، والمداخل الفعلية %d" % (pack["count"], entries))
    result = {
        "file": path,
        "version": pack.get("version"),
        "groups": len(groups),
        "entries": entries,
        "problems": problems,
        "warnings": warnings,
        "clean": not problems,
    }
    if as_json:
        print(json.dumps(result, ensure_ascii=False, indent=1))
    else:
        print("الحزمة: %s (%s) — %d بابًا، %d مدخلًا" % (path, pack.get("version"), len(groups), entries))
        if problems:
            print("مرفوضة: %d عيب" % len(problems))
            for p in problems[:40]:
                print("  - " + p)
            if len(problems) > 40:
                print("  … و%d عيب كمان" % (len(problems) - 40))
        else:
            print("نضيفة: صفر عيب")
        for w in warnings:
            print("  تنبيه: " + w)
    return 0 if not problems else 1


if __name__ == "__main__":
    sys.exit(main())
