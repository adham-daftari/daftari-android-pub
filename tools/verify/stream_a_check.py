#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص مسار A — ستاتيك، بلا جرادل ولا جهاز.

    python3 tools/verify/stream_a_check.py [--root .] [--json] [--selftest]

ليه الأداة دي: مسار A بيوصّل شاشات مكتوبة بالفعل، وسطوره في `STREAM_A_ROUTES.md`
لأن `Routes.kt` مش من حقه. من غير فحص، «الشاشة اتوصلت» بتبقى كلمة.

الفحوص لكل سطر في `tools/verify/stream_a_manifest.csv`:
  1. path    — الملف موجود تحت `app/src/main/java/`.
  2. class   — الملف بيعرّف `class <cls> : Fragment` بالاسم ده.
  3. view    — فيه `onCreateView` وبيرجّع View.
  4. route   — المعرّف مكتوب في `STREAM_A_ROUTES.md` بنفس الكلاس، ومش مستخدم قبل كده
               في `Routes.kt`، ومش مكرر في المانيفست.
  5. content — ٦ نصوص عربية مختلفة على الأقل، وصفر علامات مكان بديل.

`--selftest` بيبني شجرة مؤقتة فيها شاشة مكسورة عمدًا وشاشة سليمة، وبيتأكد إن الفحص
بيرجّع ١ على المكسورة و٠ على السليمة. فحص بيعدّي على شجرة مكسورة أسوأ من مفيش فحص.

