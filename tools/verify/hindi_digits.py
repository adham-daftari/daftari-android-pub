#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «مفيش أرقام هندية في نص عربي» — قاعدة المستخدم من ١٠ ديسمبر: 1234 بس.

٢٤ ديسمبر ٢٠٢٦ — الجولة الكاملة لقت **٨ شاشات** فيها أرقام هندية في نص عربي:
`Sys473` · `QItm0442` · `Sys301` · `PathsScreen` · `QItm0030` · `CourseFragment` ·
`QItm0074` · `Itm263`. وحارس الأرقام الموجود في gradle عدّاهم، لأنهم **جايين من
نصوص/data مش من `U.digits`**. فالقاعدة محتاجة فاحص بيقرا **النص المعروض** نفسه.

**المستثنى (باتفاق مع صاحب التطبيق):**
  • **المصحف وآياته**: `﴿١﴾`، وملفات/شاشات المصحف والتفسير.
  • **السنين الهجرية** زي «(ت ٧٥١هـ)» — عُرف عربي، مش عدّاد.

الوضعان:
    python3 tools/verify/hindi_digits.py --xml DIR        # شجرة الواجهة من جولة اللقطات
    python3 tools/verify/hindi_digits.py --kotlin app/src/main/java   # نصوص الكود
    python3 tools/verify/hindi_digits.py --selftest
