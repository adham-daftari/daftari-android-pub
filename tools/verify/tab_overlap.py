#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «مفيش عقدة تحت التاب بار».

٢٤ ديسمبر ٢٠٢٦ — `MoslayHomeFragment` (أول شاشة بيشوفها المستخدم) ظهر فيها كارت
الصلاة مقطوع بخط مستقيم عند حدّ التاب بار، و`LAYOUT_CLIP_RISK=0` في نفس الجولة.
حارس القصّ بيقيس تجاوز الأب في الـXML، ومش بيشوف **تغطية التاب بار**.

القياس هنا من شجرة الواجهة نفسها (مفيش رن زيادة):
  • التاب بار = العقدة اللي فيها أسماء التابات الخمسة، وخدنا أعلى حدّ ليها.
  • أي عقدة **نص** (مش جوه التاب بار) حدّها السفلي تحت أعلى حدّ التاب بار = مخالفة.

مش بيمسك الشاشات اللي شجرتها ما اتسحبتش (`DUMP_FAIL`) — دي تفضل «مفيش دليل».

    python3 tools/verify/tab_overlap.py DIR [--enforce]
    python3 tools/verify/tab_overlap.py --selftest
"""
import glob
import os
import re
import sys
import tempfile
import xml.etree.ElementTree as ET

TABS = ('الرئيسية', 'المصحف', 'الأذكار', 'السبحة', 'المزيد')


def _bounds(n):
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', n.get('bounds') or '')
    return tuple(map(int, m.groups())) if m else None


def _parent_map(root):
    return {c: p for p in root.iter() for c in list(p)}


def tabbar(root):
    """(العقدة، أعلى حدّ) لشريط التابات — أو (None, None).

    ٢٤ ديسمبر ٢٠٢٦ — التعرّف بالنص وحده غلط: `B4ToolsSettingsLive` فيها صفوف اسمها
    «الإشعارات» و«المزيد»، فالحارس خد صف في القايمة وسمّاه تاب بار. الشرط بقى:
    الخمسة أسماء كلهم موجودين **في آخر الشاشة** (y1 > ٧٥٪ من الارتفاع)، والتاب بار =
    أعمق جدّ مشترك بينهم.
    """
    rb = _bounds(root) or (0, 0, 0, 2340)
    height = max(1, rb[3] - rb[1])
    found = {}
    for n in root.iter():
        t = (n.get('text') or '').strip()
        b = _bounds(n)
        if t in TABS and b and b[1] > rb[1] + 0.75 * height:
            found.setdefault(t, n)
    if len(found) < 5:
        return None, None
    pm = _parent_map(root)
    chains = []
    for n in found.values():
        c, path = n, []
        while c is not None:
            path.append(c)
            c = pm.get(c)
        chains.append(path)
    common = None
    for node in chains[0]:
        if all(node in ch for ch in chains[1:]):
            common = node
            break
    if common is None or common is root:
        # الأسماء مش جوه حاوية واحدة — التاب بار = أقل حدّ علوي بينهم
        ys = [_bounds(n)[1] for n in found.values() if _bounds(n)]
        return common, (min(ys) if ys else None)
    b = _bounds(common)
    return common, (b[1] if b else None)


def scan_file(xml_path):
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return None
    bar, top = tabbar(root)
    if bar is None or top is None:
        return None
    pm = _parent_map(root)
    hits = []
    for n in root.iter():
        t = (n.get('text') or '').strip()
        if not t:
            continue
        c = n
        inside_bar = False
        while c is not None:
            if c is bar:
                inside_bar = True
                break
            c = pm.get(c)
        if inside_bar:
            continue
        b = _bounds(n)
        if b and b[3] > top:
            hits.append((t[:34], b[1], b[3], top))
    return hits


def scan(d):
    out, blind, screens = [], [], 0
    for f in sorted(glob.glob(os.path.join(d, '*.xml'))):
        screens += 1
        h = scan_file(f)
        if h is None:
            blind.append(os.path.basename(f)[:-4])
            continue
        for t, y1, y2, top in h:
            out.append((os.path.basename(f)[:-4], t, y1, y2, top))
    return screens, out, blind


def main(argv):
    if '--selftest' in argv:
        d = tempfile.mkdtemp()
        open(os.path.join(d, 'Bad.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][1080,2340]">'
            '<node text="كارت" bounds="[40,1900][1040,2100]" resource-id=""/>'
            '<node bounds="[0,2040][1080,2340]" resource-id="com.daftari.app:id/mh_tabbar"><node text="الرئيسية" bounds="[0,2050][200,2330]"/><node text="المصحف" bounds="[216,2050][416,2330]"/><node text="الأذكار" bounds="[432,2050][632,2330]"/><node text="السبحة" bounds="[648,2050][848,2330]"/><node text="المزيد" bounds="[864,2050][1064,2330]"/></node>'
            '</node></hierarchy>')
        open(os.path.join(d, 'Good.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][1080,2340]">'
            '<node text="كارت" bounds="[40,1900][1040,2000]" resource-id=""/>'
            '<node bounds="[0,2040][1080,2340]" resource-id="com.daftari.app:id/mh_tabbar"><node text="الرئيسية" bounds="[0,2050][200,2330]"/><node text="المصحف" bounds="[216,2050][416,2330]"/><node text="الأذكار" bounds="[432,2050][632,2330]"/><node text="السبحة" bounds="[648,2050][848,2330]"/><node text="المزيد" bounds="[864,2050][1064,2330]"/></node>'
            '</node></hierarchy>')
        s, out, blind = scan(d)
        ok = len(out) == 1 and out[0][0] == 'Bad'
        print('TAB_OVERLAP_SELFTEST=%s (شاشتين: واحدة مخالفة وواحدة نضيفة، اتلقّى %d)'
              % ('OK' if ok else 'FAIL', len(out)))
        return 0 if ok else 1
    d = argv[0] if argv and not argv[0].startswith('--') else '.'
    enforce = '--enforce' in argv
    screens, out, blind = scan(d)
    print('TAB_OVERLAP screens=%d measured=%d blind=%d violations=%d'
          % (screens, screens - len(blind), len(blind), len(out)))
    for s, t, y1, y2, top in out[:25]:
        print('  TAB_OVERLAP_UNDER_BAR %-26s %-34s node_y=%d..%d bar_top=%d' % (s, t, y1, y2, top))
    if blind:
        print('  TAB_OVERLAP_BLIND: %d شاشة بلا شجرة (مفيش دليل): %s'
              % (len(blind), ' '.join(blind[:6])))
    if enforce and out:
        print('TAB_OVERLAP_GATE=FAILED')
        return 1
    print('TAB_OVERLAP_GATE=%s' % ('FAILED' if out else 'OK'))
    return 1 if out else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
