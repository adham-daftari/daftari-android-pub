#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""٢٢ ديسمبر ٢٠٢٦ — **أي رواية بلا تحقق بصمة متعرضش كـ«متحققة».**

قرار صاحب المشروع (٦:١٧م). والخلفية: الكتالوج كان بيقول `qunbul` ١٬٥٣٨٬٨١٢ بايت
وهو فعلًا ١٬٩١٥٬١٥٤، و`duri` ٢٬٠٥٤٬٣٢٦ وهو ٢٬٠٥٤٬٣٣٥ — يعني التحقق بالبصمة كان
بيفشل على روايتين ومحدش كان بيقيسه أصلًا (مفيش أي `RIWAYAH_SHA` في أي سكربت).

السكربت بيقارن كل ملف `riwayat/mushaf/<key>.json` بـ`bytes` و`sha256` في
`riwayat/catalog.json`، ويطبع سطرًا لكل رواية، والفشل بيوقّف.

**٢٢ ديسمبر ٢٠٢٦ — الحارس كان أعمى في وظيفة اللقطات:**
كان بيقرا `app/src/main/assets/riwayat/catalog.json`، والمجلد ده **مش في الشجرة**
(`app/src/main/assets/*` مستثنى من git) ووظيفة اللقطات **مش بتسحب المحتوى** (بتنزّل
الـAPK بس). فالجولة `51116864307` طلعت `RIWAYAH_SHA=UNKNOWN` و`RIWAYAH_SHA_GATE=FAILED`
على مسار مش موجود — و`FAILED` معناها «رواية بصمتها غلط»، وده كان حكم كاذب.

**القاعدة الجديدة:** المصدر الحقيقي للكتالوج هو **الـAPK** اللي الرحلة بتسطبه
(`unzip` على `assets/riwayat/catalog.json`) — نفس الملف اللي التطبيق بيقراه وقت التشغيل.
ولما مفيش كتالوج لا في المجلد ولا في الـAPK: السكربت بيطلع **`BLIND`** (خروج ٢) مش
`FAILED` (خروج ١)، عشان «القياس ما اشتغلش» ما يتلخبطش مع «القياس قال غلط».

أكواد الخروج: ٠ = OK · ١ = FAILED (mismatch أو missing) · ٢ = BLIND (مفيش كتالوج يُقرا).

الاستخدام: check_riwayah_sha.py [مجلد riwayat] [--apk path/to/app-debug.apk]
"""
import argparse
import hashlib
import json
import os
import sys
import zipfile

APK_CATALOG = "assets/riwayat/catalog.json"
APK_RIWAYAT_DIR = "assets/riwayat"


def open_source(root, apk):
    """يرجّع (اسم_المصدر, دالة_قراءة) أو None لو مفيش كتالوج يُقرا."""
    cat_p = os.path.join(root, "catalog.json")
    if os.path.isfile(cat_p):
        def read(name):
            with open(os.path.join(root, name), "rb") as fh:
                return fh.read()
        return ("dir:%s" % root, read)

    if apk and os.path.isfile(apk):
        try:
            zf = zipfile.ZipFile(apk)
            names = set(zf.namelist())
        except Exception as e:
            print("RIWAYAH_SHA_APK=UNREADABLE — مش قادر أفتح الـAPK: %s" % e)
            return None
        if APK_CATALOG not in names:
            print("RIWAYAH_SHA_APK=NO_CATALOG — الـAPK مش جواه %s" % APK_CATALOG)
            return None

        def read(name):
            return zf.read("%s/%s" % (APK_RIWAYAT_DIR, name))
        return ("apk:%s" % apk, read)

    return None


def main():
    ap = argparse.ArgumentParser(add_help=True)
    ap.add_argument("root", nargs="?", default="app/src/main/assets/riwayat")
    ap.add_argument("--apk", default=None, help="APK اللي الرحلة بتسطبه (مصدر الكتالوج لو المجلد مش موجود)")
    args = ap.parse_args()

    src = open_source(args.root, args.apk)
    if src is None:
        print("RIWAYAH_SHA=BLIND — مفيش catalog.json لا في %s ولا في %s — "
              "القياس ما اشتغلش، وده مش دليل على رواية غلط."
              % (args.root, args.apk or "(مفيش --apk)"))
        return 2
    src_name, read = src
    print("RIWAYAH_SHA_SOURCE=%s" % src_name)

    try:
        cat = json.loads(read("catalog.json").decode("utf-8"))
    except Exception as e:
        print("RIWAYAH_SHA=BLIND — الكتالوج مش مقروء من %s: %s" % (src_name, e))
        return 2
    rows = cat.get("riwayahs") or []
    if not rows:
        print("RIWAYAH_SHA=BLIND — الكتالوج مفيهوش riwayahs (المصدر %s)" % src_name)
        return 2

    ok = bad = missing = 0
    for r in rows:
        key = r.get("key")
        try:
            data = read("mushaf/%s.json" % key)
        except Exception:
            print("RIWAYAH_SHA %-8s MISSING" % key)
            missing += 1
            continue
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
    sys.exit(main())
