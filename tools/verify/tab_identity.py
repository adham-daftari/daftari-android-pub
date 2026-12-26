#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «التاب النشط هو تاب الشاشة» — بيقارن **الهوية**، مش اللون.

٢٤ ديسمبر ٢٠٢٦ — المراجع شاف ٣ من ٤ شاشات والتاب النشط فيها **شاشة تانية**: المكتبة
والتاب بيقول «السبحة»، والأذكار والتاب بيقول «الرئيسية». `TAB_ACTIVE` في
`tab_active_color.py` كان أخضر في الأربعة، لأنه بيقيس **لون** المربّع النشط (ذهبي؟)
مش **مين** النشط. حارس بيقيس اللون بيعدّي على تاب غلط لونه صح.

السبب في الكود: `openUnit` كان `if (t >= 0) paintTabs(t)`، و`tabFor` بترجع `-1` لأي
شاشة مش في جدولها — فتاب الشاشة اللي قبلها بيفضل منوّر.

**الجدول المتوقّع بيتقرا من الكود نفسه** (`MainActivity.tabFor` / `tabForLegacy`)،
مش مكتوب هنا بالإيد: أي شاشة جديدة لازم تسجّل تابها في الكود عشان تابها ينوّر،
والحارس بيقارن اللي الكود بيقوله باللي المستخدم شايفه. مفيش جدول تاني يتنسى.

  • الشاشة مسجّلة بتاب ن → الخانة المنوّرة لازم تكون بنفس الاسم.
  • الشاشة مش مسجّلة (ولا `else` سابها `-1`) → **مفيش خانة تنوّر**.

    python3 tools/verify/tab_identity.py DIR --kotlin app/src/main/java/com/daftari/app/MainActivity.kt
    python3 tools/verify/tab_identity.py --selftest
