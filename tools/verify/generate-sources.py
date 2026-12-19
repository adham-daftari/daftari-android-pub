#!/usr/bin/env python3
"""Generate, without gradle/aapt2:
   - R.java for the app namespace (from app/src/main/res)
   - R.java for every library that ships an R.txt (AGP non-transitive R)
   - BuildConfig.java (values from app/build.gradle)
   - ViewBinding classes for every layout (buildFeatures viewBinding = true)

Usage: generate-sources.py <tree-root> <out-dir>
"""
import os, re, sys, json, zipfile
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
TREE = sys.argv[1]
OUT = sys.argv[2]
HERE = os.path.dirname(os.path.abspath(__file__))
JARS = os.path.join(HERE, "jars")

RES = os.path.join(TREE, "app/src/main/res")
NAMESPACE = "com.daftari.app"
VERSION_CODE = 155
VERSION_NAME = "3.65.0"

VALUE_TAGS = {
    "string": "string", "color": "color", "dimen": "dimen", "style": "style",
    "bool": "bool", "integer": "integer", "fraction": "fraction",
    "string-array": "array", "integer-array": "array", "array": "array",
    "plurals": "plurals", "attr": "attr", "drawable": "drawable", "id": "id",
}
DIR_TYPES = {"anim", "animator", "color", "drawable", "font", "interpolator", "layout",
             "menu", "mipmap", "navigation", "raw", "transition", "xml"}


def android_classes():
    jar = None
    for f in os.listdir(JARS):
        pass
    for cand in [os.path.join(HERE, "platform", "android-all-13-robolectric-9030017.jar"),
                 os.path.join(HERE, "dl", "android-all-13-robolectric-9030017.jar")]:
        if os.path.exists(cand):
            jar = cand
    names = set()
    if jar:
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if n.endswith(".class") and "$" not in n:
                    names.add(n[:-6].replace("/", "."))
    return names


ANDROID_CLASSES = android_classes()
SIMPLE_TAG_PKGS = ["android.widget", "android.view", "android.webkit", "android.app",
                   "android.opengl", "android.animation"]


def view_type(tag):
    if tag == "View":
        return "android.view.View"
    if "." in tag:
        return tag
    for pkg in SIMPLE_TAG_PKGS:
        if pkg + "." + tag in ANDROID_CLASSES:
            return pkg + "." + tag
    if tag == "view":
        return "android.view.View"
    return "android.view.View"


# ---------------------------------------------------------------- app R.java
def collect_resources():
    """type -> set(names)"""
    res = {}
    if not os.path.isdir(RES):
        raise SystemExit("no res dir: " + RES)
    for d in sorted(os.listdir(RES)):
        p = os.path.join(RES, d)
        if not os.path.isdir(p):
            continue
        base = d.split("-")[0]
        if base == "values":
            for f in sorted(os.listdir(p)):
                if not f.endswith(".xml"):
                    continue
                try:
                    root = ET.parse(os.path.join(p, f)).getroot()
                except ET.ParseError as e:
                    print("  WARN xml parse %s: %s" % (f, e))
                    continue
                for el in root:
                    tag = el.tag
                    name = el.get("name")
                    if tag == "item":
                        t = el.get("type")
                        if t in ("string", "color", "dimen", "drawable", "integer",
                                 "bool", "fraction", "id", "style", "plurals", "array"):
                            res.setdefault(t, set()).add(name)
                        continue
                    if tag == "declare-styleable":
                        attrs = []
                        for a in el.findall("attr"):
                            an = a.get("name")
                            if an:
                                res.setdefault("attr", set()).add(an)
                                attrs.append(an)
                        res.setdefault("styleable", set()).add(name)
                        for an in attrs:
                            res.setdefault("styleable", set()).add("%s_%s" % (name, an))
                        continue
                    t = VALUE_TAGS.get(tag)
                    if not t or not name:
                        continue
                    res.setdefault(t, set()).add(name)
                    if tag == "plurals":
                        pass
                    if tag == "style":
                        res.setdefault("style", set()).add(name)
        elif base in DIR_TYPES:
            for f in sorted(os.listdir(p)):
                fp = os.path.join(p, f)
                if os.path.isfile(fp) and f.endswith(".xml"):
                    try:
                        txt = open(fp, encoding="utf-8", errors="replace").read()
                    except OSError:
                        continue
                    for m in re.finditer(r'@\+id/([A-Za-z0-9_.]+)', txt):
                        res.setdefault("id", set()).add(m.group(1))
            for f in sorted(os.listdir(p)):
                if os.path.isfile(os.path.join(p, f)):
                    res.setdefault(base, set()).add(os.path.splitext(f)[0])
    return res


