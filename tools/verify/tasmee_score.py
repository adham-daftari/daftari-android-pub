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


def lcs(a, b):
    """أطول تتابع مشترك — DP كامل + تتبّع خلفي (النسخة الأولى كانت بتغلط في التتبّع)."""
    n, m = len(a), len(b)
    if n == 0 or m == 0:
        return []
    dp = [[0] * (m + 1) for _ in range(n + 1)]
    for i in range(1, n + 1):
        ai = a[i - 1]
        row, prev = dp[i], dp[i - 1]
        for j in range(1, m + 1):
            row[j] = prev[j - 1] + 1 if ai == b[j - 1] else (prev[j] if prev[j] >= row[j - 1] else row[j - 1])
    pairs = []
    i, j = n, m
    while i > 0 and j > 0:
        if a[i - 1] == b[j - 1]:
            pairs.append((i - 1, j - 1))
            i -= 1
            j -= 1
        elif dp[i - 1][j] >= dp[i][j - 1]:
            i -= 1
        else:
            j -= 1
    pairs.reverse()
    return pairs


def score(expected_words, heard_words):
    exp = [norm(w) for w in expected_words]
    got = [norm(w) for w in heard_words]
    pairs = lcs(exp, got)
    matched = len(pairs)
    dropped = len(exp) - matched          # كلمات المصحف اللي مالهاش مقابل
    extra = len(got) - matched            # كلمات اتسمعت ومالهاش أصل
    return {
        'expected': len(exp), 'heard': len(got), 'matched': matched,
        'dropped': dropped, 'extra': extra,
        'wrong': dropped + extra,
        'rate': (dropped + extra) / float(len(exp)) if exp else 0.0,
        'pairs': pairs, 'exp': exp, 'got': got,
    }


def buckets(expected_words, pairs):
    """توزيع الأخطاء: كلمات قصيرة (≤٣ حروف) مقابل طويلة."""
    hit = set(i for i, _ in pairs)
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
    tot_e = tot_w = 0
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
                b = buckets(exp, s['pairs'])
                tot_e += s['expected']
                tot_w += s['wrong']
                # ملاحظة قراءة الرقم: الاستبدال بيتحسب **اتنين** (كلمة ساقطة + كلمة زايدة)،
                # فـ`wrong` مش عدد الكلمات الغلط — هو عدد الأخطاء. النسبة على عدد كلمات المصحف.
                print('  TASMEE_SCORE %-14s exp=%d heard=%d dropped=%d extra=%d wrong=%d rate=%.4f short_bad=%d/%d long_bad=%d/%d'
                      % (name, s['expected'], s['heard'], s['dropped'], s['extra'], s['wrong'], s['rate'],
                         b['short_bad'], b['short'], b['long_bad'], b['long']))
                continue
        print('  TASMEE_SCORE %-14s heard=%d (مفيش موضع أو قاعدة — مش مقيس)' % (name, len(heard)))
    if tot_e:
        print('TASMEE_TOTAL words=%d wrong=%d rate=%.4f (%.2f%% لكل كلمة)'
              % (tot_e, tot_w, tot_w / float(tot_e), 100.0 * tot_w / tot_e))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
