#!/usr/bin/env python3
"""
جرد الأصول: كل ملف الكود بيقراه من assets — وموجود ولا ناقص، ولو ناقص ليه.

    python3 tools/verify/asset-inventory.py [--apk-assets FILE] [--json]

`--apk-assets FILE`: ملف فيه مسارات الأصول زي ما هي جوّه الـAPK فعليًا
(`unzip -Z1 app-debug.apk | grep '^assets/'`). لو اتمرّر، بيتأكد كمان إن
اللي في الشجرة وصل للـAPK.

**تصنيف النقص — الفصل اللي بيفرق:**
  NOT_AUTHORED  = الكود بيطلب الملف ومفيش ملف بالمسار ده في أي مكان في
                  الشجرة. ده محتوى لازم يتألف — الحزم مش هتحله.
  NOT_PACKAGED  = الملف موجود في الشجرة بس مش تحت assets/. نقل/إعدادات.
  PATH_MISMATCH = الملف مش بالمسار المطلوب، بس نفس اسمه موجود تحت assets في
                  مسار تاني. يعني المسار في الكود غلط، مش الملف ناقص.
  (glob/prefix) = مسار مبني بمتغيّر أو مجلد: بيتحقق إن فيه أي ملف مطابق.

**قوائم البدائل:** `listOf("A", "B", "C")` مش ثلاث متطلبات، ده متطلب واحد
بثلاث أسماء محتملة؛ وجود واحد بس بيكفي. من غير ده بيطلع إيجابيات كاذبة
زي `docs/CHANGELOG.json` في Sys64.kt (قايمة احتياطية فيها CHANGELOG.json
موجود في الجذر).

كود الخروج 1 لو فيه أي نقص حقيقي (NOT_AUTHORED أو NOT_PACKAGED).
"""
import argparse
import json
import os
import re
import sys

ROOT = os.environ.get("REPO", ".")

EXTS = (
    "json", "db", "sqlite3", "sqlite", "txt", "csv", "webp", "png", "jpg", "jpeg",
    "mp3", "ogg", "wav", "m4a", "html", "js", "css", "ttf", "otf", "woff", "woff2",
    "pdf", "zip", "xml", "svg",
)
EXT_RE = re.compile(r"\.(" + "|".join(EXTS) + r")$", re.I)

OPEN_RE = re.compile(r'assets\.open(?:Fd)?\(\s*"([^"]+)"')
CONTENT_RE = re.compile(r'Content\.(?:visible|audit)\(\s*[A-Za-z_.()]+,\s*"([^"]+)"')
CONTENT_EMPTY_RE = re.compile(r'Content\.empty\(\s*[^,]+,\s*[^,]+,\s*[^,]+,\s*"([^"]+)"')
# مساعدات قراءة في الشجرة: SA.json(c, "path") · SA.missing(c, s, "path", ...)
HELPER_JSON_RE = re.compile(r'\.json\(\s*[^,()]+,\s*"([^"]+)"')
HELPER_MISSING_RE = re.compile(r'\.missing\(\s*[^,]+,\s*[^,]+,\s*"([^"]+)"')
LITERAL_RE = re.compile(r'"([A-Za-z0-9_][A-Za-z0-9_./\-]*\.[A-Za-z0-9]{2,5})"')

SKIP_DIRS = {".git", "build", ".gradle", ".idea", "node_modules", ".kotlin"}


def walk_files(base, skip=True):
    for root, dirs, files in os.walk(base):
        if skip:
            dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        for f in files:
            yield os.path.join(root, f)


