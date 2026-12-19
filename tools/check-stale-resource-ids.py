#!/usr/bin/env python3
"""فحص أرقام موارد قديمة في كلاسات متجمّعة.

السبب (١٤ ديسمبر ٢٠٢٦): كلاسات الـview binding اتجمّعت ضد R.jar قديم، فالـIDs
اتزحزحت بعد إعادة توليد الموارد، و`ActivityMainBinding` بقى يدوّر على `mh_tabbar`
برقم مش موجود → `findViewById` رجّع null → NPE → شاشة «حصل خطأ في فتح الشاشة».
الفحص ده بيمسك العيلة دي كلها: أي رقم في نطاق الموارد جوه أي .class لازم يكون
موجود في resources.arsc بتاع الـAPK اللي هيتسلّم.

الاستخدام:
  tools/check-stale-resource-ids.py <apk> <class-dir> [<class-dir> ...]
بيرجع 0 لو نضيف، 1 لو فيه رقم قديم.
"""
import os
import re
import struct
import subprocess
import sys

RES_MIN, RES_MAX = 0x7F000000, 0x7FFFFFFF
SENTINELS = {0x7FFFFFFF}  # Integer.MAX_VALUE مستخدم في المقارنات، مش مورد


def cp_ints(path):
    try:
        with open(path, 'rb') as f:
            data = f.read()
    except OSError:
        return []
    if len(data) < 10 or data[:4] != b'\xca\xfe\xba\xbe':
        return []
    count = struct.unpack('>H', data[8:10])[0]
    i, idx, out = 10, 1, []
    while idx < count and i < len(data):
        tag = data[i]
        if tag == 1:
            ln = struct.unpack('>H', data[i + 1:i + 3])[0]
            i += 3 + ln
        elif tag in (7, 8, 16, 19, 20):
            i += 3
        elif tag == 15:
            i += 4
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            if tag == 3:
                out.append(struct.unpack('>i', data[i + 1:i + 5])[0])
            i += 5
        elif tag in (5, 6):
            i += 9
            idx += 1
        else:
            break
        idx += 1
    return out


def arsc_ids(apk, aapt2):
    out = subprocess.run([aapt2, 'dump', 'resources', apk],
                         capture_output=True, text=True).stdout
    ids = set()
    for line in out.splitlines():
        m = re.search(r'resource (0x7f[0-9a-f]+)', line)
        if m:
            ids.add(int(m.group(1), 16))
    return ids


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2
    apk, roots = sys.argv[1], sys.argv[2:]
    sdk = os.environ.get('ANDROID_HOME') or os.path.expanduser('~/sdk')
    aapt2 = None
    bt = os.path.join(sdk, 'build-tools')
    if os.path.isdir(bt):
        for v in sorted(os.listdir(bt), reverse=True):
            cand = os.path.join(bt, v, 'aapt2')
            if os.path.isfile(cand):
                aapt2 = cand
                break
    if not aapt2:
        print("FAIL: aapt2 مش موجود، الفحص ما اتعملش")
        return 1
    ids = arsc_ids(apk, aapt2)
    if not ids:
        print("FAIL: مقدرتش أقرا resources.arsc من الـAPK")
        return 1
    bad, total = {}, 0
    for root in roots:
        for dirpath, _, files in os.walk(root):
            for fn in files:
                if not fn.endswith('.class'):
                    continue
                total += 1
                p = os.path.join(dirpath, fn)
                for v in cp_ints(p):
                    if RES_MIN <= v <= RES_MAX and v not in SENTINELS and v not in ids:
                        bad.setdefault(os.path.relpath(p, root), set()).add(hex(v))
    print(f"كلاسات متفحّصة: {total} · موارد في الـarsc: {len(ids)}")
    stale = []
    rjar = os.environ.get('R_JAR')
    if rjar and os.path.isfile(rjar):
        rt = os.path.getmtime(rjar)
        for root in roots:
            for dirpath, _, files in os.walk(root):
                for fn in files:
                    if fn.endswith('.class'):
                        fp = os.path.join(dirpath, fn)
                        if os.path.getmtime(fp) >= rt:
                            continue
                        # بس الكلاسات اللي فيها أرقام موارد هي اللي بتضر
                        if any(RES_MIN <= v <= RES_MAX and v not in SENTINELS for v in cp_ints(fp)):
                            stale.append(os.path.relpath(fp, root))
        print(f"R.jar: {rjar}")
        print(f"كلاسات أقدم من R.jar: {len(stale)}")
        for k in stale[:10]:
            print("     -", k)
    else:
        print("تخطّي: R_JAR مش متحدد، فحص توقيت الكلاسات ما اتعملش")
    if bad or stale:
        if bad:
            print(f"FAIL {len(bad)} كلاس فيه أرقام موارد مش موجودة في الـarsc")
            for k, v in list(bad.items())[:10]:
                print("     -", k, sorted(v)[:6])
        if stale:
            print("FAIL كلاسات متجمّعة قبل آخر توليد للموارد — لازم تتعاد ترجمتها")
        return 1
    print("OK   كل رقم مورد موجود في الـarsc، ومفيش كلاس متجمّع قبل R.jar")
    return 0


if __name__ == '__main__':
    sys.exit(main())