خروج 0 = كل السطور عدّت · 1 = فيه فشل · 2 = المانيفست أو الشجرة مش موجودة.
"""
import argparse
import csv
import io
import json
import os
import re
import sys

SRC = 'app/src/main/java'
MANIFEST = 'tools/verify/stream_a_manifest.csv'
ROUTES_MD = 'STREAM_A_ROUTES.md'
ROUTES_KT = 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt'

PLACEHOLDERS = ['قريبًا', 'قريبا', 'تحت الإنشاء', 'TODO', 'TBD', 'PlaceholderFragment',
                'not available', 'coming soon']
ARABIC = re.compile(r'[\u0600-\u06FF]{3,}')


def read(p):
    with io.open(p, encoding='utf-8', errors='replace') as f:
        return f.read()


def arabic_literals(src):
    out = set()
    for m in re.finditer(r'"([^"\n]{3,200})"', src):
        if ARABIC.search(m.group(1)):
            out.add(m.group(1).strip())
    return out


def action_targets(root):
    """معرّفات الشاشات اللي أزرار حالة الفراغ بتفتحها في `ContentEngine.kt`."""
    p = os.path.join(root, 'app/src/main/java/com/daftari/app/build/pray/ContentEngine.kt')
    if not os.path.isfile(p):
        return []
    src = read(p)
    ids = re.findall(r'addAction\(\s*ctx\s*,\s*row\s*,\s*"[^"]*"\s*,\s*"([A-Za-z:_.0-9]+)"', src)
    ids += re.findall(r'openRoute\(\s*ctx\s*,\s*"([A-Za-z:_.0-9]+)"', src)
    return ids


def check_actions(root, existing_routes, manifest_ids):
    """زرار بيفتح مسار مش موجود أسوأ من مفيش زرار. كل هدف لازم يكون مسجّل."""
    errs = []
    for rid in action_targets(root):
        if rid in existing_routes or rid in manifest_ids:
            continue
        errs.append('action: حالة الفراغ بتفتح %s، ومش مسجّل لا في Routes.kt ولا في %s' % (rid, ROUTES_MD))
    return errs



def check_source_dot(root):
    """الدايرة «؟» ما تظهرش على نص بلا مصدر: أي نداء `SourceSheetScreen.dot(` لازم يكون
    مسبوق بفحص `hasSource(` في نفس الملف."""
    errs = []
    p = os.path.join(root, 'app/src/main/java/com/daftari/app/build/pray/ContentEngine.kt')
    if not os.path.isfile(p):
        return errs
    src = read(p)
    for m in re.finditer(r'SourceSheetScreen\.dot\(', src):
        window = src[max(0, m.start() - 700):m.start()]
        if 'hasSource(' not in window:
            errs.append('source-dot: الدايرة بتتضاف من غير فحص hasSource قبلها')
            break
    return errs


def _guards(cond):
    return any(k in cond for k in ('isEmpty()', 'isNotEmpty()', '== null', '!= null', 'isBlank()', 'size <'))


def check_empty_guard(root):
    """بطاقة «المحتوى محتاج مصدر» تظهر بس لو المحتوى فاضي فعلًا.

    `Content.empty(...)` بلا شرط معناها إن الشاشة بتقول «مفيش محتوى» وهي مليانة —
    نفس عيب الزرار اللي مش بيعمل حاجة، بس في الاتجاه التاني. الشرط المقبول أي
    `if` بيحيط بالنداء وبيقول فراغ: `isEmpty()` · `isNotEmpty()` · `== null` · `isBlank()`."""
    errs = []
    base = os.path.join(root, SRC)
    for dirpath, _, names in os.walk(base):
        for n in sorted(names):
            if not n.endswith('.kt'):
                continue
            fp = os.path.join(dirpath, n)
            text = read(fp)
            if 'Content.empty(' not in text:
                continue
            lines = text.split('\n')
            stack = []
            for i, l in enumerate(lines):
                stripped = l.strip()
                if stripped.startswith('}') and stack:
                    stack.pop()
                if re.search(r'\bif\s*\(', l):
                    stack.append(l)
                elif stripped.startswith('} else') or stripped.startswith('else'):
                    stack.append('else')
                if 'Content.empty(' in l:
                    ok = _guards(l) or any(_guards(c) for c in stack[-3:])
                    if not ok:
                        rel = os.path.relpath(fp, os.path.join(root, SRC))
                        errs.append('empty-guard: %s:%d بينادي Content.empty بلا فحص فراغ' % (rel, i + 1))
                # فتح/غلق بلوك على السطر نفسه
                if stripped.endswith('{') and not re.search(r'\bif\s*\(', l) and not stripped.startswith('} else'):
                    stack.append('block')
    return errs


def strip_comments(src):
    """يشيل التعليقات ويسيب النصوص. من غير كده، «TODO» في تعليق بيتحسب علامة مكان
    على الشاشة، واسم زرار مكتوب في تعليق بيتحسب نص واجهة."""
    out = []
    i, n = 0, len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ''
        if ch == '/' and nxt == '/':
            while i < n and src[i] != '\n':
                out.append(' '); i += 1
            continue
        if ch == '/' and nxt == '*':
            while i < n and not (src[i] == '*' and i + 1 < n and src[i + 1] == '/'):
                out.append('\n' if src[i] == '\n' else ' '); i += 1
            out.append('  '); i += 2
            continue
        if ch == '"':
            out.append(ch); i += 1
            while i < n and src[i] != '"':
                if src[i] == '\\' and i + 1 < n:
                    out.append(src[i]); out.append(src[i + 1]); i += 2; continue
                out.append(src[i]); i += 1
            if i < n: out.append('"'); i += 1
            continue
        out.append(ch); i += 1
    return ''.join(out)


def check_row(root, row, existing_routes, manifest_ids, routes_md):
    errs = []
    path = os.path.join(root, SRC, row['path'])
    if not os.path.isfile(path):
        return ['path: الملف مش موجود %s' % row['path']]
    src = strip_comments(read(path))

    # ملفات فيها أكتر من كلاس (SysBatch*): نفحص كلاس الصف بس، مش الملف كله —
    # وإلا كتابة في شاشة تانية في نفس الملف بتخلي شاشة بلا حفظ تعدّي.
    full = src
    cm = re.search(r'\bclass\s+%s\b' % re.escape(row['cls']), src)
    if cm:
        rest = src[cm.start():]
        nxt = re.search(r'\n(class|object)\s+\w+', rest[1:])
        src = rest[:nxt.start() + 1] if nxt else rest
        # كائنات مساعدة في نفس الملف: الشاشة بتنادي `SysBQuiet.set(...)` والمخزن جوه الكائن.
        for helper in set(re.findall(r'\b(SysB\w+|Itm\w+|S\d+\w*)\b', src)):
            hm = re.search(r'\bobject\s+%s\b' % re.escape(helper), full)
            if not hm:
                continue
            hrest = full[hm.start():]
            hn = re.search(r'\n(class|object)\s+\w+', hrest[1:])
            src += '\n' + (hrest[:hn.start() + 1] if hn else hrest)

    if not re.search(r'\bclass\s+%s\b[^\n]*:\s*(?:[A-Za-z0-9_.]*\.)?Fragment\b' % re.escape(row['cls']), src):
        errs.append('class: مفيش `class %s : Fragment`' % row['cls'])

    if 'onCreateView' not in src:
        errs.append('view: مفيش onCreateView')
    else:
        body = src[src.find('onCreateView'):]
        if not re.search(r'\breturn\b', body):
            errs.append('view: onCreateView مش بترجّع View')

    rid = row['route']
    # المسار إما اتدفع خلاص في `Routes.kt` (ونفس الكلاس)، أو لسه مستني في ملف المسارات.
    # «مستخدم في Routes.kt» مش خطأ لو بيشاور على نفس الكلاس — ده النجاح نفسه.
    if manifest_ids.count(rid) > 1:
        errs.append('route: المعرّف %s مكرر في المانيفست' % rid)
    if rid in existing_routes:
        if existing_routes[rid] != row['cls']:
            errs.append('route: %s في Routes.kt بيشاور على %s مش %s' % (rid, existing_routes[rid], row['cls']))
    elif not routes_md:
        errs.append('route: %s مش في Routes.kt و%s مش موجود' % (rid, ROUTES_MD))
    elif not re.search(r'^\|\s*`?%s`?\s*\|[^\n]*%s' % (re.escape(rid), re.escape(row['cls'])), routes_md, re.M):
        errs.append('route: %s مش في Routes.kt ولا مسجّل في %s بنفس الكلاس' % (rid, ROUTES_MD))

    # 7 · «بتحفظ» لازم تبقى حقيقة: قراءة من مخزن وكتابة فيه. زرار بيغيّر View بس مش شاشة.
    store_decl = (row.get('store') or '').strip()
    # ٢٤ ديسمبر ٢٠٢٦ — مخزن من نوع `Prefs` بخاصية، مش مفتاح خام: `prefs:<الخاصية>`.
    # الشاشة بتكتب خاصية `Prefs` (وده مخزن حقيقي: SharedPreferences "daftari")، والقارئ
    # ممكن يكون شاشة تانية — عشان كده بنطلب قراءة في نفس الملف، والمانيفست بيقول القارئ.
    if store_decl.startswith('prefs:'):
        field = store_decl.split(':', 1)[1].strip()
        WR = r'\.%s\s*=\s*[^=]' % re.escape(field)
        if 'Prefs(' not in src:
            errs.append('store: المانيفست بيقول بتحفظ في Prefs، والملف مش بيفتح Prefs')
        if not re.search(WR, src):
            errs.append('store: الخاصية «%s» مش بتتكتب في الملف' % field)
        if len(re.findall(r'\.%s\b' % re.escape(field), src)) < 2:
            errs.append('store: الخاصية «%s» مش بتتقرا في الملف' % field)
        hit = False
        for m in re.finditer(r'(?:setOnClickListener|B4\.button\(|SB\.action\(|S\.ask\(|S\.confirm\(|S\.seg\(|SA\.slider\(|SA\.chips\()', src):
            if re.search(WR, src[m.start():m.start() + 2500]):
                hit = True; break
        if not hit:
            errs.append('store: مفيش زرار بيكتب الخاصية «%s»' % field)
        store_decl = ''
    if store_decl:
        # الكتابة المقصودة: كتابة على المخزن نفسه، مش أي `.put(` على JSONObject عابر.
        # ٢٣ ديسمبر ٢٠٢٦ — الأنماط القديمة كانت بتفوّت `S.prefs(requireContext()).put`
        # (أقواس جوه أقواس) و`p.putInt(...)` (المستقبِل متغيّر). يعني شاشة بتحفظ فعلًا
        # كانت بتقع «مفيش كتابة». القاعدة: النمط يشوف كل أشكال الكتابة المستخدمة في الشجرة.
        WRITE = (r'(?:'
                 r'(?:S\.)?store\(.*?\)\.(?:update|add|remove|save|setRaw)\(|'
                 r'SA\.set(?:[ISB]|List)\(|'
                 r'S\.prefs\(.*?\)\.put|'
                 r'\bp\.put(?:Bool|Int|String|Long|Float|List|Set)?\(|'
                 r'SysB\w+\.(?:set|add|remove|restore|save|toggle)\(|'
                 r'\.bump\(\)|FastLog\.toggle\()')
        READ = r'\.(?:get|getInt|getB|getBool|getString|list|raw|days|today|week|donePages|i|s|b)\s*\('
        # مخزن متسند لمتغيّر: `val st = S.store(c, "k")` ثم `st.add(o)`.
        store_vars = re.findall(r'val\s+(\w+)\s*=\s*S?\.?store\(', src)
        for v in store_vars:
            WRITE = WRITE + r'|\b%s\.(?:update|add|remove|save)\(|\b%s\s*$' % (v, v)
        if not re.search(WRITE, src):
            errs.append('store: المانيفست بيقول بتحفظ، ومفيش أي كتابة في مخزن')
        # شاشة إدخال بتكتب لمخزن شاشة تانية: `reader:<الشاشة>` في عمود المصدر = القارئ بره.
        reader_elsewhere = (row.get('source') or '').startswith('reader:')
        if not re.search(READ, src) and not reader_elsewhere:
            errs.append('store: مفيش أي قراءة من مخزن')
        # «بتحفظ» معناها إن **ضغطة** بتكتب. موك-أب فيه أزرار ومفيش كتابة جواها هو العيب اللي بنمنعه.
        # نقاط التفاعل في الشجرة دي: setOnClickListener · B4.button · SB.action · S.ask · S.confirm.
        click_write = False
        # دوال بيكتب فيها المخزن — الضغطة بتناديها، والكتابة جواها مش جوه اللامدا.
        writer_fns = set()
        for fm in re.finditer(r'fun\s+(\w+)\s*\([^)]*\)[^{]*\{', src):
            body_start = fm.end()
            depth, i = 1, body_start
            while i < len(src) and depth:
                if src[i] == '{': depth += 1
                elif src[i] == '}': depth -= 1
                i += 1
            if re.search(WRITE, src[body_start:i]):
                writer_fns.add(fm.group(1))
        # منتقي ملفات: الكتابة جوه كولبك `registerForActivityResult`، والزرار بينادي `picker.launch`.
        for pm in re.finditer(r'val\s+(\w+)\s*=\s*registerForActivityResult\([^)]*\)[^{]*\{', src):
            b0 = pm.end(); depth, i = 1, b0
            while i < len(src) and depth:
                if src[i] == '{': depth += 1
                elif src[i] == '}': depth -= 1
                i += 1
            if re.search(WRITE, src[b0:i]):
                writer_fns.add(pm.group(1) + '.launch')
        pickers = re.findall(r'val\s+(\w+)\s*=\s*registerForActivityResult\(', src)
        for m in re.finditer(r'(?:setOnClickListener|B4\.button\(|SB\.action\(|S\.ask\(|S\.confirm\(|S\.seg\(|SA\.slider\(|SA\.chips\()', src):
            window = src[m.start():m.start() + 2500]
            if re.search(WRITE, window) or any((f + '(') in window for f in writer_fns):
                click_write = True
                break
            # منتقي ملفات: الزرار بيفتح المنتقي، والكتابة جوه كولبكه.
            if any((pk + '.launch(') in window for pk in pickers):
                click_write = True
                break
        if not click_write:
            errs.append('store: مفيش زرار بيكتب في المخزن (الكتابة مش جوه أي ضغطة)')
        # المفتاح المعلَن لازم يبان في الملف: «بتحفظ في X» لازم يكون X مكتوب فعلًا.
        mech, _, prefix = store_decl.partition(':')
        if mech and mech not in src:
            errs.append('store: الآلية المعلَنة «%s» مش مستخدمة في الملف' % mech)
        if prefix and prefix not in src:
            errs.append('store: بادئة المفاتيح «%s» مش موجودة في الملف' % prefix)

    # 8 · الشاشات اللي بتعرض محتوى: الأصل لازم يتقرا بالحارس، مش بـ`load`.
    # `load` بيعدّ المداخل المرفوضة محتوى، فالشاشة تفضل فاضية بلا بطاقة توضيح.
    asset = (row.get('content') or '').strip()
    if asset:
        if '"%s"' % asset not in src:
            errs.append('content: الشاشة مش بتقرا الأصل «%s»' % asset)
        elif not re.search(r'Content\.(?:visible|ofTag)\([^)]*"%s"' % re.escape(asset), src) \
                and not re.search(r'S2\.partial\([^)]*"%s"' % re.escape(asset), src):
            errs.append('content: الأصل «%s» بيتقرا بـload مش visible — الشاشة هتفضل فاضية بلا بطاقة' % asset)
        if re.search(r'Content\.load\([^)]*"%s"' % re.escape(asset), src):
            errs.append('content: الأصل «%s» بيتقرا بـContent.load كشرط عرض' % asset)

    # 9 · شاشات العرض: مصدر البيانات لازم يكون موجود في الشاشة نفسها.
    # (شاشة عرض مالهاش مخزن بطبيعتها؛ اللي بيتقاس إنها بتعرض من مصدر حقيقي، مش من فراغ.)
    origin = (row.get('source') or '').strip()
    if origin.startswith('reader:'):
        pass  # القارئ شاشة تانية — بيتحقق من سطرها هي.
    elif origin and origin not in full:
        errs.append('source: الشاشة مش بتستعمل مصدرها المعلَن «%s»' % origin)

    lits = arabic_literals(src)
    if len(lits) < 6:
        errs.append('content: %d نص عربي بس (المطلوب ٦)' % len(lits))
    for ph in PLACEHOLDERS:
        if ph in src:
            errs.append('content: فيه علامة مكان بديل «%s»' % ph)
    return errs


def run(root, quiet=False):
    manifest = os.path.join(root, MANIFEST)
    if not os.path.isfile(manifest):
        print('UNKNOWN: مش لاقي المانيفست %s' % manifest)
        return 2, []
    rows = list(csv.DictReader(io.open(manifest, encoding='utf-8')))
    if not rows:
        print('UNKNOWN: المانيفست فاضي')
        return 2, []
    existing = {}
    kt = os.path.join(root, ROUTES_KT)
    if os.path.isfile(kt):
        src = read(kt)
        oi = src.find('fun open(')
        for m in re.finditer(r'"([A-Za-z:_.0-9]+)"\s*->\s*(com\.daftari\.[A-Za-z0-9_.]+)', src[oi:]):
            parts = m.group(2).split('.')
            if parts[-1][:1].islower() and len(parts) > 1:
                parts = parts[:-1]
            existing[m.group(1)] = parts[-1]
    md_path = os.path.join(root, ROUTES_MD)
    routes_md = read(md_path) if os.path.isfile(md_path) else ''
    ids = [r['route'] for r in rows]
    out = []
    for r in rows:
        errs = check_row(root, r, existing, ids, routes_md)
        out.append({'item': r['item'], 'route': r['route'], 'cls': r['cls'], 'errors': errs})
    dot_errs = check_source_dot(root)
    if dot_errs:
        out.append({'item': 'SOURCE-DOT', 'route': '-', 'cls': 'Content.card', 'errors': dot_errs})
    guard_errs = check_empty_guard(root)
    if guard_errs:
        out.append({'item': 'EMPTY-GUARD', 'route': '-', 'cls': 'Content.empty', 'errors': guard_errs})
    act_errs = check_actions(root, existing, ids)
    if act_errs:
        out.append({'item': 'ACTIONS', 'route': '-', 'cls': 'Content.empty', 'errors': act_errs})
    fails = [o for o in out if o['errors']]
    if not quiet:
        print('root: %s · شاشات: %d · عدّت: %d · فشلت: %d' % (root, len(out), len(out) - len(fails), len(fails)))
        for o in fails:
            print('FAIL  %s · %s' % (o['item'], o['cls']))
            for e in o['errors']:
                print('        ' + e)
    return (0 if not fails else 1), out


def selftest():
    import tempfile
    import shutil
    tmp = tempfile.mkdtemp(prefix='streama-')
    try:
        os.makedirs(os.path.join(tmp, SRC, 'com/daftari/app/build/sys'))
        os.makedirs(os.path.join(tmp, 'tools/verify'))
        os.makedirs(os.path.join(tmp, os.path.dirname(ROUTES_KT)))
        broken = os.path.join(tmp, SRC, 'com/daftari/app/build/sys/Sys900.kt')
        io.open(broken, 'w', encoding='utf-8').write(
            'package com.daftari.app.build.sys\n'
            'import androidx.fragment.app.Fragment\n'
            'class Sys900 : Fragment() {\n'
            '    val t = "قريبًا"\n'
            '}\n')
        with io.open(os.path.join(tmp, MANIFEST), 'w', encoding='utf-8') as f:
            f.write('item,route,cls,path,label,where\nSYS-900,Sys900,Sys900,com/daftari/app/build/sys/Sys900.kt,شاشة,النظام\n')
        io.open(os.path.join(tmp, ROUTES_KT), 'w', encoding='utf-8').write('object Routes { fun open(id: String) = when (id) { } }')
        code_broken, _ = run(tmp, quiet=True)
        if code_broken != 1:
            print('SELFTEST FAIL: الشاشة المكسورة عدّت (كود %d)' % code_broken)
            return 1
        good = os.path.join(tmp, SRC, 'com/daftari/app/build/sys/Sys901.kt')
        io.open(good, 'w', encoding='utf-8').write(
            'package com.daftari.app.build.sys\n'
            'import android.view.View\n'
            'import androidx.fragment.app.Fragment\n'
            'class Sys901 : Fragment() {\n'
            '    override fun onCreateView(i: android.view.LayoutInflater, p: android.view.ViewGroup?, s: android.os.Bundle?): View {\n'
            '        val t = listOf("عنوان الشاشة", "الشرح الأول", "الشرح الثاني", "القيمة المحفوظة", "ملاحظة أخيرة", "تذييل الشاشة")\n'
            '        return View(requireContext())\n'
            '    }\n'
            '}\n')
        io.open(os.path.join(tmp, ROUTES_MD), 'w', encoding='utf-8').write(
            '| route | class |\n| --- | --- |\n| Sys901 | Sys901 |\n')
        with io.open(os.path.join(tmp, MANIFEST), 'w', encoding='utf-8') as f:
            f.write('item,route,cls,path,label,where\nSYS-901,Sys901,Sys901,com/daftari/app/build/sys/Sys901.kt,شاشة,النظام\n')
        # قاعدة EMPTY-GUARD لازم تفشل بنفسها: شاشة بتنده Content.empty بلا شرط.
        unguarded = os.path.join(tmp, SRC, 'com/daftari/app/build/pray')
        os.makedirs(unguarded)
        io.open(os.path.join(unguarded, 'X.kt'), 'w', encoding='utf-8').write(
            'package com.daftari.app.build.pray\n'
            'object X {\n'
            '    fun f(ctx: android.content.Context, col: android.widget.LinearLayout) {\n'
            '        Content.empty(ctx, col, "شيء", "asset")\n'
            '    }\n'
            '}\n')
        code_guard, res_guard = run(tmp, quiet=True)
        fired = [o for o in res_guard if o['item'] == 'EMPTY-GUARD']
        if not fired:
            print('SELFTEST FAIL: Content.empty بلا شرط عدّى بلا ما القاعدة تنطق')
            return 1
        os.remove(os.path.join(unguarded, 'X.kt'))
        code_ok, _ = run(tmp, quiet=True)
        if code_ok != 0:
            print('SELFTEST FAIL: الشاشة السليمة فشلت (كود %d)' % code_ok)
            _, res = run(tmp, quiet=True)
            print(res)
            return 1
        print('SELFTEST OK: المكسورة فشلت (1) والسليمة عدّت (0)')
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
    ap.add_argument('--json', action='store_true')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args()
    if a.selftest:
        return selftest()
    code, out = run(a.root)
    if a.json:
        print(json.dumps(out, ensure_ascii=False, indent=2))
    return code


if __name__ == '__main__':
    sys.exit(main())