def rel(p):
    return os.path.relpath(p, ROOT)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk-assets", dest="apk_assets")
    ap.add_argument("--json", action="store_true")
    args = ap.parse_args()

    assets_dir = os.path.join(ROOT, "app/src/main/assets")
    have = set()
    for p in walk_files(assets_dir):
        have.add(os.path.relpath(p, assets_dir).replace(os.sep, "/"))
    apk = None
    if args.apk_assets:
        apk = set()
        for line in open(args.apk_assets, encoding="utf-8"):
            line = line.strip()
            if line.startswith("assets/"):
                apk.add(line[len("assets/"):])
        # ١ يناير ٢٠٢٧ — **الـAPK بديل للشجرة، مش إضافة عليها.**
        # شجرة المطوّر فاضية (`assets/.gitkeep`) والمحتوى بيتسحب وقت البناء، فقياس
        # «الملف موجود؟» على الشجرة وحدها طلّع ٨٧ ملف «ناقص» وهو مشحون فعلًا فى الـAPK.
        # اللى بيشحن هو الـAPK، فوجوده فيه وجود.
        have |= apk

    if not have:
        print("ASSETS_DIR_MISSING=" + assets_dir)
        return 2

    reqs = []
    for path in walk_files(os.path.join(ROOT, "app/src/main/java"), skip=False):
        if not path.endswith((".kt", ".java")):
            continue
        try:
            text = open(path, encoding="utf-8", errors="replace").read()
        except OSError:
            continue
        for i, line in enumerate(text.splitlines(), 1):
            where = "%s:%d" % (rel(path), i)
            # ١ يناير ٢٠٢٧ — **التعليق مش طلب.** `library2/narrators.json` اتعدّ
            # «ملف مطلوب» وهو مذكور فى تعليق بس (مفيش `assets.open` ليه فى أى سطر)،
            # فطلع بند ناقص مش موجود. الطلب الحقيقى هو سطر كود بيفتح الملف.
            if line.lstrip().startswith(("*", "//", "/*", "*/")):
                continue

            # قايمة بدائل على نفس السطر: أي واحد موجود بيكفي
            if "listOf(" in line:
                alts = []
                for m in LITERAL_RE.finditer(line):
                    lit = m.group(1)
                    if EXT_RE.search(lit):
                        alts.append(lit)
                if len(alts) > 1:
                    reqs.append({"kind": "alts", "alts": sorted(set(alts)), "at": {where}})
                    continue

            for m in OPEN_RE.finditer(line):
                v = m.group(1)
                if "$" in v or v.endswith("/"):
                    reqs.append({"kind": "prefix" if v.endswith("/") else "glob",
                                 "alts": [v], "at": {where}})
                else:
                    reqs.append({"kind": "single", "alts": [v], "at": {where}})
            for m in CONTENT_RE.finditer(line):
                reqs.append({"kind": "single", "alts": ["library2/" + m.group(1) + ".json"],
                             "at": {where}})
            for m in CONTENT_EMPTY_RE.finditer(line):
                reqs.append({"kind": "single", "alts": ["library2/" + m.group(1) + ".json"],
                             "at": {where}})
            for m in HELPER_JSON_RE.finditer(line):
                reqs.append({"kind": "single", "alts": [m.group(1)], "at": {where}})
            for m in HELPER_MISSING_RE.finditer(line):
                reqs.append({"kind": "single", "alts": [m.group(1)], "at": {where}})
            # ثابت مسار بيتقرا بعدين: const val ASSET = "quran/sura-index.json"
            for m in LITERAL_RE.finditer(line):
                lit = m.group(1)
                if "/" not in lit or not EXT_RE.search(lit):
                    continue
                if lit.startswith(("http", "res/", "META-INF")):
                    continue
                reqs.append({"kind": "single", "alts": [lit], "at": {where}})

    merged = {}
    for r in reqs:
        key = (r["kind"], tuple(r["alts"]))
        if key in merged:
            merged[key]["at"] |= r["at"]
        else:
            merged[key] = r
    reqs = list(merged.values())

    def seg_re(seg):
        out = []
        for part in re.split(r"(\$\{[^}]*\}|\$[A-Za-z_][A-Za-z0-9_]*)", seg):
            out.append("[^/]*" if part.startswith("$") else re.escape(part))
        return re.compile("^" + "".join(out) + "$")

    def glob_hits(tmpl):
        """مطابقة مقطع-بمقطع. مقطع متغيّر ممكن يطابق صفر مقاطع، لأن المسار
        المبني بيطلع أقصر من القالب لما المتغيّر يبقى فاضي."""
        pat = tmpl.strip("/").split("/")
        pat_re = [seg_re(x) for x in pat]
        pat_all_var = [bool(re.fullmatch(r"\$[^/]*", x)) for x in pat]
        hits = []
        for h in have:
            segs = h.split("/")
            m, n = len(pat_re), len(segs)
            memo = {}

            def match(i, j):
                key = (i, j)
                if key in memo:
                    return memo[key]
                if i == m:
                    res = (j == n)
                elif j < n and pat_re[i].match(segs[j]):
                    res = match(i + 1, j + 1)
                elif pat_all_var[i]:
                    res = match(i + 1, j)
                else:
                    res = False
                memo[key] = res
                return res

            if match(0, 0):
                hits.append(h)
        return hits

    def satisfied(r):
        if r["kind"] == "prefix":
            return any(h.startswith(r["alts"][0]) for h in have)
        if r["kind"] == "glob":
            return bool(glob_hits(r["alts"][0]))
        return any(a in have for a in r["alts"])

    ok = [r for r in reqs if satisfied(r)]
    bad = [r for r in reqs if not satisfied(r)]

    suffixes = set()
    if bad:
        for p in walk_files(ROOT):
            suffixes.add(os.path.relpath(p, ROOT).replace(os.sep, "/"))

    def authored(a):
        tail = a.lstrip("./")
        for s in suffixes:
            if s == tail or s.endswith("/" + tail):
                return True
        return False

    have_basenames = {}
    for h in have:
        have_basenames.setdefault(h.rsplit("/", 1)[-1], []).append(h)

    # قوالب فاضية: الملف موجود بس جواه _schema ومفيش عناصر. وجوده مش معناها
    # إن الشاشة ليها محتوى، فبيتبلّغ لوحده.
    stubs = []
    for r in ok:
        for a in r["alts"]:
            if not a.endswith(".json") or a not in have:
                continue
            full = os.path.join(assets_dir, a)
            try:
                d = json.load(open(full, encoding="utf-8"))
            except Exception:
                continue
            if isinstance(d, dict):
                content_keys = ("items", "entries", "rows", "sections", "questions",
                                "banks", "list", "data", "paths", "chapters", "cards")
                present = [k for k in content_keys if k in d]
                other_real = any(isinstance(v, list) and v
                                 for k, v in d.items() if k not in content_keys)
                if present and not other_real and all(not d[k] for k in present):
                    stubs.append({"path": a, "bytes": os.path.getsize(full),
                                  "at": sorted(r["at"])})
                elif "_schema" in d and not present and not other_real:
                    stubs.append({"path": a, "bytes": os.path.getsize(full),
                                  "at": sorted(r["at"])})
            elif isinstance(d, list) and not d:
                stubs.append({"path": a, "bytes": os.path.getsize(full),
                              "at": sorted(r["at"])})

    not_authored, not_packaged, path_mismatch = [], [], []
    for r in bad:
        if r["kind"] in ("prefix", "glob"):
            not_authored.append(r)
            continue
        if any(authored(a) for a in r["alts"]):
            not_packaged.append(r)
            continue
        hits = []
        for a in r["alts"]:
            hits += have_basenames.get(a.rsplit("/", 1)[-1], [])
        if hits:
            r["hint"] = sorted(set(hits))
            path_mismatch.append(r)
        else:
            not_authored.append(r)

    result = {
        "assets_files": len(have),
        "requirements": len(reqs),
        "satisfied": len(ok),
        "missing": len(bad),
        "not_authored": len(not_authored),
        "not_packaged": len(not_packaged),
        "path_mismatch": len(path_mismatch),
        "stub_only": len(stubs),
        "apk_assets": len(apk) if apk is not None else None,
    }

    if args.json:
        print(json.dumps(result, ensure_ascii=False))
        return 1 if (not_authored or not_packaged) else 0

    print("ASSETS_FILES=%d" % result["assets_files"])
    print("REQUIREMENTS=%d" % result["requirements"])
    print("REFS_PRESENT=%d" % result["satisfied"])
    print("REFS_MISSING=%d" % result["missing"])
    print("MISSING_NOT_AUTHORED=%d" % result["not_authored"])
    print("MISSING_NOT_PACKAGED=%d" % result["not_packaged"])
    print("PATH_MISMATCH=%d" % result["path_mismatch"])
    print("PRESENT_BUT_STUB=%d" % result["stub_only"])
    if apk is not None:
        only_tree = sorted(have - apk)
        print("APK_ASSETS=%d" % len(apk))
        print("IN_TREE_NOT_IN_APK=%d" % len(only_tree))
        for p in only_tree[:40]:
            print("  ! %s" % p)
    print()

    if not_authored:
        print("## NOT_AUTHORED — مفيش ملف بالمسار ده في الشجرة (محتوى لازم يتألف)")
        for r in not_authored:
            print("- %s" % " | ".join(r["alts"]))
            for w in sorted(r["at"]):
                print("    %s" % w)
        print()
    if not_packaged:
        print("## NOT_PACKAGED — متألّف في الشجرة بس مش تحت assets/")
        for r in not_packaged:
            print("- %s" % " | ".join(r["alts"]))
            for w in sorted(r["at"]):
                print("    %s" % w)
        print()
    if stubs:
        print("## PRESENT_BUT_STUB — الملف موجود بس قالب فاضي (_schema بدون عناصر)")
        for st in stubs:
            print("- %s  (%d بايت)" % (st["path"], st["bytes"]))
            for w in st["at"]:
                print("    %s" % w)
        print()
    if path_mismatch:
        print("## PATH_MISMATCH — الملف موجود باسمه تحت assets بس في مسار تاني")
        for r in path_mismatch:
            print("- %s   -> %s" % (" | ".join(r["alts"]), ", ".join(r.get("hint", []))))
            for w in sorted(r["at"]):
                print("    %s" % w)
        print()

    return 1 if (not_authored or not_packaged) else 0


if __name__ == "__main__":
    sys.exit(main())
