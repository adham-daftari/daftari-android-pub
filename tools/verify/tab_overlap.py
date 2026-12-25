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

# ٢٤ ديسمبر ٢٠٢٦ — **«مش متغطّي» ≠ «مقروء».** زر «تصفير عدّاد اليوم» في السبحة حدّه
# السفلي ٢٠٤٣ وشريط التابات بيبدأ ٢٠٤٤ — يعني هندسياً **مش تحته**، فالحارس قال أخضر
# والزر باين مقطوع في اللقطة. السبب: الهوامش السفلية للزر (حدّه وظلّه وحشوته) كلها
# جوه الشريط، والنص لازق في آخر بكسل. فالقاعدة بقت: آخر عنصر لازم يسيب **هامش**
# قبل الشريط، مش بس ما يتغطّاش. ١٢px = ٤dp على ٣x.
MIN_GAP = 12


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


def median_text_height(root, bar=None):
    """الارتفاع الوسيط لعناصر النص في الشاشة — المرجع اللي بيحكم على «مقطوع ولا لازق».

    **من غير التاب بار:** عناوين التابات صناديقها عالية (٢٨٠px في القياس) وبترفع الوسيط
    فيبقى كل سطر عادي «مقطوع». المرجع لازم يكون من محتوى الشاشة نفسه.
    """
    inside = set()
    if bar is not None:
        stack = [bar]
        while stack:
            n = stack.pop()
            inside.add(n)
            stack.extend(list(n))
    hs = []
    for n in root.iter():
        if n in inside:
            continue
        t = (n.get('text') or '').strip()
        if not t:
            continue
        b = _bounds(n)
        if not b:
            continue
        h = b[3] - b[1]
        if h > 0:
            hs.append(h)
    if not hs:
        return 0
    hs.sort()
    return hs[len(hs) // 2]


def _clipped(b, label, med):
    """٢٥ ديسمبر ٢٠٢٦ — **لازق ≠ مقطوع.** عنصر بينتهي عند حدّ الشريط وارتفاعه معقول
    (نص طويل بيتقصّ عند حدّ الـviewport) مش عيب. عنصر ارتفاعه **أقل بكتير** من سطر عادي
    في نفس الشاشة = صندوقه أقصر من حبره = مقطوع، حتى لو حدّه على الحدّ بالظبط.
    اتقاس على `Sys102`: «مسجد» ٢٨px و«خلفية كحلية…» ٢٥px والصف العادي في نفس الجدول ٦١px.
    """
    if label == '<بلا نص>' or not med:
        return False
    return (b[3] - b[1]) < 0.6 * med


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
    flush = []
    med = median_text_height(root, bar)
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
    # ٢٤ ديسمبر ٢٠٢٦ — **الأوراق اللي مالهاش نص كانت مش متغطّية بالحارس.** زر/كارت
    # حدّه تحت الشريط ومكتوب جواه نص حدّه فوقه = العنصر مقطوع والحارس أخضر. بنفحص
    # كل ورقة (عقدة مالهاش أطفال) بره الشريط: تغطية، أو لزوق في أقل من MIN_GAP.
    rb = _bounds(root) or (0, 0, 1080, 2340)
    screen_w = max(1, rb[2] - rb[0])
    for n in root.iter():
        if len(list(n)):
            continue
        b = _bounds(n)
        if not b:
            continue
        if b[2] - b[0] >= 0.95 * screen_w and b[3] - b[1] >= 0.5 * (rb[3] - rb[1]):
            continue  # حاوية/ScrollView، مش عنصر
        c = n
        inside_bar = False
        while c is not None:
            if c is bar:
                inside_bar = True
                break
            c = pm.get(c)
        if inside_bar:
            continue
        label = (n.get('text') or '').strip()[:34] or '<بلا نص>'
        if b[3] > top:
            # تحت الشريط فعلًا: بكسلات من المحتوى متغطّية. ده العيب.
            hits.append((label, b[1], b[3], top))
        elif b[3] > top - MIN_GAP and _clipped(b, label, med) and not _viewport_cut(root, b):
            # ٢٥ ديسمبر ٢٠٢٦ — صندوق أقصر من حبره: ده **قطع** مش لزوق. `Sys102` كان
            # بيعدّي هنا و«مسجد» مقطوع ٤٦٪ من سطره.
            hits.append((label, b[1], b[3], top))
        elif b[3] > top - MIN_GAP:
            # ٢٥ ديسمبر ٢٠٢٦ — **لازق ≠ متغطّي.** أي شاشة محتواها أطول من المساحة بتتقصّ عند
            # حدّ الـviewport، وحدّ الـviewport هو حدّ الشريط بالظبط، فآخر عنصر ظاهر بينتهي عند
            # `top` بالظبط — في كل شاشة قابلة للتمرير، وده مش عيب. جولة `sharh4` طلّعت ٦
            # «مخالفة» كلهم `..2043 bar_top=2043`: صفر بكسل متغطّي. فالحالتين اتفصلوا:
            # المتغطّي بيفشل، واللازق بيتقال ويتعدّ ولا بيفشّلش.
            flush.append((label, b[1], b[3], top))
    # شيل التكرار (نص اتلقى مرتين: مرة كنص ومرة كورقة)
    seen, uniq = set(), []
    for h in hits:
        if h not in seen:
            seen.add(h)
            uniq.append(h)
    fseen, funiq = set(), []
    for h in flush:
        if h not in fseen:
            fseen.add(h)
            funiq.append(h)
    return uniq, funiq


def tight_bottom(root, bottom):
    """آخر عنصر لازق في التاب بار؟ (لحارس التباين: العنصر ده مش مرئي كامل)."""
    bar, top = tabbar(root)
    if top is None:
        return False
    return bottom > top - MIN_GAP


def _viewport_cut(root, b):
    """العنصر مقصوص عند **حدّ الـviewport** لشاشة بتتمرّر — مش عيب.

    ٢٥ ديسمبر ٢٠٢٦ — المقيس على `sharh7`: «6768 سجل» في `BooksAll` صندوقه [2026..2049]
    و`ScrollView` فوقه `scrollable=true` وحدّه السفلي 2049 بالظبط. و«التحزيب: تجزئة…»
    في `Sys438` [2040..2049] ونفس الحدّ. الاتنين **آخر صف ظاهر في قايمة بتتمرّر** —
    بيتقصّ عند حدّ الشاشة وبيظهر كامل بالسكرول، مش مضغوط في حاوية ولا متغطّي بالشريط.
    القاعدة: صندوق أقصر من حبره **بس** لما يكون حدّه عند حدّ حاوية قابلة للتمرير ⇒
    ده قطع viewport، يتقال في `flush` ويعدّي. وأي قطع تاني (حاوية مضغوطة) يفضل عيب.
    """
    if not b:
        return False
    pm = {c: p for p in root.iter() for c in p}
    target = None
    for n in root.iter():
        if _bounds(n) == tuple(b):
            target = n
            break
    if target is None:
        return False
    # ٢٥ ديسمبر ٢٠٢٦ — **القاعدة اتضيّقت.** كانت: «فيه حاوية قابلة للتمرير وحدّها السفلي
    # = حدّ العنصر ⇒ قطع viewport». ده عدّى `Sys102` تالت جولة والعنصر مضغوط: النص ٦١px
    # جوّه صف ارتفاعه **ثابت** ٦١px، فالعنصر اتقصّ بحدّ أبوه مش بحدّ السكرول. الفرق اللي
    # المستخدم بيشوفه: اللي بيتقطع بحدّ السكرول بيتشاف كامل بالسكرول؛ اللي بيتضغط جوّه أب
    # بارتفاع ثابت **مش بيتشاف أبدًا**.
    # القاعدة الجديدة (قرار الوالد): القطع يعدّي بس لو الأب قابل للتمرير **و**كل حاجة بين
    # العنصر والحاوية مش بتحدد ارتفاع ثابت (wrap_content/match_parent بس).
    FIXED = re.compile(r'^-?\d+(\.\d+)?(dip|dp|px|sp)$')
    chain = []
    c = pm.get(target)
    scroller = None
    while c is not None:
        if (c.get('scrollable') or '').lower() == 'true':
            cb = _bounds(c)
            if cb and abs(cb[3] - b[3]) <= 4:
                scroller = c
                break
        chain.append(c)
        c = pm.get(c)
    if scroller is None:
        return False
    for a in chain:
        h = (a.get('layout_height') or '').strip()
        if FIXED.match(h):
            # أب بارتفاع ثابت بين العنصر والسكرول ⇒ العنصر مضغوط، مش مقصوص بالـviewport.
            return False
    return True


def is_clipped(root, b, label=''):
    """العنصر مقطوع (صندوقه أقصر من حبره) ولا لازق بس؟ — بيستخدمه حارس التباين."""
    bar, top = tabbar(root)
    if top is None or not b:
        return False
    if _viewport_cut(root, b):
        return False
    return b[3] > top - MIN_GAP and _clipped(b, label, median_text_height(root, bar))


def scan(d):
    out, blind, screens, flu = [], [], 0, []
    for f in sorted(glob.glob(os.path.join(d, '*.xml'))):
        screens += 1
        h = scan_file(f)
        if h is None:
            blind.append(os.path.basename(f)[:-4])
            continue
        hits, flush = h
        for t, y1, y2, top in hits:
            out.append((os.path.basename(f)[:-4], t, y1, y2, top))
        for t, y1, y2, top in flush:
            flu.append((os.path.basename(f)[:-4], t, y1, y2, top))
    return screens, out, blind, flu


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
        # ٢٤ ديسمبر ٢٠٢٦ — حالتين جديدتين للقاعدة الجديدة: **لازق** (تحت الشريط بـ٥px
        # وليه هامش ٠) و**ورقة بلا نص** (زر حدّه تحت الشريط ومكتوب جواه نص فوقه).
        # من غيرهم القاعدة الجديدة ما اتجرّبتش على العيب اللي اتعملت عشانه.
        bar = ('<node bounds="[0,2040][1080,2340]" resource-id="com.daftari.app:id/mh_tabbar">'
               '<node text="الرئيسية" bounds="[0,2050][200,2330]"/><node text="المصحف" bounds="[216,2050][416,2330]"/>'
               '<node text="الأذكار" bounds="[432,2050][632,2330]"/><node text="السبحة" bounds="[648,2050][848,2330]"/>'
               '<node text="المزيد" bounds="[864,2050][1064,2330]"/></node>')
        open(os.path.join(d, 'Tight.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][1080,2340]">'
            '<node text="زر لازق" bounds="[40,1900][1040,2035]" resource-id=""/>' + bar +
            '</node></hierarchy>')
        open(os.path.join(d, 'Bare.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][1080,2340]">'
            '<node text="مكتوب" bounds="[40,1800][1040,1850]" resource-id=""/>'
            '<node bounds="[40,1900][1040,2050]" resource-id="btn"/><node text="داخله" bounds="[60,1900][300,1940]"/>' + bar +
            '</node></hierarchy>')
        s, out, blind, flu = scan(d)
        got = sorted(set(o[0] for o in out))
        got_flush = sorted(set(o[0] for o in flu))
        # «لازق» بقى تقرير مش فشل: الشاشة اللي آخر عنصر فيها بينتهي عند حدّ الشريط بالظبط
        # بتتقال في `TAB_OVERLAP_FLUSH` وبتعدّي. «تغطية» و«ورقة بلا نص» هما الفشل.
        ok = got == ['Bad', 'Bare'] and got_flush == ['Tight']
        print('TAB_OVERLAP_SELFTEST=%s (٤ شاشات: تغطية · نضيفة · لازق · ورقة بلا نص — '
              'فشل %s · لازق %s)' % ('OK' if ok else 'FAIL',
                                    ','.join(got) or 'مفيش', ','.join(got_flush) or 'مفيش'))
        return 0 if ok else 1
    d = argv[0] if argv and not argv[0].startswith('--') else '.'
    enforce = '--enforce' in argv
    screens, out, blind, flu = scan(d)
    print('TAB_OVERLAP screens=%d measured=%d blind=%d violations=%d flush=%d'
          % (screens, screens - len(blind), len(blind), len(out), len(flu)))
    for s, t, y1, y2, top in out[:25]:
        print('  TAB_OVERLAP_UNDER_BAR %-26s %-34s node_y=%d..%d bar_top=%d' % (s, t, y1, y2, top))
    for s, t, y1, y2, top in flu[:25]:
        print('  TAB_OVERLAP_FLUSH %-26s %-34s node_y=%d..%d bar_top=%d' % (s, t, y1, y2, top))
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
