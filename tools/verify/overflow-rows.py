#!/usr/bin/env python3
"""
صفوف أفقية مش محمية: `LinearLayout` أفقي بيتضاف له ٤ عناصر أو أكتر، ومفيش
`HorizontalScrollView` حواليه ولا `weights` على عناصره.

    python3 tools/verify/overflow-rows.py [--min 4]

**الطريقة في Kotlin مش عدّ `addView` في نافذة أسطر** — ده بيلقط إضافات
لـviews تانية جنبه ويطلّع ضجيج. الطريقة الصح: نمسك اسم المتغيّر
(`val bar = LinearLayout(...) { HORIZONTAL }`) ونعدّ `bar.addView(`
بالاسم ده في باقي الملف. كده العدّ بيخص الصف فعلًا.

XML: `<LinearLayout android:orientation="horizontal">` وعدّ أبنائه المباشرين.

الحكم: الصف مش محمي لو مفيش scroll ومفيش weights — أي عنصر بيزيد أو نص
بيتطوّل بيتقصّ في صمت، والمستخدم بيدوس على نص زرار.
"""
import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.environ.get("REPO", ".")
SKIP = {".git", "build", ".gradle", ".idea", "node_modules", ".kotlin"}
AND = "{http://schemas.android.com/apk/res/android}"

DECL_RE = re.compile(r"val\s+(\w+)\s*=\s*LinearLayout\(")
PAD_RE = re.compile(r"setPadding\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)")
MARGIN_RE = re.compile(r"margin(?:Start|End)\s*=\s*(\d+)")
SCROLL_RE = re.compile(r"HorizontalScrollView")
WEIGHT_RE = re.compile(r"\.weight\s*=\s*[1-9]")
# الوزن بيتحدد كمان من الـconstructor: LinearLayout.LayoutParams(0, -2, 1f)
WEIGHT_CTOR_RE = re.compile(r"LayoutParams\(\s*0\s*,[^,)]+,\s*[1-9]")


def walk(base, exts):
    for root, dirs, files in os.walk(base):
        dirs[:] = [d for d in dirs if d not in SKIP]
        for f in files:
            if f.endswith(exts):
                yield os.path.join(root, f)


def rel(p):
    return os.path.relpath(p, ROOT)


def scan_xml(path, min_items):
    out = []
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return out
    for node in root.iter():
        if not node.tag.endswith("LinearLayout"):
            continue
        if (node.get(AND + "orientation") or "").lower() != "horizontal":
            continue
        kids = list(node)
        if len(kids) < min_items:
            continue
        weighted = any((k.get(AND + "layout_weight") or "0") not in ("0", "0.0")
                       for k in kids)
        pads = []
        for k in kids:
            p = k.get(AND + "layout_marginStart") or k.get(AND + "layout_margin")
            if p and p.endswith("dp"):
                pads.append(int(p[:-2]))
        out.append({"file": rel(path), "items": len(kids), "scroll": False,
                    "weights": weighted, "chrome_dp": 2 * max(pads) if pads else 0})
    return out


def enclosing_function(lines, idx):
    """حدود الدالة اللي فيها السطر idx: (أول سطر، آخر سطر)."""
    depth = 0
    for i in range(idx, -1, -1):
        depth += lines[i].count("}") - lines[i].count("{")
        if depth < 0:
            for j in range(i, -1, -1):
                if re.search(r"\bfun\s+\w+", lines[j]):
                    start = j
                    break
            else:
                return idx, len(lines) - 1
            depth2 = 0
            for k in range(start, len(lines)):
                depth2 += lines[k].count("{") - lines[k].count("}")
                if depth2 <= 0 and k > start:
                    return start, k
            return start, len(lines) - 1
    return idx, len(lines) - 1


def scan_kotlin(path, min_items):
    """بيعدّ `NAME.addView(` **جوّه الدالة اللي فيها التصريح بس**. العدّ في
    الملف كله بيخلط قوالب بتتبني لكل صف، فبيطلّع إيجابيات كاذبة."""
    out = []
    try:
        text = open(path, encoding="utf-8", errors="replace").read()
    except OSError:
        return out
    lines = text.splitlines()
    for i, line in enumerate(lines):
        m = DECL_RE.search(line)
        if not m:
            continue
        name = m.group(1)
        head = "\n".join(lines[i:i + 12])
        if "LinearLayout.HORIZONTAL" not in head:
            continue
        f0, f1 = enclosing_function(lines, i)
        body = "\n".join(lines[f0:f1 + 1])
        adds = len(re.findall(r"\b" + re.escape(name) + r"\.addView\(", body))
        if adds < min_items:
            continue
        dynamic = bool(re.search(r"for\s*\(", body)) and adds > 0
        scroll = bool(re.search(r"HorizontalScrollView[\s\S]{0,600}" + re.escape(name), body)
                      or re.search(re.escape(name) + r"[^\n]*HorizontalScrollView", body))
        weights = bool(WEIGHT_RE.search(body) or WEIGHT_CTOR_RE.search(body))
        first_add = body.find(name + ".addView(")
        near = body[first_add:first_add + 2500] if first_add >= 0 else ""
        pads = [int(x.group(1)) + int(x.group(3)) for x in PAD_RE.finditer(near)]
        margins = [int(x.group(1)) for x in MARGIN_RE.finditer(near)]
        chrome = (max(pads) if pads else 0) + 2 * (max(margins) if margins else 0)
        out.append({"file": rel(path), "line": i + 1, "items": adds,
                    "dynamic": dynamic, "scroll": scroll, "weights": weights,
                    "chrome_dp": chrome, "pad": max(pads) if pads else None,
                    "margin": max(margins) if margins else None})
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--min", type=int, default=4)
    args = ap.parse_args()

    rows = []
    for p in walk(os.path.join(ROOT, "app/src/main/res/layout"), (".xml",)):
        rows += scan_xml(p, args.min)
    for p in walk(os.path.join(ROOT, "app/src/main/java"), (".kt",)):
        rows += scan_kotlin(p, args.min)

    risky = [r for r in rows if not r["scroll"] and not r["weights"]]
    risky.sort(key=lambda r: (-(r.get("chrome_dp") or 0), -r["items"]))

    print("HORIZONTAL_ROWS=%d" % len(rows))
    print("UNPROTECTED_ROWS=%d" % len(risky))
    print()
    for r in risky:
        loc = r["file"] + ((":%d" % r["line"]) if r.get("line") else "")
        extra = ""
        if r.get("chrome_dp"):
            extra = "  chrome=%ddp (pad %s x2 + margin %s x2)" % (
                r["chrome_dp"], r.get("pad"), r.get("margin"))
        dyn = " DYNAMIC(loop)" if r.get("dynamic") else ""
        print("- %-58s items=%-2d%s%s" % (loc, r["items"], extra, dyn))
    return 0


if __name__ == "__main__":
    sys.exit(main())
