#!/usr/bin/env python3
"""Minimal Maven/Google-Maven dependency resolver for the Daftari compile gate.

No gradle. Fetches POMs, walks compile/runtime dependencies transitively,
picks the highest version per group:artifact, downloads .aar/.jar and turns
every .aar into a classes.jar (+ keeps its R.txt for R generation).
"""
import os, re, sys, json, zipfile, shutil, urllib.request, urllib.error
import xml.etree.ElementTree as ET

REPOS = [
    "https://dl.google.com/dl/android/maven2",
    "https://repo1.maven.org/maven2",
]
CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "dl")
JARS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "jars")

# What app/build.gradle declares (implementation deps).
ROOTS = [
    ("androidx.core", "core-ktx", "1.10.1"),
    ("androidx.appcompat", "appcompat", "1.6.1"),
    ("com.google.android.material", "material", "1.9.0"),
    ("androidx.constraintlayout", "constraintlayout", "2.1.4"),
    ("androidx.recyclerview", "recyclerview", "1.3.1"),
    ("androidx.fragment", "fragment-ktx", "1.6.0"),
    ("androidx.lifecycle", "lifecycle-runtime-ktx", "2.6.1"),
    ("androidx.room", "room-runtime", "2.5.2"),
    ("androidx.room", "room-ktx", "2.5.2"),
    ("com.batoulapps.adhan", "adhan", "1.2.1"),
    ("com.google.zxing", "core", "3.5.2"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-android", "1.6.4"),
]

UA = {"User-Agent": "Mozilla/5.0 (dependency-fetch)"}


def fetch(url, dest):
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return True
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    req = urllib.request.Request(url, headers=UA)
    try:
        with urllib.request.urlopen(req, timeout=90) as r, open(dest + ".part", "wb") as f:
            shutil.copyfileobj(r, f)
    except urllib.error.HTTPError:
        return False
    except Exception as e:
        print("  net error %s: %s" % (url, e))
        return False
    os.replace(dest + ".part", dest)
    return True


def pom_path(g, a, v, ext):
    return "%s/%s/%s/%s-%s.%s" % (g.replace(".", "/"), a, v, a, v, ext)


def get_pom(g, a, v):
    dest = os.path.join(CACHE, pom_path(g, a, v, "pom"))
    for repo in REPOS:
        if fetch(repo + "/" + pom_path(g, a, v, "pom"), dest):
            return dest
    return None


def parse_pom(path):
    """Returns (packaging, props, deps[list of (g,a,v,type,scope,optional)])"""
    tree = ET.parse(path)
    root = tree.getroot()
    ns = ""
    if root.tag.startswith("{"):
        ns = root.tag.split("}")[0] + "}"

    def q(t):
        return ns + t

    def txt(el, tag, default=None):
        e = el.find(q(tag))
        return e.text.strip() if (e is not None and e.text) else default

    props = {}
    pe = root.find(q("properties"))
    if pe is not None:
        for c in pe:
            props[c.tag.replace(ns, "")] = (c.text or "").strip()

    group = txt(root, "groupId")
    artifact = txt(root, "artifactId")
    version = txt(root, "version")
    parent = root.find(q("parent"))
    if parent is not None:
        pg, pa, pv = txt(parent, "groupId"), txt(parent, "artifactId"), txt(parent, "version")
        group = group or pg
        version = version or pv
        props.setdefault("project.parent.version", pv or "")
        props.setdefault("parent.version", pv or "")
    props["project.groupId"] = group or ""
    props["project.artifactId"] = artifact or ""
    props["project.version"] = version or ""
    props["pom.groupId"] = group or ""
    props["pom.version"] = version or ""
    props["version"] = version or ""

    # inherit parent's <properties> for versions used in dependencyManagement-free poms
    if parent is not None:
        pp = get_pom(txt(parent, "groupId"), txt(parent, "artifactId"), txt(parent, "version"))
        if pp:
            try:
                _, pprops, _ = parse_pom(pp)
                for k, v in pprops.items():
                    props.setdefault(k, v)
                props["project.parent.version"] = txt(parent, "version")
                props["parent.version"] = txt(parent, "version")
            except Exception:
                pass

    packaging = txt(root, "packaging", "jar")
    deps = []

    def subst(s):
        if not s:
            return s
        for _ in range(5):
            m = re.search(r"\$\{([^}]+)\}", s)
            if not m:
                break
            key = m.group(1)
            val = props.get(key)
            if val is None:
                # ${project.parent.version} style leftovers
                val = props.get(key.replace("project.", ""), "")
            s = s[: m.start()] + str(val) + s[m.end():]
        return s

    def walk(container):
        de = container.find(q("dependencies"))
        if de is None:
            return
        for d in de.findall(q("dependency")):
            dg = subst(txt(d, "groupId"))
            da = subst(txt(d, "artifactId"))
            dv = subst(txt(d, "version"))
            dt = txt(d, "type", "jar")
            ds = txt(d, "scope", "compile")
            do = (txt(d, "optional", "false") or "false").lower() == "true"
            if dv and (dv.startswith("[") or dv.startswith("(")):
                inner = dv.strip("[]()").split(",")[0].strip()
                dv = inner or dv
            if not dg or not da or not dv or "${" in dv:
                continue
            deps.append((dg, da, dv, dt, ds, do))

    dm = root.find(q("dependencyManagement"))
    if dm is not None:
        # versions only; we resolve each dep's own pom anyway
        pass
    walk(root)
    return packaging, props, deps


def vkey(v):
    return [int(x) if x.isdigit() else x for x in re.split(r"[.\-]", v)]


def higher(a, b):
    try:
        ka, kb = vkey(a), vkey(b)
        for x, y in zip(ka, kb):
            if x == y:
                continue
            if isinstance(x, int) and isinstance(y, int):
                return x > y
            return str(x) > str(y)
        return len(ka) > len(kb)
    except Exception:
        return a > b


def resolve():
    chosen = {}
    queue = [(g, a, v) for g, a, v in ROOTS]
    seen_poms = set()
    while queue:
        g, a, v = queue.pop(0)
        key = (g, a)
        if key in chosen:
            if higher(v, chosen[key]):
                chosen[key] = v
            elif chosen[key] != v:
                continue
        else:
            chosen[key] = v
        if (g, a, v) in seen_poms:
            continue
        seen_poms.add((g, a, v))
        pom = get_pom(g, a, v)
        if not pom:
            print("POM MISSING %s:%s:%s" % (g, a, v))
            continue
        try:
            packaging, props, deps = parse_pom(pom)
        except Exception as e:
            print("POM PARSE FAIL %s:%s:%s %s" % (g, a, v, e))
            continue
        for dg, da, dv, dt, ds, do in deps:
            if ds in ("test", "provided", "system") or do:
                continue
            if dt in ("pom",):
                continue
            queue.append((dg, da, dv))
    return chosen


def materialize(chosen):
    os.makedirs(JARS, exist_ok=True)
    manifest = []
    for (g, a), v in sorted(chosen.items()):
        base = "%s/%s/%s/%s" % (g, a, v, a)
        aar = os.path.join(CACHE, pom_path(g, a, v, "aar"))
        jar = os.path.join(CACHE, pom_path(g, a, v, "jar"))
        got = None
        for repo in REPOS:
            if fetch(repo + "/" + pom_path(g, a, v, "aar"), aar):
                got = "aar"
                break
        if not got:
            for repo in REPOS:
                if fetch(repo + "/" + pom_path(g, a, v, "jar"), jar):
                    got = "jar"
                    break
        if not got:
            print("ARTIFACT MISSING %s:%s:%s" % (g, a, v))
            continue
        out = os.path.join(JARS, "%s-%s.jar" % (a, v))
        # multiplatform modules ship an empty metadata jar; the real classes are in -jvm
        def _empty_jar(pth):
            try:
                with zipfile.ZipFile(pth) as z:
                    return not any(n.endswith(".class") for n in z.namelist())
            except Exception:
                return True
        if got == "aar":
            with zipfile.ZipFile(aar) as z:
                names = z.namelist()
                if "classes.jar" in names:
                    with z.open("classes.jar") as src, open(out, "wb") as dst:
                        shutil.copyfileobj(src, dst)
                rtxt = None
                if "R.txt" in names:
                    rtxt = z.read("R.txt").decode("utf-8", "replace")
                    with open(os.path.join(JARS, "%s-%s.R.txt" % (a, v)), "w") as f:
                        f.write(rtxt)
                pkg = None
                if "AndroidManifest.xml" in names:
                    mf = z.read("AndroidManifest.xml").decode("utf-8", "replace")
                    m = re.search(r'package="([^"]+)"', mf)
                    pkg = m.group(1) if m else None
                manifest.append({"group": g, "artifact": a, "version": v,
                                 "type": "aar", "jar": os.path.basename(out) if os.path.exists(out) else None,
                                 "r_txt": "R.txt" in names, "package": pkg})
        else:
            shutil.copyfile(jar, out)
            if _empty_jar(out):
                alt = os.path.join(CACHE, pom_path(g, a + "-jvm", v, "jar"))
                for repo in REPOS:
                    if fetch(repo + "/" + pom_path(g, a + "-jvm", v, "jar"), alt):
                        shutil.copyfile(alt, out)
                        manifest.append({"group": g, "artifact": a + "-jvm", "version": v,
                                         "type": "jar", "jar": os.path.basename(out)})
                        break
                else:
                    manifest.append({"group": g, "artifact": a, "version": v, "type": "jar",
                                     "jar": os.path.basename(out), "note": "empty metadata jar"})
            else:
                manifest.append({"group": g, "artifact": a, "version": v, "type": "jar",
                                 "jar": os.path.basename(out)})
    with open(os.path.join(os.path.dirname(JARS), "deps.json"), "w") as f:
        json.dump(manifest, f, indent=1)
    print("modules: %d" % len(manifest))
    return manifest


if __name__ == "__main__":
    ch = resolve()
    print("resolved %d modules" % len(ch))
    materialize(ch)