def field(name):
    """aapt2 sanitizes resource names for the R field: dots and other separators become '_'."""
    out = []
    for ch in name:
        out.append(ch if (ch.isalnum() or ch == "_") else "_")
    n = "".join(out)
    if n[:1].isdigit():
        n = "_" + n
    return n


def write_app_r(resources, path):
    types = sorted(resources)
    lines = ["// generated by generate-sources.py: aapt2-equivalent symbol table (compile gate only)",
             "package %s" % NAMESPACE, "", "object R {"]
    for ti, t in enumerate(types):
        lines.append("    object %s {" % t)
        for i, name in enumerate(sorted(set(field(n) for n in resources[t]))):
            lines.append("        const val %s: Int = 0x7f%02x%04x" % (name, 1 + ti, i + 1))
        lines.append("    }")
    lines.append("}")
    path = path[:-5] + ".kt"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w").write("\n".join(lines) + "\n")
    return types


def write_build_config(path):
    src = """// generated by generate-sources.py from app/build.gradle (compile gate only)
package %s

object BuildConfig {
    const val DEBUG: Boolean = true
    const val APPLICATION_ID: String = "%s"
    const val BUILD_TYPE: String = "debug"
    const val FLAVOR: String = ""
    const val VERSION_CODE: Int = %d
    const val VERSION_NAME: String = "%s"
    const val OAUTH_CLIENT_ID: String = ""
}
""" % (NAMESPACE, NAMESPACE, VERSION_CODE, VERSION_NAME)
    path = path[:-5] + ".kt"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w").write(src)


# ------------------------------------------------------------ library R.java
def library_rs():
    deps = {}
    dj = os.path.join(HERE, "deps.json")
    if os.path.exists(dj):
        for m in json.load(open(dj)):
            if m.get("r_txt") and m.get("package"):
                deps["%s-%s.R.txt" % (m["artifact"], m["version"])] = m["package"]
    made = []
    for f in sorted(os.listdir(JARS)):
        if not f.endswith(".R.txt"):
            continue
        pkg = deps.get(f)
        if not pkg:
            continue
        entries = {}
        for line in open(os.path.join(JARS, f), encoding="utf-8", errors="replace"):
            line = line.strip()
            if not line:
                continue
            m = re.match(r"^(int|int\[\])\s+(\w+)\s+(\S+)\s+(\S+)", line)
            if not m:
                continue
            t, name, _val = m.group(2), m.group(3), m.group(4)
            entries.setdefault(t, []).append(name)
        types = sorted(entries)
        lines = ["// generated from the library AAR's R.txt (compile gate only)", "package %s" % pkg, "", "object R {"]
        for ti, t in enumerate(types):
            lines.append("    object %s {" % t)
            for i, name in enumerate(sorted(set(field(n) for n in entries[t]))):
                lines.append("        const val %s: Int = 0x7f%02x%04x" % (name, 1 + ti, i + 1))
            lines.append("    }")
        lines.append("}")
        p = os.path.join(OUT, "libR", pkg.replace(".", "/"), "R.kt")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w").write("\n".join(lines) + "\n")
        made.append(pkg)
    return made


# --------------------------------------------------------------- viewbinding
def binding_class(layout):
    parts = layout.split("_")
    return "".join(p[:1].upper() + p[1:] for p in parts if p) + "Binding"


