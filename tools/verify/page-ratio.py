#!/usr/bin/env python3
"""
نسبة صفحة المصحف المعروضة مقابل نسبة الصورة الأصلية.

    python3 tools/verify/page-ratio.py <ui-dump.xml> [logcat.txt] [--w 755] [--h 1080]

**مصدر الحقيقة هو الصورة نفسها، مش الـviewport.** الصفحة معروضة ٥٢٤×٧٤٩
جوه ScrollView ارتفاعه ٥٦٣، فـuiautomator بيرجّع صندوق الـImageView مقصوصًا
على الـviewport (٥٢٤×٥٦٣) — وده مش عيب، ده صفحة بتتسحب. عشان كده لو
اللوج فيه سطر `DAFTARI_IMGCHAIN img=WxH ... bmp=WxH` بنقيس عليه،
وبنطبع الـviewport (`scroll=`) كمعلومة بس.

الحكم: نسبة الصورة المعروضة لازم تساوي نسبة الأصل ±٢٪.
لو مفيش سطر اللوج، بنرجع لصندوق الـdump زي الأول.
"""
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")
CHAIN_RE = re.compile(r"DAFTARI_IMGCHAIN:?\s+img=(\d+)x(\d+).*?scroll=(\d+)x(\d+).*?bmp=(\d+)x(\d+)")


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    if not args:
        print("usage: page-ratio.py <ui.xml> [logcat.txt] [--w N] [--h N]")
        return 2
    dump = args[0]
    logfile = args[1] if len(args) > 1 else None
    w = 755
    h = 1080
    if "--w" in sys.argv:
        w = int(sys.argv[sys.argv.index("--w") + 1])
    if "--h" in sys.argv:
        h = int(sys.argv[sys.argv.index("--h") + 1])

    # ١) سلسلة القياس من اللوج — الحكم على الصورة نفسها
    if logfile:
        try:
            text = open(logfile, encoding="utf-8", errors="replace").read()
        except Exception:
            text = ""
        m = None
        for m2 in CHAIN_RE.finditer(text):
            m = m2
        if m:
            iw, ih, sw, sh, bw, bh = (int(g) for g in m.groups())
            print("PAGE_CHAIN img=%dx%d scroll=%dx%d bmp=%dx%d" % (iw, ih, sw, sh, bw, bh))
            if iw > 0 and bh > 0:
                want = bh / float(bw)
                got = ih / float(iw)
                diff = abs(got - want) / want * 100.0
                print("PAGE_RATIO shown=%.4f original=%.4f diff=%.2f%%" % (got, want, diff))
                ok = diff <= 2.0
                print("PAGE_RATIO_VERDICT=%s" % ("OK" if ok else "CLIPPED_OR_STRETCHED"))
                if sh < ih:
                    print("PAGE_VIEWPORT scroll_h=%d image_h=%d visible=%.1f%% (الصفحة بتتسحب — مش عيب)"
                          % (sh, ih, 100.0 * sh / ih))
                return 0 if ok else 1

    # ٢) رجوع لصندوق الـdump
    try:
        root = ET.parse(dump).getroot()
    except Exception as exc:
        print("PAGE_DUMP_UNREADABLE %s" % exc)
        return 1
    box = None
    for node in root.iter("node"):
        desc = (node.get("content-desc") or "").strip()
        if desc == "صفحة المصحف":
            m = BOUNDS_RE.search(node.get("bounds") or "")
            if m:
                box = tuple(int(g) for g in m.groups())
            break

    if box is None:
        print("PAGE_IMAGE_NOT_FOUND")
        return 1

    x0, y0, x1, y1 = box
    dw, dh = x1 - x0, y1 - y0
    if dw <= 0 or dh <= 0:
        print("PAGE_IMAGE_ZERO_SIZE bounds=%s" % (box,))
        return 1

    want = h / float(w)
    got = dh / float(dw)
    diff = abs(got - want) / want * 100.0
    print("PAGE_IMAGE bounds=[%d,%d][%d,%d] w=%d h=%d" % (x0, y0, x1, y1, dw, dh))
    print("PAGE_RATIO shown=%.4f original=%.4f diff=%.2f%%" % (got, want, diff))
    ok = diff <= 2.0
    print("PAGE_RATIO_VERDICT=%s" % ("OK" if ok else "CLIPPED_OR_STRETCHED"))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
