#!/usr/bin/env python3
"""runtime-classpath.py — يحوّل تقرير :app:dependencies لمسارات jar/aar حقيقية.

الاستخدام: runtime-classpath.py <مجلد فيه deps.log>  → يكتب rt.cp ويطبع ملخص.

قواعد لازمة (كل واحدة اتكلفت محاولة فاشلة):
  • -jvm بديل لصاحبه (annotation-jvm بديل annotation، coroutines-core-jvm بديل coroutines-core)
    — وعند نفس الإصدار، -jvm بيفوز.
  • -ktx مش بديل: core-ktx مكمّل لـcore، مش مكانه.
  • AAR كلاساتها في transforms-3/*/transformed/*/jars/classes.jar.
  • لو مسار الوحدة مش موجود، دور بالاسم في الكاش كله (وبديل -jvm كمان).
"""
import re
import os
import sys
import glob

out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/manual-build"
root = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")
tf = os.path.expanduser("~/.gradle/caches/transforms-3")


def vkey(s):
    return [int(x) if x.isdigit() else 0 for x in re.split(r"[.\-]", s)]


mods = {}
for line in open(os.path.join(out, "deps.log")):
    m = re.search(r"[+\\|]---\s+([\w.\-]+):([\w.\-]+):([\w.\-]+)(\s+->\s+([\w.\-]+))?", line)
    if not m:
        continue
    g, a, v = m.group(1), m.group(2), m.group(3)
    if m.group(5):
        v = m.group(5)
    if v.endswith("(*)"):
        v = v[:-3]
    if a in ("kotlin-stdlib-jdk7", "kotlin-stdlib-jdk8", "kotlin-stdlib-common"):
        continue
    base = re.sub(r"-jvm$", "", a)
    k = (g, base)
    cur = mods.get(k)
    if cur is None:
        mods[k] = (a, v)
    else:
        ca, cv = cur
        if vkey(v) > vkey(cv):
            mods[k] = (a, v)
        elif vkey(v) == vkey(cv) and a.endswith("-jvm"):
            mods[k] = (a, v)

tmap = {}
for p in glob.glob(os.path.join(tf, "*", "transformed", "*", "jars", "classes.jar")):
    n = os.path.basename(os.path.dirname(os.path.dirname(p))).replace("jetified-", "")
    m = re.match(r"^(.*?)-(\d[\w.\-]*)$", n)
    if m:
        tmap[(m.group(1), m.group(2))] = p

_all = None


def find_by_name(fn):
    global _all
    if _all is None:
        _all = {}
        for dp, _dn, fs in os.walk(root):
            for f in fs:
                if f.endswith(".jar") and "sources" not in f and "javadoc" not in f:
                    _all.setdefault(f, os.path.join(dp, f))
    return _all.get(fn)


res = []
miss = []
for (g, b), (a, v) in sorted(mods.items()):
    d = os.path.join(root, g, a, v)
    js = [f for f in glob.glob(d + "/**/*.jar", recursive=True)
          if "sources" not in f and "javadoc" not in f]
    if js:
        res.append(sorted(js)[0])
        continue
    if (a, v) in tmap:
        res.append(tmap[(a, v)])
        continue
    p = (find_by_name("%s-%s.jar" % (a, v))
         or find_by_name("%s-jvm-%s.jar" % (a, v))
         or find_by_name("%s-%s.jar" % (b, v))
         or find_by_name("%s-jvm-%s.jar" % (b, v)))
    if p:
        res.append(p)
        continue
    miss.append("%s:%s:%s" % (g, a, v))

seen = set()
final = [p for p in res if not (p in seen or seen.add(p))]
with open(os.path.join(out, "rt.cp"), "w") as fh:
    fh.write(":".join(final))
print("deps_resolved=%d missing=%d %s" % (len(final), len(miss), ", ".join(miss[:5])))