def collect_ids(el, out, include_root=False):
    if include_root:
        _id = el.get(ANDROID + "id")
        if _id and _id.startswith("@+id/"):
            out.append((_id[5:], el))
    for child in el:
        if not isinstance(child.tag, str):
            continue
        _id = child.get(ANDROID + "id")
        if _id and _id.startswith("@+id/"):
            out.append((_id[5:], child))
        collect_ids(child, out)


def gen_binding(path):
    root = ET.parse(path).getroot()
    name = os.path.splitext(os.path.basename(path))[0]
    cls = binding_class(name)
    is_merge = root.tag == "merge"
    root_type = "android.view.View" if is_merge else view_type(root.tag)
    ids = []
    # AGP viewBinding also emits a field for the root when the root carries an android:id
    collect_ids(root, ids, include_root=True)
    seen = {}
    for fid, el in ids:
        t = view_type(el.tag)
        if el.tag == "fragment":
            t = el.get(ANDROID + "name") or el.get("class") or "android.view.View"
        if el.tag == "view":
            t = el.get("class") or "android.view.View"
        if fid in seen:
            continue
        seen[fid] = t
    L = []
    L.append("// generated by generate-sources.py: viewBinding equivalent (compile gate only, never run)")
    L.append("package com.daftari.app.databinding")
    L.append("")
    L.append("import android.view.LayoutInflater")
    L.append("import android.view.View")
    L.append("import android.view.ViewGroup")
    L.append("")
    L.append("class %s private constructor(%s) {" % (cls, ("private val rootView: " + root_type) if not is_merge else "@Suppress(\"UNUSED_PARAMETER\") rootView: Any?"))
    L.append("    val root: %s get() = %s" % ("View" if is_merge else root_type, "null!!" if is_merge else "rootView"))
    for fid, t in seen.items():
        L.append("    val %s: %s = rootView.findViewById(0)!!" % (fid, t))
    L.append("")
    L.append("    companion object {")
    if not is_merge:
        L.append("        @JvmStatic fun inflate(inflater: LayoutInflater): %s = %s(inflater.inflate(0, null) as %s)" % (cls, cls, root_type))
        L.append("        @JvmStatic fun inflate(inflater: LayoutInflater, parent: ViewGroup?, attach: Boolean): %s = %s(inflater.inflate(0, parent, attach) as %s)" % (cls, cls, root_type))
        L.append("        @JvmStatic fun bind(view: View): %s = %s(view as %s)" % (cls, cls, root_type))
    else:
        L.append("        @JvmStatic fun inflate(inflater: LayoutInflater): %s = %s(null)" % (cls, cls))
        L.append("        @JvmStatic fun inflate(inflater: LayoutInflater, parent: ViewGroup?, attach: Boolean): %s = %s(null)" % (cls, cls))
    L.append("    }")
    L.append("}")
    p = os.path.join(OUT, "databinding", cls + ".kt")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w").write("\n".join(L) + "\n")
    return cls, len(seen)


def main():
    os.makedirs(OUT, exist_ok=True)
    res = collect_resources()
    types = write_app_r(res, os.path.join(OUT, "appR", NAMESPACE.replace(".", "/"), "R.java"))
    print("app R: %d types, %d symbols" % (len(types), sum(len(v) for v in res.values())))
    for t in types:
        print("   %-10s %d" % (t, len(res[t])))
    write_build_config(os.path.join(OUT, "buildconfig", NAMESPACE.replace(".", "/"), "BuildConfig.java"))
    libs = library_rs()
    print("library R classes: %d (%s)" % (len(libs), ", ".join(sorted(set(libs))[:8]) + ("..." if len(set(libs)) > 8 else "")))
    lay = os.path.join(RES, "layout")
    n = 0
    if os.path.isdir(lay):
        for f in sorted(os.listdir(lay)):
            if f.endswith(".xml"):
                cls, nid = gen_binding(os.path.join(lay, f))
                n += 1
    print("viewbinding classes: %d" % n)


if __name__ == "__main__":
    main()
