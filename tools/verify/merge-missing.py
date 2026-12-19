#!/usr/bin/env python3
"""merge-missing.py — دمج مدفوع بمانيفست للملفات الناقصة في الشجرة.

  merge-missing.py            # خطة فقط (dry run)
  merge-missing.py --apply    # ينفّذ

القواعد:
  • الملف المصدر لازم يكون تحت app/src/main/java/... أو app/src/test/java/...
  • لو الزيب فيه HASHES.txt أو sha256.csv وفيه بصمة للملف → لازم تطابق، وإلا الملف يُرفض.
  • لو الملف موجود في الشجرة بالفعل → يتخطّى (مش يُستبدل).
  • لو أكتر من زيب فيه نفس الاسم بمحتوى مختلف → يُسجَّل تعارض، ويُختار الأحدث تاريخًا،
    والاختيار يُذكر في التقرير.
"""
import os
import re
import sys
import csv
import glob
import json
import zipfile
import hashlib
import datetime

TREE = os.path.expanduser("~/work/v25p36")
MISSING = "/tmp/missing.txt"
APPLY = "--apply" in sys.argv
STATE = "/tmp/merge-missing-report.json"


def sha(b):
    return hashlib.sha256(b).hexdigest()


def load_manifest(zf):
    """يرجّع dict: basename -> sha256 (أو None لو المانيفست بصيغة غير معروفة)."""
    out = {}
    for n in zf.namelist():
        base = os.path.basename(n)
        if base in ("HASHES.txt", "sha256.csv", "HASHES-BEFORE-AFTER.md"):
            try:
                txt = zf.read(n).decode("utf-8", "replace")
            except Exception:
                continue
            for line in txt.splitlines():
                m = re.match(r"\s*([0-9a-fA-F]{64})\s+\*?([^\s,]+)", line)
                if m:
                    out[os.path.basename(m.group(2))] = m.group(1).lower()
                    continue
                m = re.match(r"\s*([^,]+),([0-9a-fA-F]{64})", line)
                if m:
                    out[os.path.basename(m.group(1))] = m.group(2).lower()
    return out


def main():
    wanted = []
    seen = set()
    for line in open(MISSING):
        line = line.strip()
        if not line or "|" not in line:
            continue
        name, z = line.split("|", 1)
        name = name.strip()
        if name in seen:
            continue
        seen.add(name)
        wanted.append(name)

    zips = sorted(glob.glob("/downloads/*.zip"))
    index = {}  # basename -> list of (zip_path, entry_name, date, sha, manifest_sha, manifest_ok)
    for zp in zips:
        try:
            zf = zipfile.ZipFile(zp)
        except Exception:
            continue
        man = load_manifest(zf)
        for info in zf.infolist():
            n = info.filename
            if not n.endswith(".kt"):
                continue
            if "/app/src/main/java/" not in "/" + n and "/app/src/test/java/" not in "/" + n:
                continue
            base = os.path.basename(n)
            if base not in seen:
                continue
            try:
                data = zf.read(n)
            except Exception:
                continue
            digest = sha(data)
            msha = man.get(base)
            index.setdefault(base, []).append({
                "zip": os.path.basename(zp),
                "entry": n,
                "date": "%04d%02d%02d%02d%02d" % info.date_time[:5],
                "sha256": digest,
                "manifest_sha256": msha,
                "manifest_ok": (msha is None or msha == digest),
                "bytes": len(data),
            })

    merged, skipped_present, conflicts, rejected, remaining = [], [], [], [], []
    for base in wanted:
        cands = index.get(base, [])
        if not cands:
            remaining.append({"file": base, "reason": "not in any zip"})
            continue
        # موجود في الشجرة؟
        found = None
        for root, _d, files in os.walk(os.path.join(TREE, "app", "src")):
            if base in files:
                found = os.path.join(root, base)
                break
        if found:
            skipped_present.append({"file": base, "path": os.path.relpath(found, TREE)})
            continue
        good = [c for c in cands if c["manifest_ok"]]
        if not good:
            rejected.append({"file": base, "reason": "manifest mismatch in every zip",
                             "candidates": [(c["zip"], c["sha256"][:12], (c["manifest_sha256"] or "")[:12]) for c in cands]})
            continue
        good.sort(key=lambda c: c["date"], reverse=True)
        pick = good[0]
        uniq = {c["sha256"] for c in good}
        if len(uniq) > 1:
            conflicts.append({"file": base, "chosen": pick["zip"], "sha256": pick["sha256"][:12],
                              "others": [{"zip": c["zip"], "sha256": c["sha256"][:12]} for c in good[1:4]]})
        rel = pick["entry"]
        rel = rel[rel.index("app/src/"):]
        dest = os.path.join(TREE, rel)
        rec = {"file": base, "zip": pick["zip"], "dest": rel, "sha256": pick["sha256"],
               "bytes": pick["bytes"], "manifest": pick["manifest_sha256"] is not None}
        if APPLY:
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            with zipfile.ZipFile(os.path.join("/downloads", pick["zip"])) as zf:
                data = zf.read(pick["entry"])
            if sha(data) != pick["sha256"]:
                rejected.append({"file": base, "reason": "hash changed between read and write"})
                continue
            with open(dest, "wb") as fh:
                fh.write(data)
            rec["written_sha256"] = sha(open(dest, "rb").read())
        merged.append(rec)

    report = {
        "apply": APPLY,
        "wanted_unique": len(wanted),
        "merged": merged,
        "already_present": skipped_present,
        "conflicts": conflicts,
        "rejected": rejected,
        "remaining": remaining,
        "counts": {
            "wanted": len(wanted),
            "merged": len(merged),
            "already_present": len(skipped_present),
            "conflicts": len(conflicts),
            "rejected": len(rejected),
            "remaining": len(remaining),
        },
    }
    with open(STATE, "w") as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print(json.dumps(report["counts"], ensure_ascii=False))
    if conflicts:
        print("CONFLICTS:", ", ".join(c["file"] for c in conflicts[:10]))
    if rejected:
        print("REJECTED:", ", ".join(r["file"] for r in rejected[:10]))
    if remaining:
        print("REMAINING:", ", ".join(r["file"] for r in remaining[:10]))


main()
