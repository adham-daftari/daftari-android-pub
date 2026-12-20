#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""جرد إسناد الأذكار: تلات فحوص على `library2/adhkar.json`، بأرقام مش حالات.

الفحوص (طلب صاحب التطبيق ٢٠ ديسمبر ٢٠٢٦):
  1. بند سنده موقوف/مقطوع ومش منسوب لأصحابه (يعني ممكن يتقري كأنه عن النبي ﷺ).
     البند اللي سنده موقوف **ومكتوب فيه صاحبه** (زي حصن ١٦٨: «كان عبد الله بن الزبير…»)
     سليم وبيتفضل زي ما هو.
  2. نص مركّب من أكتر من مصدر ومكتوب تحت مصدر واحد.
  3. إسناد بلا رقم حديث.

الاستخدام:
    python3 tools/verify/adhkar_attribution_audit.py /path/to/library2/adhkar.json
كود الخروج: 0 = الجرد اتقرا (مهما كانت الأرقام) · 1 = الملف مش مقروء أو مفيش بنود.
"""
import json
import sys

ATHAR_MARKERS = ("رضي الله عنه", "رضي الله عنها", "أثر", "عن ", "على ", "قال ")
# `matn_source` مش مصدر تاني: هو بيقول منين **متن** البند اتنسخ (نفس الكتاب، طبعة تانية).
# عدّه كمصدر تاني كان بيعدّ ٢١ بند سليم على إنه مركّب.
MULTI_KEYS = ("merged_from", "source_id_extra", "variants")


def present(v):
    if v is None:
        return False
    if isinstance(v, str):
        return bool(v.strip())
    if isinstance(v, (list, dict)):
        return len(v) > 0
    return bool(v)


def main(path):
    try:
        d = json.load(open(path, encoding="utf-8"))
    except Exception as e:
        print("ADHKAR_AUDIT=UNREADABLE %s" % e)
        return 1
    groups = d.get("groups") or []
    ents = [(g, e) for g in groups for e in (g.get("entries") or [])]
    if not ents:
        print("ADHKAR_AUDIT=EMPTY — مفيش بنود")
        return 1
    total = len(ents)

    athar_bad, composite_bad, no_number = [], [], []
    mawquf = composite = 0

    for g, e in ents:
        eid = e.get("id", "?")
        src = e.get("source") or {}
        sanad = (e.get("sanad") or "")
        note = " ".join(str(e.get(k) or "") for k in ("note", "takhrij_source", "merge_note", "numbering_note", "display_note_ar"))

        # (١) موقوف/مقطوع بلا نسبة لصاحبه
        if "موقوف" in sanad or "مقطوع" in sanad:
            mawquf += 1
            if not any(m in sanad for m in ATHAR_MARKERS):
                athar_bad.append(eid)

        # (٢) مركّب من أكتر من مصدر ومكتوب تحت مصدر واحد
        if any(present(e.get(k)) for k in MULTI_KEYS):
            composite += 1
            # مقبول لو المصدر التاني مذكور في السند أو في ملاحظة البند
            if not any(m in (sanad + " " + note) for m in ("أيضًا", "أيضا", "وانظر", "ومثله", "الأصل", "جزء من", "مدمج")):
                composite_bad.append(eid)

        # (٣) إسناد بلا رقم
        if not present(src.get("number")):
            no_number.append(eid)

    pct = lambda n: (100.0 * n / total)
    print("ADHKAR_TOTAL=%d groups=%d" % (total, len(groups)))
    print("RULE1_MAWQUF=%d UNATTRIBUTED=%d (%.1f%% of total)" % (mawquf, len(athar_bad), pct(len(athar_bad))))
    print("RULE2_COMPOSITE=%d UNDER_ONE_SOURCE=%d (%.1f%% of total)" % (composite, len(composite_bad), pct(len(composite_bad))))
    print("RULE3_NO_NUMBER=%d (%.1f%% of total)" % (len(no_number), pct(len(no_number))))
    need = sorted(set(athar_bad) | set(composite_bad) | set(no_number))
    print("NEEDS_CORRECTION=%d of %d (%.1f%%)" % (len(need), total, pct(len(need))))
    if athar_bad:
        print("RULE1_IDS=" + ", ".join(athar_bad))
    if composite_bad:
        print("RULE2_IDS=" + ", ".join(composite_bad[:40]) + (" …" if len(composite_bad) > 40 else ""))
    if no_number:
        print("RULE3_IDS=" + ", ".join(no_number[:40]))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "library2/adhkar.json"))
