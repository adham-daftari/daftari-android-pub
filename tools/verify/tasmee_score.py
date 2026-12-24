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
import difflib
import os
import re
import sqlite3
import sys

DIAC = re.compile(r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')


def norm(w):
    """تطبيع الحروف للمقارنة.

    ٢٤ ديسمبر ٢٠٢٦ — التطبيع الأول كان ناقص، والقياس على رن 51540668499 ورّم فرق كبير
    مش كله من المحرك: المحرك بيكتب «ءحد» والمصحف «أَحَد»، و«كفونءحد» مقابل «كُفُوًا أَحَد».
    كل صور الهمزة بقت ألف واحدة، والتطويل بيتشال، والحرف المكرّر المتزحلق بيتلمّ
    (المحرك توكناته حرفية فبيطلع «لل» و«سس») — على **الطرفين** بنفس القاعدة.
    """
    # ٢٤ ديسمبر ٢٠٢٦ — الألف الخنجرية (U+0670) حرف علة في الرسم مش تشكيل:
    # «أَعْطَيْنَٰكَ» = اعطيناك. لو اتحذفت، المحرك اللي بيكتب الألف كاملة بيبان غلط.
    w = w.replace('\u0670', 'ا')
    w = DIAC.sub('', w)
    for a, b in (('أ', 'ا'), ('إ', 'ا'), ('آ', 'ا'), ('ٱ', 'ا'), ('ء', 'ا'),
                 ('ؤ', 'ا'), ('ئ', 'ا'), ('ى', 'ي'), ('ة', 'ه')):
        w = w.replace(a, b)
    w = re.sub(r'[^\u0621-\u064A]', '', w)
    w = re.sub(r'(.)\1+', r'\1', w)
    # ٢٤ ديسمبر ٢٠٢٦ — الألف/الياء في آخر الكلمة (ألف الإطلاق) مش بتتلفظ:
    # «ءَامَنُوا» ← امنو · «إِنَّا» ← ان. بتتشال من الطرفين.
    w = re.sub(r'[اى]+$', '', w)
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



def _chars_with_owner(words):
    """حروف المصحف بلا مسافات + مالك كل حرف (رقم كلمته)."""
    chars, owner = [], []
    for wi, w in enumerate(words):
        for ch in norm(w):
            chars.append(ch)
            owner.append(wi)
    return ''.join(chars), owner


def project_words(expected_words, heard_text):
    """**حدود الكلمات بتتسحب من المصحف على اللي اتسمع.**

    ٢٤ ديسمبر ٢٠٢٦ — المحرك بتاعنا توكناته **حرفية**: `res/raw/tasmee_tokens.txt` مفيهوش
    علامة بداية كلمة (`▁` صفر مرة)، فالنص بيطلع ملزوق: «بِسمِللَااهِررَحمَاان». أول جولة
    قياس (رن 51540668499) طلّعت `dropped=187` من ١٨٨ كلمة لسورة الجمعة — وده مش غلط
    المحرك، ده **أداة القياس** كانت بتقسم على مسافات مش موجودة.

    الحل: محاذاة حرف بحرف مع نص المصحف، وكل كلمة مصحف بتاخد الحروف اللي قابلتها.
    - كلمة مالهاش حروف = **ساقطة**
    - كلمة ليها حروف مش زي كلمتها = **غلط** (استبدال/تشويه)
    - حروف مسمعة مش بتاعة أي كلمة = **زيادة**

    بيرجّع (heard_words, extra_runs).
    """
    exp_chars, owner = _chars_with_owner(expected_words)
    got = norm(heard_text)
    got = re.sub(r'\s+', '', got)
    if not exp_chars or not got:
        return [''] * len(expected_words), 0
    sm = difflib.SequenceMatcher(None, exp_chars, got, autojunk=False)
    seg = [''] * len(expected_words)
    extra_runs = 0
    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag == 'equal':
            for k in range(i2 - i1):
                seg[owner[i1 + k]] += got[j1 + k]
        elif tag in ('replace', 'insert') and j2 > j1:
            # حروف مسمعة مالهاش أصل: بتتحسب على الكلمة اللي جنبها (فتطلع «غلط»)
            # إلا لو مفيش كلمة جنبها خالص، فدي زيادة حقيقية.
            near = None
            if i1 < len(owner):
                near = owner[i1]
            elif i1 > 0:
                near = owner[i1 - 1]
            if near is None:
                extra_runs += 1
            else:
                seg[near] += got[j1:j2]
    return seg, extra_runs


def score(expected_words, heard_words):
    exp = [core(w) for w in expected_words]
    got = [core(w) for w in heard_words]
    subs, dropped, extra, matched, hits = align(exp, got)
    exp_sk = [skel(w) for w in expected_words]
    got_sk = [skel(w) for w in heard_words]
    sk_bad = sum(1 for a, b in zip(exp_sk, got_sk) if a != b) + abs(len(exp_sk) - len(got_sk))
    # الوزن المرجّح: كلمة اتعلّمت غلط لو مسافة التعديل المرجّحة > ٠
    w_bad = 0
    w_hist = {}
    for a, b in zip(expected_words, heard_words):
        d = wdist(core(a), core(b))
        w_hist[min(d, 3)] = w_hist.get(min(d, 3), 0) + 1
        if d > 0:
            w_bad += 1
    w_bad += abs(len(expected_words) - len(heard_words))
    return {
        'wrong_w': w_bad,
        'w_hist': w_hist,
        'skel_bad': sk_bad,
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
    # ٢٤ ديسمبر ٢٠٢٦ — **علامات الوقف مش كلمات.** نص المصحف فيه `ۚ ۖ ۞` كتوكنات
    # مستقلة بين الكلمات، وكانت بتتحسب كلمات «ساقطة» (١١ كلمة في سورة الجمعة لوحدها).
    # الكلمة = اللي فيها حرف عربي بعد التطبيع.
    words = [w for w in ' '.join(r[0] for r in rows).split() if norm(w)]
    return ' '.join(words)


BASMALA = ['بسم', 'الله', 'الرحمن', 'الرحيم']


def strip_basmala(surah, exp, heard):
    """البسملة بتتشال من **الطرفين** (قرار الوالد ٢٤ ديسمبر ٢٠٢٦).

    في مصحفنا البسملة جوّه الآية الأولى بـ`ٱ` وشدة وتشكيل؛ المحرك بيكتبها «بسم الله
    الرحمن الرحيم» عادي. لو شيلناها من طرف واحد بس، الحروف بتتحوّل «ساقطة» أو «زايدة»
    على الفاضي. فبتتشال من المصحف ومن اللي اتسمع، والفاتحة والتوبة مستثنيين.
    """
    if surah in (1, 9) or len(exp) < 4 or len(heard) < 4:
        return exp, heard
    # في مصحفنا البسملة جوّه الآية الأولى لكل سورة ما عدا الفاتحة والتوبة — فالتعرف
    # عليها من أول كلمة كفاية، ومقارنة الأربع كلمات بالحرف بتفشل مع الألف الخنجرية
    # («ٱلرَّحْمَٰنِ» بتطلع «الرحمان» مش «الرحمن»).
    if norm(exp[0]).startswith('بسم'):
        return exp[4:], heard[4:]
    return exp, heard



# ٢٤ ديسمبر ٢٠٢٦ — **طبقة تانية: بادئات الكلمة** (قرار الوالد).
# المحرك بيسقط أداة التعريف وحروف العطف/الجر من أول الكلمة — عُرف كتابي مش خطأ تلاوة:
# ٱلصَّمَدُ ← صمد · وَلِرَبِّكَ ← ربك · يُولَدْ ← يلد. مقارنة الكلمة بالحرف بتعلّمها «غلط»
# وهي صح. فالطرفين بيتقارنوا بعد شيل البادئة من الأول.
PREFIXES = ('وال', 'فال', 'بال', 'كال', 'لال', 'ولل', 'فلل', 'لل', 'ال',
            'و', 'ف', 'ب', 'ك', 'ل')


def core(w):
    """الكلمة بعد التشكيل والهمزات **وبادئتها** — نفس القاعدة على الطرفين."""
    w = norm(w)
    changed = True
    while changed:
        changed = False
        for p in PREFIXES:
            if w.startswith(p) and len(w) - len(p) >= 2:
                w = w[len(p):]
                changed = True
                break
    return w


SKEL_DROP = 'اوين'


def skel(w):
    """هيكل الحروف: الكلمة بلا حروف المد (ا و ي) وبلا نون طرفية.

    ٢٤ ديسمبر ٢٠٢٦ — المحرك بيسقط حروف المد جوه الكلمة: «فِى» ← ف · «قُدُّوس» ← قدس ·
    «عَزِيز» ← عز · «رَسُولًا» ← رسل. الكلمة مسموعة صح والحرف الطويل مش مكتوب.
    المقياس ده بيقيس **هل الكلمة اتسمعت** مش **هل رسمها مطابق**.
    """
    return re.sub(r'[' + SKEL_DROP + ']', '', core(w))



LONG_VOWELS = 'اوي'


def wdist(a, b):
    """مسافة تعديل **مرجّحة**: حذف/إدخال حرف مد (ا · و · ي) بتكلفة صفر.

    ٢٤ ديسمبر ٢٠٢٦ — تعريف الوالد: **هوية الكلمة بحروفها الساكنة.** المحرك بيسقط
    حروف المد بانتظام (فِى ← ف · قُدُّوس ← قدس · عَزِيز ← عز · رَسُولًا ← رسل · يَتْلُوا ← يتل)،
    والمد بيتحكم بالزمن مش بالحرف — وده شغل طبقة التجويد لوحدها. فالكلمة بتتحسب
    «اتسمعت» لو وصلنا لها بحذف/إدخال حروف مد مجانًا. أي حرف ساكن مختلف = خطأ كلمة.
    """
    n, m = len(a), len(b)
    prev = [0] * (m + 1)
    for j in range(1, m + 1):
        prev[j] = prev[j - 1] + (0 if b[j - 1] in LONG_VOWELS else 1)
    for i in range(1, n + 1):
        cur = [prev[0] + (0 if a[i - 1] in LONG_VOWELS else 1)] + [0] * m
        for j in range(1, m + 1):
            ca, cb = a[i - 1], b[j - 1]
            del_c = prev[j] + (0 if ca in LONG_VOWELS else 1)
            ins_c = cur[j - 1] + (0 if cb in LONG_VOWELS else 1)
            sub_c = prev[j - 1] + (0 if ca == cb else 1)
            cur[j] = min(del_c, ins_c, sub_c)
        prev = cur
    return prev[m]



def coverage(expected_words, heard_text):
    """**محاذاة قسرية على النص المعروف** — تغطية كل كلمة من اللي اتسمع.

    ٢٤ ديسمبر ٢٠٢٦ — ده المسار اللي طلبه الوالد بدل التحويل الحر: إحنا عارفين الآية،
    فالسؤال مش «إيه اللي اتقال» بل «الكلمة رقم ك في الآية اتقالت ولا لأ». بنحاذي حروف
    الآية مع الحروف المسمعة، وكل كلمة بتاخد نسبة حروفها اللي اتقابلت. الكلمة **الساقطة**
    هي اللي تغطيتها منخفضة — وده الرقم اللي المستخدم عايزه (١٠٠٪ على الساقط).

    بيرجّع list of (word, matched, total, ratio).
    """
    exp_chars, owner = _chars_with_owner(expected_words)
    got = re.sub(r'\s+', '', norm(heard_text))
    matched = [0] * len(expected_words)
    total = [0] * len(expected_words)
    for wi in owner:
        total[wi] += 1
    if exp_chars and got:
        sm = difflib.SequenceMatcher(None, exp_chars, got, autojunk=False)
        for tag, i1, i2, j1, j2 in sm.get_opcodes():
            if tag == 'equal':
                for k in range(i2 - i1):
                    matched[owner[i1 + k]] += 1
    out = []
    for wi, w in enumerate(expected_words):
        t = total[wi]
        out.append((w, matched[wi], t, (matched[wi] / float(t)) if t else 0.0))
    return out


def cer(expected_words, heard_words):
    """نسبة خطأ الحروف على النص المطبَّع (CER) — المقياس القياسي للـASR."""
    import difflib as _dl
    e = ''.join(norm(w) for w in expected_words)
    g = ''.join(norm(w) for w in heard_words)
    if not e:
        return 0.0, 0, 0
    sm = _dl.SequenceMatcher(None, e, g, autojunk=False)
    bad = 0
    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag != 'equal':
            bad += max(i2 - i1, j2 - j1)
    return bad / float(len(e)), len(e), bad


def ts_norm(w):
    return norm(w)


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
        # نص ملزوق (المحرك بتاعنا مالوش علامة كلمة): الحدود بتتسحب من المصحف،
        # وكلمة ناقصة حرف واحد لازم تطلع «غلط» مش «ساقطة».
        W = ['قل', 'هو', 'الله', 'احد']
        seg, runs = project_words(W, 'قلهواللهحد')
        ok4 = ([ts_norm(x) for x in seg[:3]] == [ts_norm(w) for w in W[:3]]
               and ts_norm(seg[3]) != ts_norm(W[3]))
        seg2, runs2 = project_words(W, 'قلهواللهاحد')
        ok5 = [ts_norm(x) for x in seg2] == [ts_norm(w) for w in W]
        ok = ok1 and ok2 and ok3 and ok4 and ok5
        print('TASMEE_SCORE_SELFTEST=%s (مسافات %s · ساقط %s · تشكيل %s · ملزوق %s · ملزوق سليم %s)'
              % ('OK' if ok else 'FAIL', ok1, ok2, ok3, ok4, ok5))
        return 0 if ok else 1
    if not argv:
        print('usage: tasmee_score.py LOG --quran DB')
        return 2
    log = argv[0]
    db = None
    if '--quran' in argv:
        db = argv[argv.index('--quran') + 1]
    files = read_log(log)
    tot_e = tot_w = tot_d = tot_x = tot_sk = tot_ww = 0
    per_surah = {}
    print('TASMEE_FILES n=%d' % len(files))
    for name in sorted(files):
        rec = files[name]
        if not rec['text']:
            print('  TASMEE_NO_TEXT %s' % name)
            continue
        heard = rec['text'].split()
        projected = False
        if db and rec['position']:
            # لو اللي اتسمع ملزوق (محرك حرفي)، بنسحب حدود الكلمات من المصحف الأول.
            m0 = re.search(r'surah=(\d+)', rec['position'])
            if m0:
                exp0 = expected_text(db, int(m0.group(1))).split()
                if exp0 and len(heard) < max(2, len(exp0) // 4):
                    heard, extra_runs = project_words(exp0, rec['text'])
                    projected = True
                    # البسملة من الطرفين بعد سحب الحدود (بقى للكلمات حدود في اللي اتسمع).
                    # ٢٤ ديسمبر ٢٠٢٦ — نداء واحد بس: النداء التاني كان بيشيل ٤ كلمات زيادة
                    # من اللي اتسمع فالكلمات كلها بتزحف وتطلع «غلط» على الفاضي.
                    exp0, heard = strip_basmala(int(m0.group(1)), exp0, heard)
        if db and rec['position']:
            m = re.search(r'surah=(\d+)', rec['position'])
            if m:
                exp = expected_text(db, int(m.group(1))).split()
                if not projected:
                    exp, heard = strip_basmala(int(m.group(1)), exp, heard)
                else:
                    exp = exp0
                s = score(exp, heard)
                c_rate, c_n, c_bad = cer(exp, heard)
                b = buckets(exp, s['hits'])
                tot_e += s['expected']
                tot_w += s['wrong']
                tot_d += s['dropped']
                tot_x += s['extra']
                tot_sk += s['skel_bad']
                tot_ww += s['wrong_w']
                # ملاحظة قراءة الرقم: الاستبدال بيتحسب **اتنين** (كلمة ساقطة + كلمة زايدة)،
                # فـ`wrong` مش عدد الكلمات الغلط — هو عدد الأخطاء. النسبة على عدد كلمات المصحف.
                # تلات أرقام منفصلين (قرار الوالد): استبدال = ١ · ساقط · زايد
                print('  TASMEE_CER   %-14s surah=%s chars=%d bad=%d cer=%.4f' % (name, m.group(1), c_n, c_bad, c_rate))
                print('  TASMEE_SCORE %-14s surah=%s words=%d wrong_char=%d wrong_w=%d dropped=%d extra=%d w_hist=%s rate=%.4f short_bad=%d/%d long_bad=%d/%d%s'
                      % (name, m.group(1), s['expected'], s['subs'], s['wrong_w'], s['dropped'], s['extra'],
                         s['w_hist'], s['rate'],
                         b['short_bad'], b['short'], b['long_bad'], b['long'],
                         ' (حدود الكلمات مسحوبة من المصحف)' if projected else ''))
                cov = coverage(exp, rec['text'])
                covered = sum(1 for c in cov if c[3] >= 0.8)
                partial = sum(1 for c in cov if 0.4 <= c[3] < 0.8)
                missing = sum(1 for c in cov if c[3] < 0.4)
                print('  TASMEE_COVER %-14s surah=%s words=%d covered=%d partial=%d missing=%d'
                      % (name, m.group(1), len(cov), covered, partial, missing))
                miss = [c[0] for c in cov if c[3] < 0.4]
                if miss:
                    print('    TASMEE_MISSING ' + ' | '.join(miss[:12]) + (' ...' if len(miss) > 12 else ''))
                per_surah.setdefault(int(m.group(1)), [0, 0, 0, 0])
                agg = per_surah[int(m.group(1))]
                agg[0] += s['expected']; agg[1] += s['subs']; agg[2] += s['dropped']; agg[3] += s['extra']
                continue
        print('  TASMEE_SCORE %-14s heard=%d (مفيش موضع أو قاعدة — مش مقيس)' % (name, len(heard)))
    if tot_e:
        print('TASMEE_TOTAL words=%d subs=%d dropped=%d extra=%d rate=%.4f (%.2f%% لكل كلمة)'
              % (tot_e, tot_w - tot_d - tot_x, tot_d, tot_x, tot_w / float(tot_e), 100.0 * tot_w / tot_e))
        print('TASMEE_TOTAL_SKEL words=%d wrong_skel=%d rate=%.4f (%.2f%% — «الكلمة اتسمعت؟» بلا حروف المد)'
              % (tot_e, tot_sk, tot_sk / float(tot_e), 100.0 * tot_sk / tot_e))
        print('TASMEE_TOTAL_WEIGHTED words=%d wrong_w=%d rate=%.4f (%.2f%% — إنذار غلط، حذف حرف المد مجاني)'
              % (tot_e, tot_ww, tot_ww / float(tot_e), 100.0 * tot_ww / tot_e))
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
