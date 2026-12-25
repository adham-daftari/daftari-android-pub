#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""تجربة: «أسوأ خلفية تحت الحبر» بدل راية NON_UNIFORM.

بتشتغل على اللقطات الموجودة، ومش بتلمس الحارس. لكل عنصر رفع راية NON_UNIFORM:
  ١) بنجيب صناديق البكسل بنفس منطق `measure` (حشو داخلي صغير).
  ٢) الحبر = الخانة اللونية الأبعد عن اللون الأغلب (بشرط تغطية ≥ INK_MIN_SHARE).
  ٣) الخلفية الأسوأ = الخانة غير-الحبر اللي تباينها مع الحبر أقل، بشرط تغطية ≥ 1%.
  ٤) النسبة النهائية = تباين الحبر مع الخلفية الأسوأ.
"""
import os
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, '/workspace/repo/tools/verify')
import text_contrast as TC  # noqa: E402


def worst_bg_ratio(img, b):
    w = b[2] - b[0]
    h = b[3] - b[1]
    if w < 8 or h < 8:
        return None, None, None
    iw = min(10, max(2, w // 24))
    ih = min(6, max(2, h // 8))
    if w - 2 * iw >= 8 and h - 2 * ih >= 8:
        b = (b[0] + iw, b[1] + ih, b[2] - iw, b[3] - ih)
    counts = {}
    total = 0
    if getattr(img, 'im', None) is None:
        return None, None, None
    for cnt, c in (img.im.crop((b[0], b[1], b[2], b[3])).getcolors(maxcolors=1 << 20) or []):
        k = (c[0] // 8, c[1] // 8, c[2] // 8)
        if k not in counts:
            counts[k] = [0, [0, 0, 0], [255, 255, 255], [0, 0, 0]]
        counts[k][0] += cnt
        counts[k][1][0] += c[0] * cnt
        counts[k][1][1] += c[1] * cnt
        counts[k][1][2] += c[2] * cnt
        for ci in range(3):
            if c[ci] < counts[k][2][ci]:
                counts[k][2][ci] = c[ci]
            if c[ci] > counts[k][3][ci]:
                counts[k][3][ci] = c[ci]
        total += cnt
    if total < 64:
        return None, None, None
    items = sorted(counts.values(), key=lambda v: -v[0])
    dom = tuple(v // items[0][0] for v in items[0][1])
    # الحبر: الأبعد عن اللون الأغلب بتغطية كافية
    ink = None
    best_d = -1
    for cnt, s, lo, hi in items[1:]:
        if cnt / float(total) < TC.INK_MIN_SHARE:
            continue
        c = tuple(lo)  # نواة الحبر: أغمق/أنقى بكسل في الخانة
        d = sum(abs(c[i] - dom[i]) for i in range(3))
        if d > best_d:
            best_d, ink = d, c
    if ink is None:
        return None, None, None
    # الخلفية الأسوأ: أقل تباين مع الحبر، بتغطية ≥1%، ومش نفس الحبر
    # ٢٥ ديسمبر ٢٠٢٦ — **الخلفية لازم تبقى سطح مش نص تاني.** أول تشغيل اختار
    # (84,91,104) — لون نص رمادي جوّه نفس الصندوق — كـ«أسوأ خلفية» وطلع ٢٫٧٦ كاذب.
    # السطح بيغطي أغلب الصندوق؛ النص التاني شرايح رفيعة. الحد ١٥٪.
    worst = None
    for cnt, s, lo, hi in items:
        share = cnt / float(total)
        if share < 0.15:
            continue
        c = tuple(v // cnt for v in s)
        if sum(abs(c[i] - ink[i]) for i in range(3)) < 20:
            continue
        r = TC.ratio(ink, c)
        if worst is None or r < worst[0]:
            worst = (r, c, share)
    if worst is None:
        return None, ink, dom
    return worst, ink, dom


def run(xml_path, png_path):
    root = ET.parse(xml_path).getroot()
    img = TC.Pixels(png_path)
    if img.px is None:
        print('  !! مفيش صورة %s' % png_path)
        return []
    rows = []
    for n in root.iter():
        if (n.get('package') or '') not in ('', 'com.daftari.app'):
            continue
        t = (n.get('text') or '').strip()
        if not t:
            continue
        b = TC._bounds(n)
        if not b:
            continue
        if TC.tab_overlap.tight_bottom(root, b[3]) and not TC.tab_overlap.is_clipped(root, b, t):
            continue
        if TC.tab_overlap._viewport_cut(root, b):
            continue
        m = TC.measure(img, b)
        if m != TC.NONUNIFORM:
            continue
        worst, ink, dom = worst_bg_ratio(img, b)
        rows.append((t[:38], b, worst, ink, dom))
    return rows


def main():
    base = '/tmp/sharh10'
    targets = []
    for d in sorted(os.listdir(base)):
        p = os.path.join(base, d)
        if not os.path.isdir(p):
            continue
        for f in sorted(os.listdir(p)):
            if f.endswith('.xml') and os.path.exists(os.path.join(p, f[:-4] + '.png')):
                targets.append((f[:-4], os.path.join(p, f), os.path.join(p, f[:-4] + '.png')))
    total = 0
    fail = 0
    for name, x, png in targets:
        rows = run(x, png)
        if not rows:
            continue
        print('== %s: %d عنصر NON_UNIFORM' % (name, len(rows)))
        for t, b, worst, ink, dom in rows:
            total += 1
            if worst is None:
                print('   ?  %-38s مفيش خلفية أسوأ محددة' % t)
                continue
            r, c, share = worst
            need = TC.MIN_RATIO_LARGE if (b[3] - b[1]) >= TC.LARGE_PX else TC.MIN_RATIO
            ok = r >= need
            if not ok:
                fail += 1
            print('   %s %-38s ratio=%.2f (حد %.1f) ink=%s أسوأ bg=%s %.0f%%'
                  % ('OK ' if ok else 'LOW', t, r, need, ink, c, 100 * share))
    print('\nإجمالي NON_UNIFORM مقيس: %d · فشل بأسوأ خلفية: %d' % (total, fail))


if __name__ == '__main__':
    main()
