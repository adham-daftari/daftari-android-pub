#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس أسماء المسارات — **قبل** أول لقطة، مش بعد ربع ساعة.

٢٤ ديسمبر ٢٠٢٦ — جولة `sharh3` كتبت `AdhkarBab` · `BooksAll` · `BookReader:qisas`.
التلاتة ما كانوش أسماء يقبلها `Routes.open`، فطلعوا `ROUTE_NOT_FOUND` في `failed.txt`
**بعد** ما الجولة صوّرت. النتيجة: الجولة قاست شاشتين من خمسة، واللي قرا `VERDICT`
شاف `ok` على حاجتين وحسب الجولة خلصت. اسم مسار غلط لازم يوقف الجولة قبل أول أمر `adb`.

الاستخدام: check_route_names.py Name1 Name2 … [--routes app/src/main/java/.../Routes.kt]
الخروج 0 لو كل الأسماء معروفة، و1 لو فيه اسم مش معروف (وبيطبع قايمة المعروف).
"""
import os
import re
import sys

DEFAULT_ROUTES = 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt'


def known(routes_path):
    src = open(routes_path, encoding='utf-8').read()
    keys, prefixes = set(), set()
    for line in src.splitlines():
        code = line.split('//')[0]
        for m in re.finditer(r'"([A-Za-z0-9_]+)"\s*->', code):
            keys.add(m.group(1))
        for m in re.finditer(r'id\.startsWith\("([A-Za-z0-9_]+):"\)', code):
            prefixes.add(m.group(1))
        for m in re.finditer(r'id\s*==\s*"([A-Za-z0-9_]+)"', code):
            keys.add(m.group(1))
    return keys, prefixes


def class_fqns(root='app/src/main/java'):
    """كل الأسماء الكاملة للكلاسات في الشجرة — مرجع `Class:<fqn>`."""
    out = set()
    for dirpath, _, files in os.walk(root):
        for f in files:
            if not f.endswith('.kt'):
                continue
            try:
                src = open(os.path.join(dirpath, f), encoding='utf-8', errors='replace').read()
            except OSError:
                continue
            pkg = re.search(r'^package\s+([\w.]+)', src, re.M)
            if not pkg:
                continue
            for m in re.finditer(r'^\s*(?:@\w+\s*)*(?:public |internal |private |abstract |open |sealed )*'
                                 r'(?:class|object)\s+([A-Za-z0-9_]+)', src, re.M):
                out.add(pkg.group(1) + '.' + m.group(1))
    return out


def main(argv):
    routes = DEFAULT_ROUTES
    if '--routes' in argv:
        routes = argv[argv.index('--routes') + 1]
        argv = [a for a in argv if a != '--routes' and a != routes]
    if not os.path.isfile(routes):
        print('ROUTE_NAMES_FAIL — مفيش %s، والحارس مش قادر يفحص' % routes)
        return 1
    keys, prefixes = known(routes)
    names = [a for a in argv if a and not a.startswith('--')]
    if not names:
        print('ROUTE_NAMES_FAIL — مفيش أسماء تتفحص')
        return 1
    bad = []
    for n in names:
        # ٢٥ ديسمبر ٢٠٢٦ — **الفصل على `:` بس.** كان `[:.-]`، فـ`Lib-exercises` بيتقسم عند
        # الشرطة ويطلع بادئته `Lib` — وهي بادئة معروفة ⇒ **الحارس بيقبل اسمًا `Routes.open`
        # بيرفضه**. جولة `sharh4` طلّعت ٣ أسماء كده (`Lib-exercises` · `Lib-hd_secs?q=…` ·
        # `Lib-tafsir_sura?a=…`) وبوابة الأسماء عدّتهم، والجولة اكتشفتهم بـ`ROUTE_NOT_FOUND`
        # بعد ١٥ دقيقة. المسار في التطبيق `Lib:<mode>?q=…`، والفاصل `:` وبس.
        # ٢٥ ديسمبر ٢٠٢٦ — **`Class:<fqn>` عيلة معروفة، بس الكلاس لازم يكون موجود.**
        # الهارنس بيفتحها بـ`screen_debug` (reflection، debug بس)، و`Class.forName` على
        # كلاس مش موجود بيرجع للصفحة اللي قبلها بلا رسالة — لقطة لشاشة تانية اسمها اسم
        # الشاشة المطلوبة. القايمة القديمة كان فيها سطر لكلاس مش موجود بالظبط كده.
        if n.startswith('Class:'):
            if n[len('Class:'):] in class_fqns():
                continue
            bad.append(n)
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **`|extra` مش جزء من اسم المسار.** الهارنس بيقرا
        # `S42Live|book=abudawud` كـ«افتح S42Live ومرّر extra»، والحارس كان بيقارن
        # النص كله فبيرفضه ويوقف الجولة كلها (`ROUTE_NAMES_UNKNOWN=1`).
        # الاسم اللي بيتحاكم هو اللي قبل `|` — والـextra بيتحاكم في الهارنس نفسه
        # (`BOOK_INVALID` لو الكتاب ما اتغيّرش).
        name = n.split('|', 1)[0]
        head = name.split('?', 1)[0]
        base = head.split(':', 1)[0]
        if name in keys or head in keys or base in prefixes or base in keys:
            continue
        bad.append(n)
    if bad:
        print('ROUTE_NAMES_UNKNOWN=%d — الجولة ما بتبدأش بأسماء مش معروفة.' % len(bad))
        for n in bad:
            print('  UNKNOWN %s' % n)
        print('  معروف: keys=%d prefixes=%d (زي: %s)'
              % (len(keys), len(prefixes), ' · '.join(sorted(list(prefixes))[:8])))
        return 1
    print('ROUTE_NAMES_OK=%d' % len(names))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
