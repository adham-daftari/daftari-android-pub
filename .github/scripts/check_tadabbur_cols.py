#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس توازن العمودين في شاشة التدبر — من أرقام التطبيق نفسه، مش من العين.

٢١ ديسمبر ٢٠٢٦ — المستخدم: «بدل ما تسيب الجنب فاضي… يبقى تحت بعض الآخر»، وطلب
«فرق الطول بين العمودين بالبكسل، والطول الكلي للصفحة بالبكسل». الأرقام دي بقت
بتتطبع من `TadabburFragment.layoutColumns` (قياس Views فعلية بعد التخطيط):
`DAFTARI_TADABBUR_COLS before_left/right/diff after_left/right/diff page_h split`.

الحارس بيقرا آخر سطر، ويقبل التوزيع لو فرق العمودين ≤ **٥٪** من طول الصفحة.
(كان ١٥٪ وأنا رفعتها ٥ بقرار الوالد: الصفحة طويلة، و١٥٪ منها فراغ ميت كبير —
وده بالظبط اللي المستخدم بيشتكي منه. والفرق بالبكسل المطلق بيطلع في السطر كمان.)
كود الخروج: 0 = متوازن · 1 = فراغ ميت · 2 = مفيش سطر في اللوج (يعني القياس ما اشتغلش).
"""
import re
import sys

LIMIT_PCT = 5.0


def main(path):
    try:
        lines = [l for l in open(path, encoding='utf-8', errors='replace') if 'DAFTARI_TADABBUR_COLS' in l]
    except OSError:
        print('TADABBUR_COLS=NO_LOG (مش قادر أقرا %s)' % path)
        return 2
    if not lines:
        print('TADABBUR_COLS=NO_LOG (مفيش DAFTARI_TADABBUR_COLS — القياس ما اشتغلش)')
        return 2
    last = lines[-1]
    got = {}
    for k in ('before_left', 'before_right', 'before_diff', 'after_left', 'after_right',
              'after_diff', 'page_h'):
        m = re.search(k + r'=(-?\d+)', last)
        if not m:
            print('TADABBUR_COLS=BAD_PARSE (ناقص %s)' % k)
            return 1
        got[k] = int(m.group(1))
    page_h = max(got['page_h'], 1)
    pct = 100.0 * got['after_diff'] / page_h
    ok = pct <= LIMIT_PCT
    print('TADABBUR_COLS=%s after_diff_px=%d page_h_px=%d pct=%.1f%% limit=%.0f%% '
          'before_diff_px=%d before_page_h_px=%d after_left=%d after_right=%d'
          % ('OK' if ok else 'BAD', got['after_diff'], page_h, pct, LIMIT_PCT,
             got['before_diff'], max(got['before_left'], got['before_right']),
             got['after_left'], got['after_right']))
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1]))
