#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""٢٢ ديسمبر ٢٠٢٦ — **أي رواية بلا تحقق بصمة متعرضش كـ«متحققة».**

قرار صاحب المشروع (٦:١٧م). والخلفية: الكتالوج كان بيقول `qunbul` ١٬٥٣٨٬٨١٢ بايت
وهو فعلًا ١٬٩١٥٬١٥٤، و`duri` ٢٬٠٥٤٬٣٢٦ وهو ٢٬٠٥٤٬٣٣٥ — يعني التحقق بالبصمة كان
بيفشل على روايتين ومحدش كان بيقيسه أصلًا (مفيش أي `RIWAYAH_SHA` في أي سكربت).

السكربت بيقارن كل ملف `riwayat/mushaf/<key>.json` في الحزمة بـ`bytes` و`sha256`
في `riwayat/catalog.json`، ويطبع سطرًا لكل رواية، والفشل بيوقّف.

الاستخدام: check_riwayah_sha.py [مجلد riwayat]
"""
import hashlib
import json
import os
import sys


def main(root):
    cat_p = os.path.join(root, "catalog.json")
    try:
        cat = json.load(open(cat_p, encoding="utf-8"))
    except Exception as e:
        print("RIWAYAH_SHA=UNKNOWN — مش قادر أقرا catalog.json: %s" % e)
        return 1
    rows = cat.get("riwayahs") or []
    if not rows:
        print("RIWAYAH_SHA=UNKNOWN — الكتالوج مفيهوش riwayahs")
        return 1
    ok = bad = missing = 0
    for r in rows:
        key = r.get("key")
        p = os.path.join(root, "mushaf", "%s.json" % key)
        if not os.path.isfile(p):
            print("RIWAYAH_SHA %-8s MISSING" % key)
            missing += 1
            continue
        data = open(p, "rb").read()
        size = len(data)
        sha = hashlib.sha256(data).hexdigest()
        size_ok = (size == r.get("bytes"))
        sha_ok = (sha == (r.get("sha256") or "").strip())
        if size_ok and sha_ok:
            ok += 1
            print("RIWAYAH_SHA %-8s OK bytes=%d" % (key, size))
        else:
            bad += 1
            print("RIWAYAH_SHA %-8s MISMATCH bytes=%d/%s sha=%s/%s"
                  % (key, size, r.get("bytes"), sha[:12], str(r.get("sha256"))[:12]))
    print("RIWAYAH_SHA_TOTAL ok=%d mismatch=%d missing=%d" % (ok, bad, missing))
    print("RIWAYAH_SHA=%s" % ("OK" if (bad == 0 and missing == 0) else "FAILED"))
    return 0 if (bad == 0 and missing == 0) else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/riwayat"))