"""
import glob
import os
import re
import sys
import tempfile
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import tab_overlap  # noqa: E402 — نفس تعريف شريط التابات، تعريف واحد

TABS = tab_overlap.TABS


def load_map(kotlin_path):
    """اسم الصنف (بآخر جزء) → رقم التاب، من `tabFor`/`tabForLegacy` في الكود."""
    out = {}
    try:
        src = open(kotlin_path, encoding='utf-8').read()
    except Exception:
        return out
    # ٢٤ ديسمبر ٢٠٢٦ — **الفرع ممكن يكون على أكتر من سطر**: `is A,` ثم `is B -> 2`.
    # قراءة سطر سطر كانت بتضيّع أول اسم في كل فرع متعدّد الأسطر (DhikrDuaRoster اتقرا
    # «مش مسجّلة» وهو مسجّل). بنجمّع لحد ما نلاقي `->`.
    buf = ''
    lines = src.splitlines()
    for i, line in enumerate(lines):
        code = line.split('//')[0]
        if not code.strip():
            continue
        buf = (buf + ' ' + code).strip() if buf else code.strip()
        if '->' not in buf:
            continue
        left, _, right = buf.partition('->')
        buf = ''
        names = [n.split('.')[-1] for n in re.findall(r'\bis\s+([A-Za-z0-9_.]+)', left)]
        if not names:
            continue
        m = re.match(r'\s*(-?\d+)\s*$', right)
        if m:
            for name in names:
                out[name] = int(m.group(1))
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **الفرع ممكن يكون `when`**: `DoorFragment -> when (door) {`
        # والتاب بيتغيّر حسب الوسيط (`"quran" -> 2` … `else -> 1`). الحارس كان
        # بيقرا الباب «مش مسجّل» وبيحمرمه على تاب سليم. المجموعة كلها تتقرا.
        if right.strip().startswith('when'):
            vals = set()
            for nxt in lines[i + 1:i + 14]:
                c2 = nxt.split('//')[0].strip()
                if c2.startswith('}'):
                    break
                m2 = re.search(r'->\s*(-?\d+)\s*$', c2)
                if m2:
                    vals.add(int(m2.group(1)))
            if vals:
                for name in names:
                    out[name] = frozenset(vals)
    return out


def route_class_map(kotlin_path):
    """بادئة المسار → اسم الصنف، من `Routes.kt`.

    ٢٤ ديسمبر ٢٠٢٦ — **الحارس كان بيقارن اسم ملف اللقطة باسم الصنف.** اسم اللقطة
    `LibBook-aqida-tahawiyya` مش اسم صنف، فالحارس قال «مش مسجّلة» وطلب تاب مش منوّر —
    والكود **مسجّل** `BookReaderFragment -> 4` فعلًا. النتيجة: TAB_IDENTITY_WRONG
    على شاشة سليمة، وحارس بيصرخ على شغل صح بيتمسح بعد يومين.
    الحل: بادئة اسم اللقطة مسار، والمسار بيوصّل لصنف من `Routes.kt`.
    """
    out = {}
    try:
        src = open(kotlin_path, encoding='utf-8').read()
    except Exception:
        return out
    lines = [l.split('//')[0] for l in src.splitlines()]
    for i, code in enumerate(lines):
        # `startsWith("LibBook:") {` بيفتح بلوك والصنف في السطر اللي بعده، فبندوّر
        # في السطر نفسه وبعده بسطرين.
        m = re.search(r'id\.startsWith\("([A-Za-z0-9_]+):"\)', code)
        if m:
            key = m.group(1)
        else:
            m2 = re.search(r'id\s*==\s*"([A-Za-z0-9_]+)"', code)
            key = m2.group(1) if m2 else None
        if key is None:
            continue
        window = ' '.join(lines[i:i + 3])
        cls = re.search(r'([A-Za-z0-9_]+)\.(?:make|new|makeById|makeByNumber|first)\(', window)
        if cls:
            out[key] = cls.group(1)
    # ٢٦ ديسمبر ٢٠٢٦ — **مفاتيح `when (id)` المباشرة كانت مش مقروءة.** `Routes.kt` بيفتح
    # شاشات بـ`"KhatmaLockFragment" -> com.daftari.app.quran.KhatmaFragment()`، والحارس
    # ما كانش شايفها فحكم «مش مسجّلة» على لقطة `KhatmaLockFragment` وهي بتفتح
    # `KhatmaFragment` المسجّل تاب ١ (r618k شارد ٠: TAB_IDENTITY_WRONG shown=المصحف).
    for code in lines:
        for m in re.finditer(r'"([A-Za-z0-9_]+)"\s*->\s*(?:com\.[A-Za-z0-9_.]*\.)?([A-Za-z0-9_]+)\(\s*\)', code):
            out.setdefault(m.group(1), m.group(2))
    return out


def selected_tab(root):
    """اسم الخانة المنوّرة في شريط التابات، أو None لو مفيش ولا واحدة."""
    bar, _top = tab_overlap.tabbar(root)
    if bar is None:
        return None
    for n in bar.iter():
        if (n.get('selected') or '') != 'true':
            continue
        for c in n.iter():
            t = (c.get('text') or '').strip()
            if t in TABS:
                return t
    return None


def check_file(xml_path, tabmap, routes=None):
    """(اسم الشاشة، المتوقّع، اللي باين) — أو None لو الشجرة مش قابلة للقراءة."""
    name = os.path.basename(xml_path)[:-4]
    # ٢٥ ديسمبر ٢٠٢٦ — **اسم اللقطة من نوع `Class-<fqn>`**: الشاشات اللي بتتفتح بالكود
    # اسمها كده (`Class-com.daftari.app.ui.design.AstrolabePrayerPanel`)، والحارس كان
    # بيدوّر بالاسم الكامل في الجدول (مفاتيحه أسماء أصناف بس) فبيرجّع «مش مسجّلة»
    # على شاشة مسجّلة. الأربعة اللي طلعوا في جولة ٢٥ ديسمبر كانوا الحالة دي.
    if name.startswith('Class-'):
        name = name.split('.')[-1]
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return None
    actual = selected_tab(root)
    exp_n = tabmap.get(name)
    # ٢٥ ديسمبر ٢٠٢٦ — **اللقطة اللي ليها وسيط**: `MushafFragment-riwayah=susi`.
    # اسم الصنف هو الجزء اللي **قبل أول `-`**. من غير السطر ده الحارس بيدوّر بالاسم
    # الكامل فبيرجّع «مش مسجّلة» ويحمرّ على تاب سليم — مقيس في جولة `r618d`:
    # `MushafFragment-riwayah=susi/duri/shubah` expected=(مش مسجّلة) shown=المصحف،
    # والكود مسجّل `MushafFragment -> 1`. الحارس بيصرخ على شغل صح = بيتشال بعد يومين.
    if exp_n is None and '-' in name:
        exp_n = tabmap.get(name.split('-')[0])
    # اسم اللقطة مش اسم صنف: جرّب بادئة المسار (`LibBook` → `BookReaderFragment`).
    if exp_n is None and routes:
        prefix = name.split('-')[0].split('_')[0]
        cls = routes.get(prefix)
        if cls:
            exp_n = tabmap.get(cls)
    if exp_n is None:
        return (name, None, actual)
    allowed = {exp_n} if isinstance(exp_n, int) else set(exp_n)
    allowed = {TABS[n] for n in allowed if 0 <= n < len(TABS)}
    if not allowed:
        return (name, None, actual)
    return (name, allowed, actual)


def scan(d, tabmap, routes=None):
    out, blind, screens = [], [], 0
    for f in sorted(glob.glob(os.path.join(d, '*.xml'))):
        screens += 1
        r = check_file(f, tabmap, routes)
        if r is None:
            blind.append(os.path.basename(f)[:-4])
            continue
        name, exp, actual = r
        if exp is None:
            # شاشة مش مسجّلة: المفروض مفيش تاب منوّر (أو تاب الشاشة دي نفسها لو
            # الكود بيسجّلها تحت اسم تاني). أي تاب منوّر هنا = تاب شاشة تانية.
            if actual is not None:
                out.append((name, '(مش مسجّلة)', actual))
            continue
        if actual not in exp:
            out.append((name, '/'.join(sorted(exp)), actual if actual else '(مفيش)'))
    return screens, out, blind


def _tree(selected):
    cells = ''.join(
        '<node text="%s" bounds="[%d,2133][%d,2182]"%s/>'
        % (t, 1080 - (i + 1) * 216, 1080 - i * 216, ' selected="true"' if t == selected else '')
        for i, t in enumerate(reversed(TABS)))
    return ('<hierarchy><node bounds="[0,0][1080,2340]"><node text="عنوان" bounds="[40,100][1040,200]"/>'
            '<node bounds="[0,2040][1080,2340]" resource-id="com.daftari.app:id/mh_tabbar">%s</node>'
            '</node></hierarchy>' % cells)


def selftest():
    d = tempfile.mkdtemp()
    kot = os.path.join(d, 'MainActivity.kt')
    open(kot, 'w', encoding='utf-8').write(
        'fun tabForLegacy(f: Fragment): Int = when (f) {\n'
        '    is SabhaFragment -> 3\n'
        '    is com.daftari.app.quran.KhatmaFragment -> 1\n'
        '    is com.daftari.app.library.LibraryFragment -> 4\n'
        '    is DhikrDuaRoster, is DhikrLovedOnes -> 2\n'
        '    else -> -1\n}\n')
    tabmap = load_map(kot)
    # ٢٦ ديسمبر ٢٠٢٦ — خريطة المسارات: مفتاح `when (id)` مباشر (الحالة الحمرا في r618k).
    routes = os.path.join(d, 'Routes.kt')
    open(routes, 'w', encoding='utf-8').write(
        'fun open(id: String): Fragment? = when (id) {\n'
        '    "KhatmaLockFragment" -> com.daftari.app.quran.KhatmaFragment()\n'
        '    else -> null\n}\n')
    rmap = route_class_map(routes)
    if rmap.get('KhatmaLockFragment') != 'KhatmaFragment':
        print('TAB_IDENTITY_SELFTEST FAIL: route_class_map مش شايف مفتاح when(id) المباشر: %s' % rmap)
        return 1
    cases = [
        ('SabhaFragment', 'السبحة', True),      # مسجّلة ٣ والمنوّر السبحة = صح
        ('LibraryFragment', 'السبحة', False),   # مسجّلة ٤ والمنوّر السبحة = العيب اللي شفناه
        ('DhikrDuaRoster', 'الرئيسية', False),  # مسجّلة ٢ والمنوّر الرئيسية = العيب
        ('UnknownScreen', 'الرئيسية', False),   # مش مسجّلة وتاب منوّر = تاب شاشة تانية
        ('UnknownScreen', None, True),          # مش مسجّلة ومفيش تاب منوّر = صح
        # ٢٥ ديسمبر ٢٠٢٦ — لقطة ليها وسيط: `SabhaFragment-x=1` = شاشة مسجّلة ٣.
        # لازم تتقرا صح (تاب السبحة نضيف) وبرضه تمسك التاب الغلط.
        ('SabhaFragment-x=1', 'السبحة', True),
        ('SabhaFragment-x=1', 'الرئيسية', False),
        # ٢٦ ديسمبر ٢٠٢٦ — مفتاح `when (id)` مباشر في `Routes.kt`: `"KhatmaLockFragment" ->
        # com.daftari.app.quran.KhatmaFragment()`. لازم يتقرا، وإلا الحارس يحكم «مش مسجّلة».
        ('KhatmaLockFragment', 'المصحف', True),
    ]
    ok = True
    for name, selected, expect_clean in cases:
        open(os.path.join(d, name + '.xml'), 'w', encoding='utf-8').write(_tree(selected))
        r = check_file(os.path.join(d, name + '.xml'), tabmap, rmap)
        _n, exp, actual = r
        clean = (actual in exp) if exp is not None else (actual is None)
        if clean != expect_clean:
            print('TAB_IDENTITY_SELFTEST FAIL: %s selected=%s → exp=%s actual=%s (متوقع %s)'
                  % (name, selected, exp, actual, 'نضيف' if expect_clean else 'مخالفة'))
            ok = False
    print('TAB_IDENTITY_SELFTEST=%s (%d حالة: تاب صح · تاب شاشة تانية · شاشة مش مسجّلة)' %
          ('OK' if ok else 'FAIL', len(cases)))
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    d = argv[0] if argv and not argv[0].startswith('--') else '.'
    kot = 'app/src/main/java/com/daftari/app/MainActivity.kt'
    if '--kotlin' in argv:
        kot = argv[argv.index('--kotlin') + 1]
    tabmap = load_map(kot)
    routes = route_class_map('app/src/main/java/com/daftari/app/ui/doors/Routes.kt')
    screens, out, blind = scan(d, tabmap, routes)
    print('TAB_IDENTITY screens=%d mapped=%d violations=%d'
          % (screens, len(tabmap), len(out)))
    for name, exp, actual in out[:25]:
        print('  TAB_IDENTITY_WRONG %-26s expected=%-14s shown=%s' % (name, exp, actual))
    if blind:
        print('  TAB_IDENTITY_BLIND: %d شاشة بلا شجرة' % len(blind))
    gate = 'FAILED' if out else 'OK'
    print('TAB_IDENTITY_GATE=%s' % gate)
    return 1 if out else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
