#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""قياس التسميع على تلاوة كاملة — إنذار غلط · سقط · توزيع.

٢٤ ديسمبر ٢٠٢٦ — كل أرقام التسميع كانت على ٣٢٣ كلمة من تسجيل واحد. المطلوب قياس
على مصحف كامل. ده الجزء اللي بيحوّل لوج الجهاز (`TASMEE_TEXT` + `POSITION`) لرقم.

الطريقة: بنقارن اللي المحرك سمعه بنص المصحف الحقيقي (`quran.db`) **كلمة بكلمة**
بمحاذاة (LCS على الكلمات بعد التطبيع: شيل التشكيل والهمزات وتوحيد الألف/الياء).
- **إنذار غلط** = كلمة في المصحف المحرك سمعها كلمة تانية أو ما سمعهاش.
- **سقط** = كلمة من المصحف مالهاش مقابل في اللي اتسمع (deletion).
- **زيادة** = كلمة في اللي اتسمع مالهاش أصل (insertion).

    python3 tools/verify/tasmee_score.py LOG --quran /tmp/quran.db
    python3 tools/verify/tasmee_score.py --selftest
"""
import os
import re
import sqlite3
import sys

DIAC = re.compile(r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')


def norm(w):
    w = DIAC.sub('', w)
    w = w.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
    w = w.replace('ى', 'ي').replace('ة', 'ه')
    w = re.sub(r'[^\u0621-\u064A]', '', w)
    return w


def align(a, b):
    """محاذاة كلمة بكلمة (Needleman-Wunsch) بترجّع (subs, dropped, extra).

    ٢٤ ديسمبر ٢٠٢٦ — القرار من الوالد: **تلات أرقام منفصلين، مش رقم مخلوط.**
    «كلمات غلط» = استبدال واحد بكلمة واحدة (مش ٢)، و«ساقطة» و«زايدة» لوحدهم.
    السبب: سقف المستخدم ١٠٠٪ على الساقط و٠٫٥٪ على الإنذار الغلط — خلطهم بيضخّم
    الرقم مرتين ويخلي التقرير مش مفهوم.
    """
    n, m = len(a), len(b)
    INF = 10 ** 9
    dp = [[INF] * (m + 1) for _ in range(n + 1)]
    for i in range(n + 1):
        dp[i][0] = i
    for j in range(m + 1):
        dp[0][j] = j
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            cost = 0 if a[i - 1] == b[j - 1] else 1
            dp[i][j] = min(dp[i - 1][j - 1] + cost, dp[i - 1][j] + 1, dp[i][j - 1] + 1)
    subs = dropped = extra = matched = 0
    hits = []
    i, j = n, m
    while i > 0 or j > 0:
        if i > 0 and j > 0:
            cost = 0 if a[i - 1] == b[j - 1] else 1
            if dp[i][j] == dp[i - 1][j - 1] + cost:
                if cost:
                    subs += 1
                else:
                    matched += 1
                    hits.append(i - 1)
                i -= 1
                j -= 1
                continue
        if i > 0 and dp[i][j] == dp[i - 1][j] + 1:
            dropped += 1
            i -= 1
        else:
            extra += 1
            j -= 1
    return subs, dropped, extra, matched, sorted(hits)


def score(expected_words, heard_words):
    exp = [norm(w) for w in expected_words]
    got = [norm(w) for w in heard_words]
    subs, dropped, extra, matched, hits = align(exp, got)
    return {
        'expected': len(exp), 'heard': len(got), 'matched': matched,
        'subs': subs, 'dropped': dropped, 'extra': extra,
        'wrong': subs + dropped + extra,
        'rate': (subs + dropped + extra) / float(len(exp)) if exp else 0.0,
        'hits': hits,
    }


def buckets(expected_words, hit_idx):
    """توزيع الأخطاء: كلمات قصيرة (≤٣ حروف) مقابل طويلة."""
    hit = set(hit_idx)
    short = long_ = short_bad = long_bad = 0
    for i, w in enumerate(expected_words):
        n = len(norm(w))
        if n <= 3:
            short += 1
            short_bad += 0 if i in hit else 1
        else:
            long_ += 1
            long_bad += 0 if i in hit else 1
    return {'short': short, 'short_bad': short_bad, 'long': long_, 'long_bad': long_bad}


def read_log(path):
    """{file: {'text': str, 'position': str}} من سطور اللوج."""
    out = {}
    cur = None
    for line in open(path, encoding='utf-8', errors='replace'):
        m = re.search(r'TASMEE_FILE name=(\S+)', line)
        if m:
            cur = m.group(1)
            out.setdefault(cur, {'text': '', 'position': ''})
            continue
        m = re.search(r'TASMEE_TEXT (.*)$', line)
        if m and cur:
            out[cur]['text'] = m.group(1).strip()
            continue
        m = re.search(r'POSITION (surah=\S+ from=\d+ to=\d+ ratio=[\d.]+)', line)
        if m and cur:
            out[cur]['position'] = m.group(1)
    return out


def expected_text(db, surah):
    con = sqlite3.connect(db)
    try:
        # سكيما قاعدة التطبيق: ayahs(sura, ayah, text, search)
        rows = con.execute('SELECT text FROM ayahs WHERE sura=? ORDER BY ayah', (surah,)).fetchall()
    except Exception:
        rows = con.execute('SELECT text FROM quran WHERE surah=? ORDER BY ayah', (surah,)).fetchall()
    finally:
        con.close()
    return ' '.join(r[0] for r in rows)


def main(argv):
    if '--selftest' in argv:
        exp = 'بسم الله الرحمن الرحيم'.split()
        got = 'بسم الله الرحمن'.split()
        s = score(exp, got)
        ok1 = s['expected'] == 4 and s['dropped'] == 1 and s['extra'] == 0
        exp2 = 'قل هو الله احد'.split()
        got2 = 'قل هو الله احد الله'.split()
        s2 = score(exp2, got2)
        ok2 = s2['dropped'] == 0 and s2['extra'] == 1
        # تشكيل وهمزات مايفرقوش
        s3 = score(['الرحمن'], ['الرَّحْمَن'])
        ok3 = s3['dropped'] == 0 and s3['extra'] == 0
        print('TASMEE_SCORE_SELFTEST=%s' % ('OK' if (ok1 and ok2 and ok3) else 'FAIL'))
        return 0 if (ok1 and ok2 and ok3) else 1
    if not argv:
        print('usage: tasmee_score.py LOG --quran DB')
        return 2
    log = argv[0]
    db = None
    if '--quran' in argv:
        db = argv[argv.index('--quran') + 1]
    files = read_log(log)
    tot_e = tot_w = tot_d = tot_x = 0
    per_surah = {}
    print('TASMEE_FILES n=%d' % len(files))
    for name in sorted(files):
        rec = files[name]
        if not rec['text']:
            print('  TASMEE_NO_TEXT %s' % name)
            continue
        heard = rec['text'].split()
        if db and rec['position']:
            m = re.search(r'surah=(\d+)', rec['position'])
            if m:
                exp = expected_text(db, int(m.group(1))).split()
                s = score(exp, heard)
                b = buckets(exp, s['hits'])
                tot_e += s['expected']
                tot_w += s['wrong']
                tot_d += s['dropped']
                tot_x += s['extra']
                # ملاحظة قراءة الرقم: الاستبدال بيتحسب **اتنين** (كلمة ساقطة + كلمة زايدة)،
                # فـ`wrong` مش عدد الكلمات الغلط — هو عدد الأخطاء. النسبة على عدد كلمات المصحف.
                # تلات أرقام منفصلين (قرار الوالد): استبدال = ١ · ساقط · زايد
                print('  TASMEE_SCORE %-14s surah=%s words=%d wrong=%d dropped=%d extra=%d rate=%.4f short_bad=%d/%d long_bad=%d/%d'
                      % (name, m.group(1), s['expected'], s['subs'], s['dropped'], s['extra'], s['rate'],
                         b['short_bad'], b['short'], b['long_bad'], b['long']))
                per_surah.setdefault(int(m.group(1)), [0, 0, 0, 0])
                agg = per_surah[int(m.group(1))]
                agg[0] += s['expected']; agg[1] += s['subs']; agg[2] += s['dropped']; agg[3] += s['extra']
                continue
        print('  TASMEE_SCORE %-14s heard=%d (مفيش موضع أو قاعدة — مش مقيس)' % (name, len(heard)))
    if tot_e:
        print('TASMEE_TOTAL words=%d subs=%d dropped=%d extra=%d rate=%.4f (%.2f%% لكل كلمة)'
              % (tot_e, tot_w - tot_d - tot_x, tot_d, tot_x, tot_w / float(tot_e), 100.0 * tot_w / tot_e))
    if per_surah:
        print('TASMEE_PER_SURAH (السور اللي فيها أخطاء، مرتبة بالنسبة):')
        rows = [(sid, a) for sid, a in per_surah.items() if a[1] + a[2] + a[3] > 0]
        rows.sort(key=lambda kv: -(kv[1][1] + kv[1][2] + kv[1][3]) / float(kv[1][0] or 1))
        for sid, a in rows:
            print('  SURAH %3d words=%4d wrong=%3d dropped=%3d extra=%3d rate=%.2f%%'
                  % (sid, a[0], a[1], a[2], a[3], 100.0 * (a[1] + a[2] + a[3]) / float(a[0] or 1)))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