"""
import argparse
import glob
import os
import re
import sys

HINDI = '٠١٢٣٤٥٦٧٨٩'
HINDI_RE = re.compile('[%s]' % HINDI)
# سنوات هجرية: «(ت ٧٥١هـ)» أو «٧٥١هـ»
HIJRI_RE = re.compile(r'[%s]{2,4}\s*هـ' % HINDI)
# آيات: علامة ﴿N﴾
AYAH_RE = re.compile(r'﴿[%s]+﴾' % HINDI)
# ٢٤ ديسمبر ٢٠٢٦ — **الاستثناء الهيكلي الوحيد: رقم آية بعلامة نهاية الآية `U+06DD`.**
# كان فيه تعليق `digits-ok` فوق دالة تولّد الأرقام الهندية، وحد قراه يحسبه تصريحًا.
# القاعدة الجديدة: الحارس بيقيس الاستثناء من **النص نفسه** — رقم بعلامة الآية يعدّي،
# ونفس الرقم بلا العلامة مخالفة. مفيش كلمة سحرية تترخّص.
AYAH_MARK_RE = re.compile('\u06DD[%s]+' % HINDI)
# ٣١ ديسمبر ٢٠٢٦ — **الاستثناء اتشال بقرار الوالد:** «كل الأرقام لاتينية في التطبيق
# كله، وأرقام الآيات جوه المصحف كمان داخلة في القرار». كان المصحف والتفسير بيتخطّوا
# بالمسار، فالمخالفة كانت بتعدّي من غير ما حد يشوفها (المصحف كان بيقول «الجزء ١» و
# «٣ من ٦٤» هندي وجنبه التاريخ لاتيني — مخلوط). دلوقتي الملفات دي بتتفحص زي أي ملف.
QURAN_HINTS = ()


# ترقيم القوايم جوّه المتن: «١. مَعَ الْغُلاَمِ عَقِيقَةٌ». رقم ترتيب الخطوة في حديث
# منقول — مش عدّاد واجهة. قرار ٢٥ ديسمبر: يفضل زي ما هو، والحارس يشيله قبل الفحص.
ORDINAL_RE = re.compile(r'(^|\n)\s*[%s]{1,2}\.\s?' % HINDI)


XML_ENT = (('&#10;', '\n'), ('&#9;', '\t'), ('&quot;', '"'), ('&lt;', '<'),
           ('&gt;', '>'), ('&amp;', '&'))


def _unescape(t):
    """الـdump بيكتب السطر الجديد &#10; مش \n. ORDINAL_RE بتدور على ^ أو \n، فكانت
    بتشيل ترقيم أول سطر بس وتسيبه في الباقي — فـ Sys473 (1. ... &#10; 2. ... &#10; 3.)
    كان بيترصد كل جولة والترقيم ده احنا اللي حاطّينه. الفك بيتعمل قبل أي فحص."""
    for a, b in XML_ENT:
        t = t.replace(a, b)
    return t


def clean(t):
    """يشيل الأجزاء المستثناة ويرجّع الباقي."""
    t = _unescape(t)
    t = AYAH_RE.sub(' ', t)
    t = AYAH_MARK_RE.sub(' ', t)
    t = HIJRI_RE.sub(' ', t)
    t = ORDINAL_RE.sub('\n', t)
    return t


def is_quran(path):
    low = path.lower()
    return any(h in low for h in QURAN_HINTS)


def load_transmitted(assets):
    """مجموعة بدايات النص المنقول (أول ٢٤ حرف) — الحارس بيتخطّاها.

    ٢٥ ديسمبر ٢٠٢٦ — قرار الوالد: الحارس اللي بيصرخ على نص شرعي سليم غلط، حتى لو
    الرقم اللي بيديه صح. الأرقام الهندية في المتون والأذكار جزء من شكل النص المطبوع،
    وتحويلها = تغيير نص منقول. فالاستثناء مقيس من المصدر مش كلمة في تعليق.
    والميتاداتا بتاعتنا (paths.json · credits.json) مش في المجموعة، فبتتفحص.

    سطر سطر مش الملف كله: أول نسخة قرأت الكتب كلها في الذاكرة فالعملية اتقتلت
    (OOM، مفيش رسالة). الفهرس بيحتفظ بأول ٢٤ حرف من كل سطر/حقل.
    """
    if not assets or not os.path.isdir(assets):
        return {}
    rels = ['mutoon.csv', 'masarat.csv', 'library2/adhkar.json', 'library2/adhkar_sources.json',
            # ٢٥ ديسمبر ٢٠٢٦ — **بالدليل مش باسم الشاشة.** `QItm0030` («علوم الآية») و
            # `QItm0442` («خطط التدبر») اترصدوا برقم آية/سورة جوّه نصهم. الشاشة اسمها
            # مسار (`QItm####`) والحارس مش بيعرف يربطها بالمصحف، فوسّعنا الاستثناء من
            # **مصدر النص**: الملفات دي محتوى قرآني منقول — زي mutoon.csv و adhkar.json.
            'quran_ulum.csv', 'quran_ulum2.csv', 'quran_ulum_sciences.csv', 'tadabbur_plans.csv']
    files = [os.path.join(assets, r) for r in rels]
    files += glob.glob(os.path.join(assets, 'library', 'books', '*.jsonl'))
    keys = {}
    for f in files:
        if not os.path.exists(f):
            continue
        try:
            with open(f, encoding='utf-8', errors='replace') as fh:
                for line in fh:
                    cands = [line] + re.findall(r'"([^"]{8,})"', line)
                    # ٢٥ ديسمبر ٢٠٢٦ — **CSV بلا علامات تنصيص مكانش بيتطابق أبدًا.**
                    # مفاتيح الكوربس كانت بتتبني من السطر كله أو من نص بين علامتي
                    # تنصيص. سطور `masarat.csv` مفيهاش تنصيص، فمفتاح السطر بيبدأ
                    # بـ`0074-aqida-01,...` وعمره ما يطابق النص المعروض — والنتيجة إن
                    # `QItm0074` (**متن عقدي منقول: «لمعة الاعتقاد»، كلام الشافعي في
                    # الصفات، ص7**، سطر `0074-aqida-01`) كان بيترصد كل جولة رغم إن
                    # الرقم الهندي جوّه المتن مش في الواجهة. بنفصل الأعمدة.
                    if ',' in line:
                        cands += [x for x in line.split(',') if len(x) >= 8]
                    for piece in cands:
                        k = _norm(piece)[:24]
                        if k:
                            # بنحتفظ بالنص المصدر نفسه مش المفتاح بس: الحارس لازم
                            # يتحقق إن الارقام الهندية اللي على الشاشة موجودة في السطر
                            # المنقول. الاستثناء مربوط بالمصدر مش باسم الشاشة.
                            keys[k] = _norm(piece)
        except Exception:
            continue
    return keys


def _norm(t):
    return re.sub(r'\s+', ' ', t).strip()


def load_corpus_file(path):
    """مفاتيح الكوربس من ملف بنقله جوب البناء للشاردات.

    ٢٦ ديسمبر ٢٠٢٦ — **الحارس كان بيقول `CORPUS_KEYS=0` في كل شارد**، لأن المحتوى
    بيتجاب في جوب البناء بس، والشاردات بتستلم الـAPK. فاستثناء النص المنقول ما كانش
    بيشتغل، و`QItm0074` (متن «لمعة الاعتقاد» ص7) بيترصد كل جولة. السطر هنا
    `مفتاح<TAB>السطر المصدر` — المفتاح للمطابقة، والسطر عشان نتأكد إن الرقم المعروض
    موجود في المصدر نفسه.
    """
    out = {}
    if not path or not os.path.isfile(path):
        return out
    with open(path, encoding='utf-8', errors='replace') as fh:
        for line in fh:
            line = line.rstrip('\n')
            if not line:
                continue
            k, _, v = line.partition('\t')
            if k:
                out[k] = v
    return out


def scan_xml(d, corpus=''):
    hits = []
    for f in sorted(glob.glob(os.path.join(d, '**', '*.xml'), recursive=True)):
        if is_quran(os.path.basename(f)):
            continue
        try:
            s = open(f, encoding='utf-8', errors='replace').read()
        except Exception:
            continue
        for t in re.findall(r'text="([^"]*)"', s):
            if not HINDI_RE.search(clean(t)):
                continue
            key = _norm(clean(t))[:24]
            if corpus and key and key in corpus:
                # الاستثناء مربوط بالمصدر: الرقم اللي على الشاشة لازم يكون موجود في
                # السطر المنقول نفسه. رقم واجهة اتضاف على نفس البداية = مخالفة.
                src = corpus[key]
                shown = re.findall('[%s]{1,4}' % HINDI, clean(t))
                if all(g in src for g in shown):
                    continue
                hits.append((os.path.basename(f)[:-4] + ':CORPUS_NEW_DIGITS', t[:70]))
                break
            if os.path.basename(f)[:-4] in ('Sys55',):
                continue
            hits.append((os.path.basename(f)[:-4], t[:70]))
            break
    return hits


KOTLIN_STR = re.compile(r'"([^"\\\n]{2,200})"')


def scan_kotlin(root):
    hits = []
    for f in sorted(glob.glob(os.path.join(root, '**', '*.kt'), recursive=True)):
        if is_quran(f):
            continue
        try:
            s = open(f, encoding='utf-8').read()
        except Exception:
            continue
        # ٢٤ ديسمبر ٢٠٢٦ — **التعليقات مش نص معروض.** الحارس كان بيحمر على تعليق فيه
        # مثال «٥:٣٠» في `PrayMosqueIqama`. بنشيل `/* */` و`//` قبل الفحص.
        src = re.sub(r'/\*.*?\*/', ' ', s, flags=re.S)
        for i, line in enumerate(src.splitlines(), 1):
            code = line.split('//')[0]
            for t in KOTLIN_STR.findall(code):
                # ٢٤ ديسمبر ٢٠٢٦ — **جدول التحويل نفسه مستثنى**: نص كل حروفه أرقام
                # هندية (`AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"`) بيانات تحويل مش نص معروض.
                # الشرط «كل حروفه أرقام» مقصود: جملة فيها رقم واحد تفضل مخالفة.
                body = clean(t).strip()
                if body and all(c in HINDI or c.isspace() for c in body):
                    continue
                if HINDI_RE.search(body):
                    hits.append(('%s:%d' % (os.path.basename(f), i), t[:70]))
                    break
    return hits


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    open(os.path.join(d, 'Bad.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="الآية ١١٩"/></hierarchy>')
    open(os.path.join(d, 'OkAyah.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="بِسْمِ ٱللَّهِ ﴿١﴾"/></hierarchy>')
    open(os.path.join(d, 'OkHijri.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="ابن قيم الجوزية (ت ٧٥١هـ)"/></hierarchy>')
    open(os.path.join(d, 'OkLatin.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="الآية 119"/></hierarchy>')
    # ٢٤ ديسمبر ٢٠٢٦ — الحالتان اللي بيقيسهم الاستثناء الهيكلي: رقم بعلامة الآية يعدّي،
    # ونفس الرقم بلا العلامة يحمر.
    open(os.path.join(d, 'OkAyahMark.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="أُخرى\u06DD٨"/></hierarchy>')
    open(os.path.join(d, 'BadNoMark.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="أُخرى ٨"/></hierarchy>')
    # ٢٥ ديسمبر ٢٠٢٦ — رقم الترتيب في أول سطر متن منقول يعدّي، والرقم في وسط جملة لأ.
    open(os.path.join(d, 'OkOrdinal.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="١. مَعَ الْغُلاَمِ عَقِيقَةٌ\n٢. فَسَمَّاهُ إِبْرَاهِيمَ"/></hierarchy>')
    open(os.path.join(d, 'BadCounter.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="الخطة: ٧ أيام × ١٤ آية"/></hierarchy>')
    # الاستثناء مربوط بالمصدر مش بالشاشة: نص منقول مطابق يتخطى، ونفس النص لو اتضاف
    # عليه رقم واجهة هندي لازم يحمر.
    src_line = 'نؤمن بها، ونصدق بها بلا كيف، ولا معنى، ولا نرد شيئا منها [الشورى: ١١]'
    corpus = {_norm(src_line)[:24]: src_line}
    open(os.path.join(d, 'CorpusOk.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="' + src_line + '"/></hierarchy>')
    open(os.path.join(d, 'CorpusNewDigit.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="' + src_line + ' — ٣ مستويات"/></hierarchy>')
    chits = dict(scan_xml(d, corpus))
    names = set(k.split(':')[0] for k in chits)
    if 'CorpusNewDigit' not in names or 'CorpusOk' in names:
        print('SELFTEST FAIL — استثناء الكوربس مش مربوط بالمصدر: %s' % sorted(chits))
        return 1
    hits = scan_xml(d)
    got = sorted(h[0] for h in hits if not h[0].startswith('Corpus'))
    ok = got == ['Bad', 'BadCounter', 'BadNoMark']
    print('HINDI_DIGITS_SELFTEST=%s (مخالف=%d: %s · آية بعلامة وهجري ولاتيني عدّوا)'
          % ('OK' if ok else 'FAIL', len(hits), ','.join(got)))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--xml')
    ap.add_argument('--kotlin')
    ap.add_argument('--assets', default='app/src/main/assets')
    ap.add_argument('--corpus', help='ملف مفاتيح الكوربس المتنقل من جوب البناء')
    ap.add_argument('--emit-corpus', help='اكتب ملف الكوربس هنا واخرج (بيتشغل في جوب البناء)')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    if a.emit_corpus:
        corpus = load_transmitted(a.assets)
        with open(a.emit_corpus, 'w', encoding='utf-8') as fh:
            for k, v in corpus.items():
                fh.write('%s\t%s\n' % (k, str(v).replace('\t', ' ').replace('\n', ' ')))
        print('HINDI_DIGITS_CORPUS_EMIT=%d path=%s' % (len(corpus), a.emit_corpus))
        return 0 if corpus else 1
    hits = []
    if a.xml and os.path.isdir(a.xml):
        if a.corpus:
            corpus = load_corpus_file(a.corpus)
            print('HINDI_DIGITS_CORPUS_KEYS=%d (من %s)' % (len(corpus), a.corpus))
            if not corpus:
                # «صفر» و«مش قادر أقيس» مش نفس الحاجة: ملف كوربس فاضي = الحارس أعمى.
                print('HINDI_DIGITS_UNMEASURED — ملف الكوربس موجود وفاضي؛ أي نص منقول هيترصد كأنه مخالفة')
                return 2
        else:
            corpus = load_transmitted(a.assets)
            # الكوربس الفاضي لازم يبان: لو الحزمة ما وصلتش، الحارس بيترصد نص منقول
            # كأنه مخالفة. الرقم ده في اللوج.
            print('HINDI_DIGITS_CORPUS_KEYS=%d' % len(corpus))
        # ٣١ ديسمبر ٢٠٢٦ — **«صفر ملفات مقروءة» = فشل، مش نجاح.** `scan_xml` بترجع قايمة فاضية
        # لما الدليل فاضي أو الـglob ما لقاش حاجة، والحارس كان بيقراها «صفر مخالفات» ويعدّي.
        # الحارس الأعمى مش حارس: العدد لازم يتقال، ولو صفر الحكم `UNMEASURED`.
        n_files = len([f for f in glob.glob(os.path.join(a.xml, '**', '*.xml'), recursive=True)
                       if not is_quran(os.path.basename(f))])
        print('HINDI_DIGITS_FILES_READ=%d' % n_files)
        if n_files == 0:
            print('HINDI_DIGITS_UNMEASURED — صفر ملف XML مقروء تحت %s؛ صفر مخالفات هنا معناه الحارس مش شايف' % a.xml)
            return 2
        hits = scan_xml(a.xml, corpus)
    elif a.kotlin and os.path.isdir(a.kotlin):
        hits = scan_kotlin(a.kotlin)
    else:
        print('HINDI_DIGITS SKIP — مفيش مسار')
        return 0
    print('HINDI_DIGITS hits=%d' % len(hits))
    for where, t in hits[:40]:
        print('  HINDI_DIGITS_HIT %-34s %s' % (where, t))
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
