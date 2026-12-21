#!/usr/bin/env python3
"""٢١ ديسمبر ٢٠٢٦ — تقرير فهرس الروايات (`assets/riwayat/catalog.json`).

الملف نفسه مش في الشجرة (بيتسحب من ريبو البيانات الخاص في CI)، فالتقرير ده
بيتشغّل هناك. بلا ملف = سكيب بمخرج واضح، مش فشل كاذب.

الاستخدام:
    python3 tools/verify/riwayat_catalog_report.py [--catalog PATH]
"""
import argparse, json, pathlib, sys

ap = argparse.ArgumentParser()
ap.add_argument("--catalog", default="app/src/main/assets/riwayat/catalog.json")
a = ap.parse_args()
p = pathlib.Path(a.catalog)
if not p.exists():
    print("SKIP: مفيش فهرس روايات في المسار " + str(p) + " — بيتسحب من ريبو البيانات في CI")
    sys.exit(0)

try:
    data = json.loads(p.read_text(encoding="utf-8"))
except Exception as e:
    print("FAIL: الفهرس مش JSON صالح: " + str(e))
    sys.exit(1)

rows = data.get("riwayahs") or []
total = len(rows)
printed = [r for r in rows if r.get("has_printed_lines") is True]
url = [r for r in rows if str(r.get("source_url") or "").strip()]
notes = [r for r in rows if str(r.get("edition_note") or "").strip()]
aqsa = [r for r in rows if "أقصى" in json.dumps(r, ensure_ascii=False)]

print("عدد الروايات: " + str(total))
print("has_printed_lines=true: " + str(len(printed)))
print("فيها source_url: " + str(len(url)))
print("فيها edition_note: " + str(len(notes)))
print("فيها ذكر «الأقصى»: " + str(len(aqsa)))
print("")
print("key | name_ar | ayah_count | page_count | printed | source_url | note")
for r in rows:
    print(" | ".join([
        str(r.get("key", "")), str(r.get("name_ar", "")),
        str(r.get("ayah_count", "")), str(r.get("page_count", "")),
        "yes" if r.get("has_printed_lines") is True else "no",
        str(r.get("source_url") or "—"),
        str(r.get("edition_note") or "—"),
    ]))
