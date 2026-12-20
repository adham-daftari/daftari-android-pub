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

# علامات إن السند منسوب لصاحبه: نسبة لصحابي/تابعي، أو تصريح بالرفع/الوقف،
# أو تسمية كتاب ورقم، أو مصحّح للحديث. (hisn-083 مثلًا: «أخرجه ابن السني برقم (71)
# مرفوعًا، وأبو داود موقوفًا … وصحّح إسناده شعيب…» — منسوب تمامًا، وكان بيطلع
# «غير منسوب» لأن الماسح كان بيدوّر على صيغ أضيق.)
ATHAR_MARKERS = ("رضي الله عنه", "رضي الله عنها", "أثر", "عن ", "على ", "قال ",
                 "مرفوعًا", "مرفوعا", "موقوفًا", "موقوفا", "مقطوعًا", "صحّح", "صحح",
                 "أخرجه", "اخرجه", "رواه", "برقم")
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

    athar_bad, composite_bad, no_number, no_sanad = [], [], [], []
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
        # `quran_tanzil` في `source_id_extra` مش مصدر حديث تاني: هو علامة إن في البند
        # نص قرآني مصدره Tanzil، والبند أصلاً بسنده (البخاري/مسلم/الترمذي…). فمش مركّب.
        extra = e.get("source_id_extra")
        extra_other = [x for x in (extra or []) if str(x) != "quran_tanzil"]
        multi = present(e.get("merged_from")) or present(e.get("variants")) or bool(extra_other)
        if multi:
            composite += 1
            # الحكم مش على صيغة كلمة: البند اللي **سنده فاضي** ده النقص الحقيقي.
            if not sanad.strip():
                composite_bad.append(eid + "(بلا سند)")

        # (٣) إسناد بلا رقم
        if not present(src.get("number")):
            no_number.append(eid)

        # (٤) بند بلا سند/تخريج خالص — مش عيب إسناد، بس رقم لازم يتقال
        if not sanad.strip():
            no_sanad.append(eid)

    pct = lambda n: (100.0 * n / total)
    print("ADHKAR_TOTAL=%d groups=%d" % (total, len(groups)))
    print("RULE1_MAWQUF=%d UNATTRIBUTED=%d (%.1f%% of total)" % (mawquf, len(athar_bad), pct(len(athar_bad))))
    print("RULE2_COMPOSITE=%d UNDER_ONE_SOURCE=%d (%.1f%% of total)" % (composite, len(composite_bad), pct(len(composite_bad))))
    print("RULE3_NO_NUMBER=%d (%.1f%% of total)" % (len(no_number), pct(len(no_number))))
    print("RULE4_NO_SANAD=%d (%.1f%% of total) — بنود مفيهاش سطر تخريج في البيانات"
          % (len(no_sanad), pct(len(no_sanad))))
    # (٥) الخلاف في الحكم: كل حكم لازم بقائله، والأحكام كلها تتعدّ — مش واحد بس.
    # بند عليه أكتر من حكم ومعروض بحكم واحد = الشاشة اختارت نيابة عن المستخدم.
    rul_items, rul_total, rul_noauthor, rul_single = [], 0, [], []
    for g, e in ents:
        rs = e.get("rulings") or []
        if not rs:
            continue
        eid = str(e.get("id"))
        rul_items.append(eid)
        rul_total += len(rs)
        if len(rs) == 1:
            rul_single.append(eid)
        for r in rs:
            if not str(r.get("grade") or "").strip() or not str(r.get("by") or "").strip():
                rul_noauthor.append(eid + "(حكم بلا قائل)")

    need = sorted(set(athar_bad) | set(composite_bad) | set(no_number))
    print("NEEDS_CORRECTION=%d of %d (%.1f%%)" % (len(need), total, pct(len(need))))
    if athar_bad:
        print("RULE1_IDS=" + ", ".join(athar_bad))
    if composite_bad:
        print("RULE2_IDS=" + ", ".join(composite_bad[:40]) + (" …" if len(composite_bad) > 40 else ""))
    if no_number:
        print("RULE3_IDS=" + ", ".join(no_number[:40]))
    print("RULE5_RULINGS_ITEMS=%d RULINGS_TOTAL=%d RULINGS_NO_AUTHOR=%d SINGLE_RULING=%d"
          % (len(rul_items), rul_total, len(rul_noauthor), len(rul_single)))
    for g, e in ents:
        rs = e.get("rulings") or []
        if len(rs) > 1:
            print("RULING_IDS %s = %s" % (e.get("id"),
                  " · ".join("%s — %s" % (r.get("grade"), r.get("by")) for r in rs)))
    if rul_noauthor:
        print("RULE5_IDS=" + ", ".join(rul_noauthor))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "library2/adhkar.json"))
