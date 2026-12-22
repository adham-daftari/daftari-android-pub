#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""٢٢ ديسمبر ٢٠٢٦ — **اللوج مكانش بيسّمّي اختبار واحد.**

المدير سأل: «ReciteAlignVectorsTest شغال على CI ولا لسه؟» — والجواب الوحيد اللي كان
متاح من اللوج هو «`Task :app:testDebugUnitTest` نجح». وده **مش دليل** إن الاختبار
نفسه اشتغل: `testDebugUnitTest` بينجح حتى لو مفيش اختبارات أصلًا.

السكربت ده بيقرا تقارير JUnit اللي Gradle بيكتبها في
`app/build/test-results/testDebugUnitTest/*.xml`، وبيطبع **اسم كل فئة** بعددها
وفشلها، فبقى الاسم مقتبسًا من التقرير مش مستنتاجًا من نجاح التاسك.

الاستخدام: python3 name_tests.py [مجلد التقارير]
"""
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET


def main(root):
    files = sorted(glob.glob(os.path.join(root, "*.xml")))
    if not files:
        print("TEST_CLASSES=NONE — مفيش تقارير في %s (يعني مفيش اختبار اشتغل)" % root)
        return 1
    total = failed = 0
    for f in files:
        try:
            r = ET.parse(f).getroot()
        except Exception as e:
            print("TEST_CLASS_UNREADABLE %s :: %s" % (os.path.basename(f), e))
            continue
        name = r.get("name") or os.path.basename(f)
        t = int(r.get("tests") or 0)
        fl = int(r.get("failures") or 0)
        er = int(r.get("errors") or 0)
        sk = int(r.get("skipped") or 0)
        total += t
        failed += fl + er
        print("TEST_CLASS %s tests=%d failures=%d errors=%d skipped=%d" % (name, t, fl, er, sk))
    print("TEST_TOTAL=%d" % total)
    print("TEST_FAILED=%d" % failed)
    print("TEST_NAMING=%s" % ("OK" if total > 0 else "EMPTY"))
    return 0 if total > 0 and failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "app/build/test-results/testDebugUnitTest"))
